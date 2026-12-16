package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import com.example.ai.GeminiApiClient
import com.example.ai.LlmApiClient
import com.example.data.RuntimeOverlayBus
import com.example.data.model.CompanionCharacter
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.SpeechInputMode
import com.example.data.model.VoiceOutputMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class SpeechVoiceController(
  context: Context,
  private val geminiApiClient: GeminiApiClient,
  private val llmApiClient: LlmApiClient,
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var speechRecognizer: SpeechRecognizer? = null
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var mediaPlayer: MediaPlayer? = null
  private var speakingPulseJob: Job? = null

  // Whisper-Flow live session state
  private var listeningSessionId = 0L
  private var activeResultCallback: ((String) -> Unit)? = null
  private var activeErrorCallback: ((String) -> Unit)? = null
  private var latestPartialTranscript: String = ""
  private var isCompleted = false
  @Volatile private var forceFinishWhisperRecording = false
  private var whisperRecordJob: Job? = null
  private var commitTimeoutJob: Job? = null

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()

  init {
    initTts()
  }

  private fun initTts() {
    tts =
      TextToSpeech(appContext) { status ->
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
          tts?.language = Locale.getDefault()
          tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                startSpeakingPulse()
              }

              override fun onDone(utteranceId: String?) {
                stopSpeakingPulse()
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                stopSpeakingPulse()
              }
            }
          )
        }
      }
  }

  fun hasMicPermission(): Boolean =
    ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  fun startListening(
    mode: SpeechInputMode = SpeechInputMode.ANDROID_FLOW,
    groqApiKey: String = "",
    hint: String = "Speak naturally — tap Send or pause when done",
    onPartial: (String) -> Unit = {},
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!hasMicPermission()) {
      onError("Microphone permission is required.")
      return
    }

    stopSpeaking()
    cancelActiveJobsOnly()

    val sessionId = ++listeningSessionId
    activeResultCallback = onResult
    activeErrorCallback = onError
    latestPartialTranscript = ""
    isCompleted = false
    forceFinishWhisperRecording = false

    RuntimeOverlayBus.setLiveTranscript("")
    RuntimeOverlayBus.setListeningHint(hint)
    RuntimeOverlayBus.setAudioAmplitude(0.12f)

    scope.launch {
      delay(140L) // Allow TTS audio focus & prior recognizer teardown to settle
      if (sessionId != listeningSessionId || isCompleted) return@launch

      when (mode) {
        SpeechInputMode.GROQ_WHISPER -> {
          if (groqApiKey.isNotBlank()) {
            startGroqWhisperRecording(sessionId, groqApiKey)
          } else {
            startAndroidFlowRecognizer(sessionId, groqApiKey, retryCount = 0, onPartial = onPartial)
          }
        }
        SpeechInputMode.ANDROID_FLOW -> {
          if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            startAndroidFlowRecognizer(sessionId, groqApiKey, retryCount = 0, onPartial = onPartial)
          } else if (groqApiKey.isNotBlank()) {
            RuntimeOverlayBus.setListeningHint("Whisper Flow HD (Groq Whisper)")
            startGroqWhisperRecording(sessionId, groqApiKey)
          } else {
            deliverError(
              sessionId,
              "No speech recognition service found on this device. Hold buddy 3s to Type.",
            )
          }
        }
      }
    }
  }

  private fun startAndroidFlowRecognizer(
    sessionId: Long,
    groqApiKey: String,
    retryCount: Int,
    onPartial: (String) -> Unit,
  ) {
    mainHandler.post {
      if (sessionId != listeningSessionId || isCompleted) return@post
      try {
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              if (sessionId != listeningSessionId) return
              RuntimeOverlayBus.setListeningHint("Listening… speak naturally")
              RuntimeOverlayBus.setAudioAmplitude(0.18f)
            }

            override fun onBeginningOfSpeech() {
              if (sessionId != listeningSessionId) return
              RuntimeOverlayBus.setAudioAmplitude(0.42f)
            }

            override fun onRmsChanged(rmsdB: Float) {
              if (sessionId != listeningSessionId) return
              val normalized = ((rmsdB + 2f) / 11f).coerceIn(0.08f, 1f)
              RuntimeOverlayBus.setAudioAmplitude(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
              if (sessionId != listeningSessionId) return
              RuntimeOverlayBus.setAudioAmplitude(0.08f)
              RuntimeOverlayBus.setListeningHint("Finalizing transcript…")
            }

            override fun onPartialResults(partialResults: Bundle?) {
              if (sessionId != listeningSessionId || isCompleted) return
              val partial =
                partialResults
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (partial.isNotEmpty()) {
                latestPartialTranscript = partial
                RuntimeOverlayBus.setLiveTranscript(partial)
                onPartial(partial)
              }
            }

            override fun onResults(results: Bundle?) {
              if (sessionId != listeningSessionId || isCompleted) return
              val matches =
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
              val text = matches.firstOrNull()?.trim().orEmpty().ifBlank { latestPartialTranscript }
              if (text.isNotEmpty()) {
                deliverResult(sessionId, text)
              } else {
                deliverError(sessionId, "Didn't catch that. Try again or hold 3s to Type.")
              }
            }

            override fun onError(error: Int) {
              if (sessionId != listeningSessionId || isCompleted) return

              // Whisper-Flow recovery: if partial words were already captured, commit them!
              if (
                latestPartialTranscript.isNotBlank() &&
                  (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_CLIENT)
              ) {
                deliverResult(sessionId, latestPartialTranscript)
                return
              }

              // Auto-retry transient busy/client init race once
              if (
                retryCount == 0 &&
                  (error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_AUDIO)
              ) {
                scope.launch {
                  try {
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                  } catch (_: Exception) {}
                  delay(240L)
                  if (sessionId == listeningSessionId && !isCompleted) {
                    startAndroidFlowRecognizer(sessionId, groqApiKey, retryCount = 1, onPartial)
                  }
                }
                return
              }

              // Seamless fallback to Groq Whisper HD when system SpeechRecognizer fails
              if (
                groqApiKey.isNotBlank() &&
                  (error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_NETWORK ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_SERVER)
              ) {
                try {
                  speechRecognizer?.destroy()
                  speechRecognizer = null
                } catch (_: Exception) {}
                RuntimeOverlayBus.setListeningHint("Switched to Groq Whisper Flow…")
                startGroqWhisperRecording(sessionId, groqApiKey)
                return
              }

              val message =
                when (error) {
                  SpeechRecognizer.ERROR_AUDIO -> "Microphone busy or audio capture error."
                  SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone permission is required."
                  SpeechRecognizer.ERROR_NETWORK,
                  SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Speech service network error. Switch to Groq Whisper or check connection."
                  SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again or hold 3s to Type."
                  SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                  else -> "Voice input error ($error)."
                }
              deliverError(sessionId, message)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
          }
        )

        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(
              RecognizerIntent.EXTRA_LANGUAGE_MODEL,
              RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3200L)
            putExtra(
              RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
              2200L,
            )
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1800L)
          }
        recognizer.startListening(intent)
      } catch (e: Exception) {
        if (groqApiKey.isNotBlank()) {
          startGroqWhisperRecording(sessionId, groqApiKey)
        } else {
          deliverError(sessionId, e.message ?: "Unable to start speech recognizer.")
        }
      }
    }
  }

  @SuppressLint("MissingPermission")
  private fun startGroqWhisperRecording(sessionId: Long, groqApiKey: String) {
    whisperRecordJob?.cancel()
    whisperRecordJob =
      scope.launch(Dispatchers.IO) {
        val sampleRate = 16000
        val minBuf =
          AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          ).coerceAtLeast(3200)

        var recorder: AudioRecord? = null
        try {
          recorder =
            AudioRecord(
              MediaRecorder.AudioSource.VOICE_RECOGNITION,
              sampleRate,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              minBuf * 2,
            )
          if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            recorder =
              AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
              )
          }
          if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            deliverError(sessionId, "Could not initialize microphone for Whisper.")
            return@launch
          }

          recorder.startRecording()
          withContext(Dispatchers.Main) {
            RuntimeOverlayBus.setListeningHint("Whisper Flow HD • Speak now")
          }

          val pcmOut = ByteArrayOutputStream()
          val shortBuf = ShortArray(minBuf / 2)
          val startMs = System.currentTimeMillis()
          var speechStarted = false
          var lastVoiceMs = startMs

          while (
            isActive &&
              sessionId == listeningSessionId &&
              !isCompleted &&
              !forceFinishWhisperRecording
          ) {
            val read = recorder.read(shortBuf, 0, shortBuf.size)
            if (read > 0) {
              var sumSq = 0.0
              val byteBuf = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
              for (i in 0 until read) {
                val s = shortBuf[i]
                sumSq += s.toDouble() * s.toDouble()
                byteBuf.putShort(s)
              }
              pcmOut.write(byteBuf.array())

              val rms = sqrt(sumSq / read) / 32768.0
              val amp = (rms * 8.5).toFloat().coerceIn(0.06f, 1f)
              RuntimeOverlayBus.setAudioAmplitude(amp)

              val now = System.currentTimeMillis()
              if (rms > 0.018) {
                speechStarted = true
                lastVoiceMs = now
              }
              if (speechStarted && now - lastVoiceMs > 1550L) break
              if (!speechStarted && now - startMs > 7500L) break
              if (now - startMs > 20000L) break
            }
          }

          try {
            recorder.stop()
          } catch (_: Exception) {}
          recorder.release()
          recorder = null

          if (sessionId != listeningSessionId || isCompleted) return@launch
          val pcmBytes = pcmOut.toByteArray()
          if (pcmBytes.size < 3200) {
            deliverError(sessionId, "No speech detected.")
            return@launch
          }

          withContext(Dispatchers.Main) {
            RuntimeOverlayBus.setAudioAmplitude(0.15f)
            RuntimeOverlayBus.setListeningHint("Transcribing with Whisper Flow…")
          }

          val wavBytes = wrapPcmAsWav(pcmBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
          val result = llmApiClient.transcribeWithGroqWhisper(groqApiKey, wavBytes)
          result.fold(
            onSuccess = { text -> deliverResult(sessionId, text) },
            onFailure = { err -> deliverError(sessionId, err.message ?: "Whisper transcription failed.") },
          )
        } catch (e: Exception) {
          try {
            recorder?.release()
          } catch (_: Exception) {}
          deliverError(sessionId, e.message ?: "Audio capture error.")
        }
      }
  }

  /** Commits current partial speech or finishes listening and returns the recognized transcript. */
  fun finishListeningAndCommit() {
    val sessionId = listeningSessionId
    if (isCompleted) return

    if (whisperRecordJob?.isActive == true) {
      forceFinishWhisperRecording = true
      return
    }

    mainHandler.post {
      try {
        speechRecognizer?.stopListening()
      } catch (_: Exception) {}

      val snapshotPartial = latestPartialTranscript
      if (snapshotPartial.isNotBlank()) {
        commitTimeoutJob?.cancel()
        commitTimeoutJob =
          scope.launch {
            delay(550L)
            if (sessionId == listeningSessionId && !isCompleted && latestPartialTranscript.isNotBlank()) {
              deliverResult(sessionId, latestPartialTranscript)
            }
          }
      }
    }
  }

  fun stopListening() {
    val sessionId = ++listeningSessionId
    isCompleted = true
    cancelActiveJobsOnly()
    mainHandler.post {
      try {
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
      } catch (_: Exception) {}
      speechRecognizer = null
    }
    RuntimeOverlayBus.setAudioAmplitude(0f)
    RuntimeOverlayBus.setLiveTranscript("")
    activeResultCallback = null
    activeErrorCallback = null
    latestPartialTranscript = ""
    if (sessionId > 0) Unit
  }

  private fun cancelActiveJobsOnly() {
    whisperRecordJob?.cancel()
    whisperRecordJob = null
    commitTimeoutJob?.cancel()
    commitTimeoutJob = null
  }

  private fun deliverResult(sessionId: Long, text: String) {
    mainHandler.post {
      if (sessionId != listeningSessionId || isCompleted) return@post
      isCompleted = true
      cancelActiveJobsOnly()
      val cb = activeResultCallback
      activeResultCallback = null
      activeErrorCallback = null
      latestPartialTranscript = ""
      RuntimeOverlayBus.setAudioAmplitude(0f)
      RuntimeOverlayBus.setLiveTranscript("")
      try {
        speechRecognizer?.destroy()
      } catch (_: Exception) {}
      speechRecognizer = null
      cb?.invoke(text)
    }
  }

  private fun deliverError(sessionId: Long, message: String) {
    mainHandler.post {
      if (sessionId != listeningSessionId || isCompleted) return@post
      isCompleted = true
      cancelActiveJobsOnly()
      val cb = activeErrorCallback
      activeResultCallback = null
      activeErrorCallback = null
      latestPartialTranscript = ""
      RuntimeOverlayBus.setAudioAmplitude(0f)
      RuntimeOverlayBus.setLiveTranscript("")
      try {
        speechRecognizer?.destroy()
      } catch (_: Exception) {}
      speechRecognizer = null
      cb?.invoke(message)
    }
  }

  private fun wrapPcmAsWav(
    pcmData: ByteArray,
    sampleRate: Int,
    channels: Int,
    bitsPerSample: Int,
  ): ByteArray {
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = (channels * bitsPerSample / 8).toShort()
    val dataSize = pcmData.size
    val totalDataLen = dataSize + 36
    val header =
      ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray(Charsets.US_ASCII))
        putInt(totalDataLen)
        put("WAVE".toByteArray(Charsets.US_ASCII))
        put("fmt ".toByteArray(Charsets.US_ASCII))
        putInt(16)
        putShort(1.toShort())
        putShort(channels.toShort())
        putInt(sampleRate)
        putInt(byteRate)
        putShort(blockAlign)
        putShort(bitsPerSample.toShort())
        put("data".toByteArray(Charsets.US_ASCII))
        putInt(dataSize)
      }
    return ByteArrayOutputStream(44 + pcmData.size).apply {
      write(header.array())
      write(pcmData)
    }.toByteArray()
  }

  fun speak(
    text: String,
    mode: VoiceOutputMode,
    character: CompanionCharacter,
    geminiApiKey: String,
    geminiTtsVoice: GeminiTtsVoice,
    fishApiKey: String,
    fishReferenceId: String,
    onFallbackNotice: (String) -> Unit = {},
  ) {
    val clean = text.trim()
    if (clean.isEmpty() || mode == VoiceOutputMode.OFF) return

    stopSpeaking()

    when (mode) {
      VoiceOutputMode.OFF -> Unit
      VoiceOutputMode.ANDROID_TTS -> speakWithAndroidTts(clean, character)
      VoiceOutputMode.GEMINI_VOICE -> {
        if (geminiApiKey.isBlank()) {
          onFallbackNotice("Gemini Speech key not set — using Android TTS.")
          speakWithAndroidTts(clean, character)
        } else {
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
                onFallbackNotice(
                  "Gemini Speech fallback (${err.message ?: "error"}) — using Android TTS."
                )
                speakWithAndroidTts(clean, character)
              },
            )
          }
        }
      }
      VoiceOutputMode.FISH_AUDIO -> {
        if (fishApiKey.isBlank()) {
          onFallbackNotice("Fish Audio key not set — using Android TTS.")
          speakWithAndroidTts(clean, character)
        } else {
          scope.launch {
            val played = playFishAudio(clean, fishApiKey, fishReferenceId)
            if (!played) {
              onFallbackNotice("Fish Audio unavailable — fell back to Android TTS.")
              speakWithAndroidTts(clean, character)
            }
          }
        }
      }
    }
  }

  private fun speakWithAndroidTts(text: String, character: CompanionCharacter) {
    if (!ttsReady) return
    val pitch =
      when (character) {
        CompanionCharacter.ROAMIE_LED -> 1.14f
        CompanionCharacter.JARVIS -> 0.94f
        CompanionCharacter.GLAYOS -> 0.88f
        CompanionCharacter.ULTREN -> 0.84f
        CompanionCharacter.ANIME_GIRL -> 1.18f
        CompanionCharacter.SARAH -> 1.10f
        CompanionCharacter.ADRIAN -> 0.96f
        CompanionCharacter.RITA_X -> 1.08f
      }
    tts?.setPitch(pitch)
    tts?.setSpeechRate(1.0f)
    val utteranceId = UUID.randomUUID().toString()
    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
  }

  private suspend fun playFishAudio(
    text: String,
    apiKey: String,
    referenceId: String,
  ): Boolean {
    return withContext(Dispatchers.IO) {
      try {
        val payload =
          JSONObject().apply {
            put("text", text)
            put("format", "mp3")
            if (referenceId.isNotBlank()) {
              put("reference_id", referenceId)
            }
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
  }

  private suspend fun playAudioBytes(bytes: ByteArray, fileName: String) {
    val tempFile = File(appContext.cacheDir, fileName)
    withContext(Dispatchers.IO) { tempFile.writeBytes(bytes) }
    withContext(Dispatchers.Main) {
      startSpeakingPulse()
      mediaPlayer =
        MediaPlayer().apply {
          setDataSource(tempFile.absolutePath)
          setOnCompletionListener {
            stopSpeakingPulse()
            it.release()
            mediaPlayer = null
            tempFile.delete()
          }
          setOnErrorListener { mp, _, _ ->
            stopSpeakingPulse()
            mp.release()
            mediaPlayer = null
            tempFile.delete()
            true
          }
          prepare()
          start()
        }
    }
  }

  fun stopSpeaking() {
    tts?.stop()
    try {
      mediaPlayer?.stop()
      mediaPlayer?.release()
    } catch (_: Exception) {}
    mediaPlayer = null
    stopSpeakingPulse()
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
          delay(45)
        }
      }
  }

  private fun stopSpeakingPulse() {
    speakingPulseJob?.cancel()
    speakingPulseJob = null
    RuntimeOverlayBus.setAudioAmplitude(0f)
  }

  fun release() {
    stopListening()
    stopSpeaking()
    tts?.shutdown()
    tts = null
  }
}
