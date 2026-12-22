package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.ai.GeminiApiClient
import com.example.data.RuntimeOverlayBus
import com.example.data.model.CompanionCharacter
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.VoiceOutputMode
import java.io.File
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Centralized audio-focus coordinator and guaranteed voice output engine.
 * Fixes silent drops when TTS is initializing, enforces AudioAttributes.USAGE_ASSISTANT,
 * queues pending utterances, auto-reinitializes on engine failure, and supports
 * early sentence-1 streaming TTS for Skydive responsiveness.
 */
class VoiceOutputManager(
  context: Context,
  private val geminiApiClient: GeminiApiClient,
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val speechAudioAttributes: AudioAttributes =
    AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ASSISTANT)
      .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
      .build()

  private var focusRequest: AudioFocusRequest? = null
  private var tts: TextToSpeech? = null
  @Volatile private var ttsReady = false
  @Volatile private var ttsInitializing = false
  private var mediaPlayer: MediaPlayer? = null
  private var speakingPulseJob: Job? = null
  private var activeNetworkTtsJob: Job? = null
  private val pendingTtsQueue = ArrayDeque<PendingUtterance>()
  @Volatile private var onPlaybackFinishedListener: (() -> Unit)? = null

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .build()

  private data class PendingUtterance(
    val text: String,
    val character: CompanionCharacter,
    val flush: Boolean,
  )

  init {
    initTts()
  }

  fun setOnPlaybackFinishedListener(listener: (() -> Unit)?) {
    onPlaybackFinishedListener = listener
  }

  private fun initTts() {
    if (ttsInitializing) return
    ttsInitializing = true
    mainHandler.post {
      try {
        tts?.shutdown()
      } catch (_: Exception) {}
      ttsReady = false
      tts =
        TextToSpeech(appContext) { status ->
          ttsInitializing = false
          ttsReady = status == TextToSpeech.SUCCESS
          if (ttsReady) {
            try {
              tts?.setAudioAttributes(speechAudioAttributes)
              tts?.language = Locale.getDefault()
              tts?.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                  override fun onStart(utteranceId: String?) {
                    startSpeakingPulse()
                  }

                  override fun onDone(utteranceId: String?) {
                    handlePlaybackEnded()
                  }

                  @Deprecated("Deprecated in Java")
                  override fun onError(utteranceId: String?) {
                    handlePlaybackEnded()
                  }

                  override fun onError(utteranceId: String?, errorCode: Int) {
                    handlePlaybackEnded()
                  }
                }
              )
              flushPendingQueue()
            } catch (_: Exception) {
              ttsReady = false
            }
          }
        }
    }
  }

  private fun flushPendingQueue() {
    mainHandler.post {
      while (pendingTtsQueue.isNotEmpty() && ttsReady) {
        val next = pendingTtsQueue.removeFirst()
        executeAndroidTtsNow(next.text, next.character, next.flush)
      }
    }
  }

  fun isSpeakingNow(): Boolean =
    speakingPulseJob?.isActive == true ||
      mediaPlayer?.isPlaying == true ||
      runCatching { tts?.isSpeaking == true }.getOrDefault(false) ||
      activeNetworkTtsJob?.isActive == true

  fun speak(
    text: String,
    mode: VoiceOutputMode,
    character: CompanionCharacter,
    geminiApiKey: String,
    geminiTtsVoice: GeminiTtsVoice,
    fishApiKey: String,
    fishReferenceId: String,
    flush: Boolean = true,
    onFallbackNotice: (String) -> Unit = {},
  ) {
    val clean = sanitizeForSpeech(text)
    if (clean.isEmpty()) return
    if (mode == VoiceOutputMode.OFF) {
      RuntimeOverlayBus.setActiveVoiceModeLabel("Muted")
      return
    }

    if (flush) stopSpeaking()

    when (mode) {
      VoiceOutputMode.OFF -> Unit
      VoiceOutputMode.ANDROID_TTS -> {
        RuntimeOverlayBus.setActiveVoiceModeLabel("Android TTS")
        speakWithAndroidTts(clean, character, flush = flush)
      }
      VoiceOutputMode.GEMINI_VOICE -> {
        if (geminiApiKey.isBlank()) {
          RuntimeOverlayBus.setActiveVoiceModeLabel("Android TTS")
          onFallbackNotice("Gemini Speech key not set — using Android TTS.")
          speakWithAndroidTts(clean, character, flush = flush)
        } else {
          RuntimeOverlayBus.setActiveVoiceModeLabel("Gemini Voice")
          activeNetworkTtsJob?.cancel()
          activeNetworkTtsJob =
            scope.launch {
              val wavRes =
                geminiApiClient.synthesizeSpeechWav(
                  apiKey = geminiApiKey,
                  text = clean,
                  voiceName = geminiTtsVoice.voiceName,
                )
              wavRes.fold(
                onSuccess = { wavBytes ->
                  playAudioBytes(wavBytes, "gemini_tts_${System.currentTimeMillis()}.wav")
                },
                onFailure = { err ->
                  RuntimeOverlayBus.setActiveVoiceModeLabel("Android TTS")
                  onFallbackNotice(
                    "Gemini Speech fallback (${err.message ?: "error"}) — using Android TTS."
                  )
                  speakWithAndroidTts(clean, character, flush = true)
                },
              )
            }
        }
      }
      VoiceOutputMode.FISH_AUDIO -> {
        if (fishApiKey.isBlank()) {
          RuntimeOverlayBus.setActiveVoiceModeLabel("Android TTS")
          onFallbackNotice("Fish Audio key not set — using Android TTS.")
          speakWithAndroidTts(clean, character, flush = flush)
        } else {
          RuntimeOverlayBus.setActiveVoiceModeLabel("Fish Audio")
          activeNetworkTtsJob?.cancel()
          activeNetworkTtsJob =
            scope.launch {
              val played = playFishAudio(clean, fishApiKey, fishReferenceId)
              if (!played) {
                RuntimeOverlayBus.setActiveVoiceModeLabel("Android TTS")
                onFallbackNotice("Fish Audio unavailable — fell back to Android TTS.")
                speakWithAndroidTts(clean, character, flush = true)
              }
            }
        }
      }
    }
  }

  /**
   * Used by Skydive SSE streaming to start reading sentence 1 immediately via
   * zero-latency local Android TTS while the rest of the reply streams in.
   */
  fun speakSentenceChunk(
    sentence: String,
    mode: VoiceOutputMode,
    character: CompanionCharacter,
    isFirstChunk: Boolean,
  ) {
    if (mode == VoiceOutputMode.OFF) return
    val clean = sanitizeForSpeech(sentence)
    if (clean.isEmpty()) return
    RuntimeOverlayBus.setActiveVoiceModeLabel(
      if (mode == VoiceOutputMode.ANDROID_TTS) "Android TTS" else "${mode.label} (Fast)"
    )
    speakWithAndroidTts(clean, character, flush = isFirstChunk)
  }

  private fun speakWithAndroidTts(
    text: String,
    character: CompanionCharacter,
    flush: Boolean,
  ) {
    mainHandler.post {
      if (!ttsReady) {
        if (flush) pendingTtsQueue.clear()
        while (pendingTtsQueue.size >= 3) pendingTtsQueue.removeFirst()
        pendingTtsQueue.addLast(PendingUtterance(text, character, flush))
        if (!ttsInitializing) initTts()
        return@post
      }
      executeAndroidTtsNow(text, character, flush)
    }
  }

  private fun executeAndroidTtsNow(
    text: String,
    character: CompanionCharacter,
    flush: Boolean,
  ) {
    requestSpeechFocus()
    val pitch =
      when (character) {
        CompanionCharacter.ROAMIE_LED -> 1.12f
        CompanionCharacter.SKYDIVE -> 1.02f
        CompanionCharacter.JARVIS -> 0.94f
        CompanionCharacter.GLAYOS -> 0.88f
        CompanionCharacter.ULTREN -> 0.84f
        CompanionCharacter.ANIME_GIRL -> 1.16f
        CompanionCharacter.SARAH -> 1.08f
        CompanionCharacter.ADRIAN -> 0.96f
        CompanionCharacter.RITA_X -> 1.06f
      }
    val res =
      runCatching {
        tts?.setPitch(pitch)
        tts?.setSpeechRate(1.02f)
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(text, queueMode, null, utteranceId) ?: TextToSpeech.ERROR
      }.getOrDefault(TextToSpeech.ERROR)

    if (res == TextToSpeech.ERROR) {
      ttsReady = false
      pendingTtsQueue.addLast(PendingUtterance(text, character, flush))
      initTts()
    } else {
      startSpeakingPulse()
    }
  }

  private suspend fun playFishAudio(
    text: String,
    apiKey: String,
    referenceId: String,
  ): Boolean =
    withContext(Dispatchers.IO) {
      try {
        val payload =
          JSONObject().apply {
            put("text", text)
            put("format", "mp3")
            if (referenceId.isNotBlank()) put("reference_id", referenceId)
          }
        val req =
          Request.Builder()
            .url("https://api.fish.audio/v1/tts")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val audioBytes =
          httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext false
            resp.body?.bytes() ?: return@withContext false
          }
        playAudioBytes(audioBytes, "fish_tts_${System.currentTimeMillis()}.mp3")
        true
      } catch (_: Exception) {
        false
      }
    }

  private suspend fun playAudioBytes(bytes: ByteArray, fileName: String) {
    val tempFile = File(appContext.cacheDir, fileName)
    withContext(Dispatchers.IO) { tempFile.writeBytes(bytes) }
    withContext(Dispatchers.Main) {
      requestSpeechFocus()
      startSpeakingPulse()
      try {
        mediaPlayer?.release()
        mediaPlayer =
          MediaPlayer().apply {
            setAudioAttributes(speechAudioAttributes)
            setDataSource(tempFile.absolutePath)
            setOnCompletionListener {
              it.release()
              mediaPlayer = null
              tempFile.delete()
              handlePlaybackEnded()
            }
            setOnErrorListener { mp, _, _ ->
              mp.release()
              mediaPlayer = null
              tempFile.delete()
              handlePlaybackEnded()
              true
            }
            prepare()
            start()
          }
      } catch (_: Exception) {
        tempFile.delete()
        handlePlaybackEnded()
      }
    }
  }

  private fun requestSpeechFocus() {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req =
          focusRequest
            ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
              .setAudioAttributes(speechAudioAttributes)
              .setAcceptsDelayedFocusGain(false)
              .setOnAudioFocusChangeListener { /* ducking handled by system */ }
              .build()
              .also { focusRequest = it }
        audioManager.requestAudioFocus(req)
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          null,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    }
  }

  private fun abandonSpeechFocus() {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(null)
      }
    }
  }

  private fun handlePlaybackEnded() {
    stopSpeakingPulse()
    abandonSpeechFocus()
    mainHandler.post {
      if (!isSpeakingNow()) {
        onPlaybackFinishedListener?.invoke()
      }
    }
  }

  fun stopSpeaking() {
    activeNetworkTtsJob?.cancel()
    activeNetworkTtsJob = null
    pendingTtsQueue.clear()
    runCatching { tts?.stop() }
    runCatching {
      mediaPlayer?.stop()
      mediaPlayer?.release()
    }
    mediaPlayer = null
    stopSpeakingPulse()
    abandonSpeechFocus()
  }

  private fun startSpeakingPulse() {
    speakingPulseJob?.cancel()
    speakingPulseJob =
      scope.launch {
        var tick = 0
        while (true) {
          val amp = 0.35f + 0.45f * abs(sin(tick * 0.45)).toFloat()
          RuntimeOverlayBus.setAudioAmplitude(amp)
          tick++
          delay(45L)
        }
      }
  }

  private fun stopSpeakingPulse() {
    speakingPulseJob?.cancel()
    speakingPulseJob = null
    RuntimeOverlayBus.setAudioAmplitude(0f)
  }

  private fun sanitizeForSpeech(raw: String): String =
    raw
      .replace(Regex("```[\\s\\S]*?```"), " ")
      .replace(Regex("[*_`#~]+"), "")
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(480)

  fun release() {
    stopSpeaking()
    runCatching { tts?.shutdown() }
    tts = null
    ttsReady = false
  }
}
