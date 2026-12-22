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
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SpeechVoiceController(
  context: Context,
  private val geminiApiClient: GeminiApiClient,
  private val llmApiClient: LlmApiClient,
  val voiceOutputManager: VoiceOutputManager = VoiceOutputManager(context, geminiApiClient),
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var speechRecognizer: SpeechRecognizer? = null

  // Whisper-Flow live session state
  private var listeningSessionId = 0L
  private var activeResultCallback: ((String) -> Unit)? = null
  private var activeErrorCallback: ((String) -> Unit)? = null
  private var latestPartialTranscript: String = ""
  private var isCompleted = false
  @Volatile private var forceFinishWhisperRecording = false
  private var whisperRecordJob: Job? = null
  private var commitTimeoutJob: Job? = null

  // Zero-credit offline wake-word detection state (RMS energy gate -> EXTRA_PREFER_OFFLINE)
  private var wakeSessionId = 0L
  private var wakeEnabled = false
  private var wakeMode: SpeechInputMode = SpeechInputMode.ANDROID_FLOW
  private var wakeGroqKey: String = ""
  private var wakeCallback: ((WakeWordMatch) -> Unit)? = null
  private var wakeRecognizer: SpeechRecognizer? = null
  private var wakeLoopJob: Job? = null
  private var wakePartialCommitJob: Job? = null
  private var lastWakeTranscript: String = ""
  private var wakeCommittedForUtterance = false
  private var lastWakeTriggerAtMs = 0L
  private val isWakeHandingOff = AtomicBoolean(false)
  @Volatile private var onStopCueCallback: (() -> Unit)? = null
  private var lastWakeSavedArgs: Triple<SpeechInputMode, String, (WakeWordMatch) -> Unit>? = null

  init {
    voiceOutputManager.setOnPlaybackFinishedListener {
      if (activeResultCallback == null) {
        rearmWakeWordIfSaved()
      }
    }
  }

  fun setOnStopCueListener(listener: (() -> Unit)?) {
    onStopCueCallback = listener
  }

  private fun isFastStopCue(text: String): Boolean {
    val norm = text.trim().lowercase().replace(Regex("[.!?]+$"), "")
    return norm == "stop" || norm == "cancel" || norm == "ruko" || norm == "ruk jao"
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
    stopWakeWordDetection()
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
                if (isFastStopCue(partial)) {
                  onStopCueCallback?.invoke()
                }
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

  fun isSpeakingNow(): Boolean = voiceOutputManager.isSpeakingNow()

  /**
   * Reliable zero-credit-burn hands-free wake-word engine:
   * 1) Runs a continuous SpeechRecognizer loop directly (no slow AudioRecord pre-gate that clips
   *    "Hey Roamie" / "Hey Skydive" before recognition even warms up).
   * 2) Prefers on-device offline recognition first (zero network/API cost). If the device lacks an
   *    offline pack or returns language/network/client errors twice, automatically falls back to
   *    Android's built-in online STT (still zero Groq/Gemini API credits!).
   * 3) Publishes live status, last-heard partial text, and RMS energy to RuntimeOverlayBus.
   */
  private var wakePreferOffline = true
  private var wakeUseDefaultLocale = true
  private var wakeOfflineFailureCount = 0
  private var wakeRestartJob: Job? = null
  private var wakeConsecutiveBusyErrors = 0

  fun startWakeWordDetection(
    mode: SpeechInputMode,
    groqApiKey: String,
    onWakeDetected: (WakeWordMatch) -> Unit,
  ) {
    lastWakeSavedArgs = Triple(mode, groqApiKey, onWakeDetected)
    if (!hasMicPermission()) {
      RuntimeOverlayBus.setWakeStatusText("Microphone permission needed")
      stopWakeWordDetection()
      return
    }
    if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
      RuntimeOverlayBus.setWakeWordActive(false)
      RuntimeOverlayBus.setWakeStatusText("Speech service unavailable on device")
      return
    }
    if (wakeEnabled && wakeCallback != null && (wakeRecognizer != null || wakeRestartJob?.isActive == true)) {
      wakeMode = mode
      wakeGroqKey = groqApiKey
      wakeCallback = onWakeDetected
      return
    }

    stopWakeWordDetection()
    wakeEnabled = true
    wakeMode = mode
    wakeGroqKey = groqApiKey
    wakeCallback = onWakeDetected
    wakeOfflineFailureCount = 0
    wakeConsecutiveBusyErrors = 0
    wakePreferOffline = true
    wakeUseDefaultLocale = true
    isWakeHandingOff.set(false)
    val sessionId = ++wakeSessionId
    RuntimeOverlayBus.setWakeWordActive(true)
    RuntimeOverlayBus.setWakeStatusText("Listening hands-free (offline-first)")

    scheduleNextWakeCycle(sessionId, delayMs = 180L)
  }

  /** Re-arms wake-word listening cleanly after TTS playback or a completed voice command. */
  fun rearmWakeWordIfSaved() {
    val saved = lastWakeSavedArgs ?: return
    if (activeResultCallback != null || isSpeakingNow()) return
    if (!wakeEnabled) {
      startWakeWordDetection(saved.first, saved.second, saved.third)
    }
  }

  private fun scheduleNextWakeCycle(sessionId: Long, delayMs: Long) {
    wakeRestartJob?.cancel()
    wakeRestartJob =
      scope.launch {
        delay(delayMs.coerceAtLeast(120L))
        if (!wakeEnabled || sessionId != wakeSessionId) return@launch
        if (isSpeakingNow() || activeResultCallback != null) {
          RuntimeOverlayBus.setWakeStatusText("Waiting for speech to finish…")
          scheduleNextWakeCycle(sessionId, delayMs = 550L)
          return@launch
        }
        startAndroidWakeRecognizer(sessionId)
      }
  }

  fun stopWakeWordDetection(clearStatus: Boolean = true) {
    wakeEnabled = false
    wakeSessionId++
    wakeCallback = null
    wakeLoopJob?.cancel()
    wakeLoopJob = null
    wakeRestartJob?.cancel()
    wakeRestartJob = null
    wakePartialCommitJob?.cancel()
    wakePartialCommitJob = null
    lastWakeTranscript = ""
    wakeCommittedForUtterance = false
    RuntimeOverlayBus.setWakeWordActive(false)
    RuntimeOverlayBus.setWakeRmsLevel(0f)
    if (clearStatus) {
      RuntimeOverlayBus.setWakeStatusText("Paused")
    }
    mainHandler.post {
      try {
        wakeRecognizer?.cancel()
        wakeRecognizer?.destroy()
      } catch (_: Exception) {}
      wakeRecognizer = null
    }
  }

  private fun startAndroidWakeRecognizer(sessionId: Long) {
    mainHandler.post {
      if (!wakeEnabled || sessionId != wakeSessionId) {
        isWakeHandingOff.set(false)
        return@post
      }
      if (isSpeakingNow() || activeResultCallback != null) {
        isWakeHandingOff.set(false)
        scheduleNextWakeCycle(sessionId, delayMs = 600L)
        return@post
      }
      try {
        runCatching {
          wakeRecognizer?.cancel()
          wakeRecognizer?.destroy()
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        wakeRecognizer = recognizer
        lastWakeTranscript = ""
        wakeCommittedForUtterance = false
        wakePartialCommitJob?.cancel()

        recognizer.setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              if (!wakeEnabled || sessionId != wakeSessionId) return
              wakeConsecutiveBusyErrors = 0
              val modeLabel = if (wakePreferOffline) "offline-first" else "Android STT"
              RuntimeOverlayBus.setWakeStatusText("Listening hands-free ($modeLabel)")
            }

            override fun onBeginningOfSpeech() {
              if (!wakeEnabled || sessionId != wakeSessionId) return
              RuntimeOverlayBus.setWakeStatusText("Hearing speech…")
            }

            override fun onRmsChanged(rmsdB: Float) {
              if (!wakeEnabled || sessionId != wakeSessionId) return
              val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
              RuntimeOverlayBus.setWakeRmsLevel(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
              if (!wakeEnabled || sessionId != wakeSessionId) return
              RuntimeOverlayBus.setWakeRmsLevel(0f)
            }

            override fun onPartialResults(partialResults: Bundle?) {
              if (!wakeEnabled || sessionId != wakeSessionId || wakeCommittedForUtterance) return
              val matches =
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
              val bestText = matches.firstOrNull()?.trim().orEmpty()
              if (bestText.isNotEmpty()) {
                lastWakeTranscript = bestText
                RuntimeOverlayBus.setWakeLastHeard(bestText)
                if (isFastStopCue(bestText)) {
                  onStopCueCallback?.invoke()
                }
              }
              val matched = matches.firstNotNullOfOrNull { WakeWordMatcher.match(it) } ?: return
              wakePartialCommitJob?.cancel()
              wakePartialCommitJob =
                scope.launch {
                  // Wait briefly so trailing commands ("Hey Roamie open YouTube") finish arriving
                  delay(480L)
                  if (!wakeEnabled || sessionId != wakeSessionId || wakeCommittedForUtterance) return@launch
                  val finalMatch = WakeWordMatcher.match(lastWakeTranscript) ?: matched
                  commitWakeWordMatch(sessionId, finalMatch)
                }
            }

            override fun onResults(results: Bundle?) {
              if (!wakeEnabled || sessionId != wakeSessionId || wakeCommittedForUtterance) {
                return
              }
              wakePartialCommitJob?.cancel()
              val matches =
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
              val best = matches.firstOrNull()?.trim().orEmpty()
              if (best.isNotEmpty()) {
                RuntimeOverlayBus.setWakeLastHeard(best)
              }
              val matched =
                matches.firstNotNullOfOrNull { WakeWordMatcher.match(it) }
                  ?: WakeWordMatcher.match(lastWakeTranscript)
              if (matched != null) {
                commitWakeWordMatch(sessionId, matched)
              } else {
                releaseWakeRecognizerAndRestart(sessionId, delayMs = 240L)
              }
            }

            override fun onError(error: Int) {
              if (!wakeEnabled || sessionId != wakeSessionId || wakeCommittedForUtterance) {
                return
              }
              wakePartialCommitJob?.cancel()
              val partialMatch = WakeWordMatcher.match(lastWakeTranscript)
              if (partialMatch != null) {
                commitWakeWordMatch(sessionId, partialMatch)
                return
              }
              // Adaptively fall back if offline language pack is missing or unsupported
              val isOfflinePackFailure =
                error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                  error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                  error == SpeechRecognizer.ERROR_NETWORK ||
                  error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                  error == SpeechRecognizer.ERROR_CLIENT
              if (isOfflinePackFailure && wakePreferOffline) {
                wakeOfflineFailureCount++
                if (wakeOfflineFailureCount >= 1) {
                  wakePreferOffline = false
                  RuntimeOverlayBus.setWakeStatusText("Offline pack missing — switched to Android STT")
                }
              }
              if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
                wakeUseDefaultLocale = false
              }
              val nextDelay =
                when (error) {
                  SpeechRecognizer.ERROR_NO_MATCH,
                  SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 260L
                  SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    wakeConsecutiveBusyErrors++
                    (650L * wakeConsecutiveBusyErrors.coerceAtMost(3))
                  }
                  SpeechRecognizer.ERROR_AUDIO -> 900L
                  SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    RuntimeOverlayBus.setWakeStatusText("Mic permission required")
                    stopWakeWordDetection(clearStatus = false)
                    return
                  }
                  else -> 520L
                }
              releaseWakeRecognizerAndRestart(sessionId, delayMs = nextDelay)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
          }
        )

        val localeTag =
          if (wakeUseDefaultLocale) Locale.getDefault().toLanguageTag() else "en-US"
        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(
              RecognizerIntent.EXTRA_LANGUAGE_MODEL,
              RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, wakePreferOffline)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(
              RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
              850L,
            )
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 700L)
          }
        recognizer.startListening(intent)
      } catch (_: Exception) {
        releaseWakeRecognizerAndRestart(sessionId, delayMs = 800L)
      }
    }
  }

  private fun releaseWakeRecognizerAndRestart(sessionId: Long, delayMs: Long) {
    mainHandler.post {
      runCatching {
        wakeRecognizer?.cancel()
        wakeRecognizer?.destroy()
      }
      wakeRecognizer = null
      isWakeHandingOff.set(false)
      RuntimeOverlayBus.setWakeRmsLevel(0f)
      if (wakeEnabled && sessionId == wakeSessionId) {
        scheduleNextWakeCycle(sessionId, delayMs = delayMs)
      }
    }
  }

  private fun commitWakeWordMatch(sessionId: Long, match: WakeWordMatch) {
    mainHandler.post {
      if (!wakeEnabled || sessionId != wakeSessionId || wakeCommittedForUtterance) {
        return@post
      }
      val now = System.currentTimeMillis()
      if (now - lastWakeTriggerAtMs < 1300L) {
        releaseWakeRecognizerAndRestart(sessionId, delayMs = 300L)
        return@post
      }
      lastWakeTriggerAtMs = now
      wakeCommittedForUtterance = true
      val cb = wakeCallback
      RuntimeOverlayBus.setWakeStatusText("Woke on \"${match.matchedAlias}\"")
      RuntimeOverlayBus.setWakeLastHeard(match.matchedAlias)
      stopWakeWordDetection(clearStatus = false)
      cb?.invoke(match)
    }
  }

  // Idle Groq Whisper upload intentionally removed: idle wake always uses local RMS gate + offline SpeechRecognizer.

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
    voiceOutputManager.speak(
      text = text,
      mode = mode,
      character = character,
      geminiApiKey = geminiApiKey,
      geminiTtsVoice = geminiTtsVoice,
      fishApiKey = fishApiKey,
      fishReferenceId = fishReferenceId,
      flush = true,
      onFallbackNotice = onFallbackNotice,
    )
  }

  fun speakSentenceChunk(
    sentence: String,
    mode: VoiceOutputMode,
    character: CompanionCharacter,
    isFirstChunk: Boolean,
  ) {
    voiceOutputManager.speakSentenceChunk(sentence, mode, character, isFirstChunk)
  }

  fun stopSpeaking() {
    voiceOutputManager.stopSpeaking()
  }

  fun release() {
    stopListening()
    stopWakeWordDetection()
    voiceOutputManager.release()
  }
}
