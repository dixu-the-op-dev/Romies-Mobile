package com.example.ai

import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class OfflineGemmaVariant(
  val id: String,
  val displayName: String,
  val fileName: String,
  val downloadUrl: String,
  val approxSizeLabel: String,
  val minExpectedBytes: Long,
  val summary: String,
) {
  GEMMA_4_E2B(
    id = "gemma-4-E2B-it",
    displayName = "Gemma 4 E2B (Offline)",
    fileName = "gemma-4-E2B-it.litertlm",
    downloadUrl =
      "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
    approxSizeLabel = "~2.58 GB",
    minExpectedBytes = 100_000_000L,
    summary = "Recommended on-device Gemma 4 model for offline chat & reasoning (CPU/GPU).",
  ),
  GEMMA_4_E4B(
    id = "gemma-4-E4B-it",
    displayName = "Gemma 4 E4B (Offline Pro)",
    fileName = "gemma-4-E4B-it.litertlm",
    downloadUrl =
      "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
    approxSizeLabel = "~3.66 GB",
    minExpectedBytes = 150_000_000L,
    summary = "Higher-capacity Gemma 4 E4B for stronger multi-step offline reasoning (8GB+ RAM).",
  ),
  QWEN_3_06B(
    id = "Qwen3-0.6B",
    displayName = "Qwen3 0.6B (Compact Offline)",
    fileName = "Qwen3-0.6B.litertlm",
    downloadUrl =
      "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
    approxSizeLabel = "~0.60 GB",
    minExpectedBytes = 50_000_000L,
    summary = "Ultra-lightweight 600 MB offline fallback for phones with limited RAM/storage.",
  );

  companion object {
    fun fromId(id: String?): OfflineGemmaVariant =
      entries.firstOrNull {
        it.id.equals(id, ignoreCase = true) || it.fileName.equals(id, ignoreCase = true)
      } ?: GEMMA_4_E2B
  }
}

data class OfflineModelStatus(
  val installedSizesById: Map<String, Long> = emptyMap(),
  val downloadingVariantId: String? = null,
  val downloadProgress: Float = 0f,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val loadedVariantId: String? = null,
  val activeBackend: String = "",
  val isBusy: Boolean = false,
  val lastError: String? = null,
) {
  fun isInstalled(variant: OfflineGemmaVariant): Boolean =
    (installedSizesById[variant.id] ?: 0L) > 0L

  val hasAnyInstalled: Boolean
    get() = installedSizesById.values.any { it > 0L }
}

/**
 * Manages offline `.litertlm` Gemma 4 model weights (download, local import, deletion) and
 * drives LiteRT-LM [Engine] / [Conversation] strictly on a dedicated single-thread executor.
 */
class OfflineGemmaEngine(context: Context) {
  private val appContext = context.applicationContext
  private val modelsDir = File(appContext.filesDir, "offline_models").apply { mkdirs() }
  private val engineExecutor = Executors.newSingleThreadExecutor()
  private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
  private val mutex = Mutex()
  @Suppress("unused") private val lifecycleScope = CoroutineScope(SupervisorJob() + engineDispatcher)

  private val downloadClient =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  private var engine: Engine? = null
  private var loadedPath: String? = null
  private var loadedBackendLabel: String = ""

  private val _status = MutableStateFlow(OfflineModelStatus())
  val status: StateFlow<OfflineModelStatus> = _status.asStateFlow()

  init {
    refreshInstalledModels()
  }

  fun modelFileFor(variant: OfflineGemmaVariant): File = File(modelsDir, variant.fileName)

  fun refreshInstalledModels(): Map<String, Long> {
    if (!modelsDir.exists()) modelsDir.mkdirs()
    val map =
      OfflineGemmaVariant.entries.associate { variant ->
        val file = modelFileFor(variant)
        val len = if (file.exists() && file.length() > 1024L) file.length() else 0L
        variant.id to len
      }
    _status.update { it.copy(installedSizesById = map) }
    return map
  }

  suspend fun downloadModel(
    variant: OfflineGemmaVariant,
    hfToken: String = "",
  ): Result<File> =
    withContext(Dispatchers.IO) {
      if (_status.value.downloadingVariantId != null) {
        return@withContext Result.failure(IllegalStateException("Another offline model download is in progress."))
      }
      if (!modelsDir.exists()) modelsDir.mkdirs()
      val targetFile = modelFileFor(variant)
      val partFile = File(modelsDir, "${variant.fileName}.part")

      _status.update {
        it.copy(
          downloadingVariantId = variant.id,
          downloadProgress = 0f,
          downloadedBytes = 0L,
          totalBytes = 0L,
          lastError = null,
        )
      }

      try {
        val reqBuilder =
          Request.Builder()
            .url(variant.downloadUrl)
            .addHeader("User-Agent", "RoamiesMobile/1.0")
            .get()
        val cleanToken = hfToken.trim()
        if (cleanToken.isNotEmpty()) {
          reqBuilder.addHeader("Authorization", "Bearer $cleanToken")
        }

        downloadClient.newCall(reqBuilder.build()).execute().use { resp ->
          if (!resp.isSuccessful) {
            val hint =
              when (resp.code) {
                401, 403 ->
                  "Hugging Face requires accepting the Gemma license and pasting a Read HF Token (${resp.code}). You can also tap 'Import .litertlm' if downloaded via browser."
                else -> "Download failed (${resp.code}): ${resp.message}"
              }
            _status.update { it.copy(downloadingVariantId = null, lastError = hint) }
            return@withContext Result.failure(IllegalStateException(hint))
          }

          val body =
            resp.body ?: run {
              val msg = "Empty download stream."
              _status.update { it.copy(downloadingVariantId = null, lastError = msg) }
              return@withContext Result.failure(IllegalStateException(msg))
            }

          val total = body.contentLength().coerceAtLeast(0L)
          val buffer = ByteArray(64 * 1024)
          var written = 0L

          body.byteStream().use { input ->
            FileOutputStream(partFile).use { output ->
              while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
                written += read
                val pct = if (total > 0L) (written.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _status.update {
                  it.copy(
                    downloadProgress = pct,
                    downloadedBytes = written,
                    totalBytes = total,
                  )
                }
              }
              output.fd.sync()
            }
          }

          if (written < 10_000_000L) {
            partFile.delete()
            val msg =
              "Downloaded file was too small ($written bytes — likely an auth redirect). Accept the Gemma terms & paste an HF token, or use 'Import .litertlm'."
            _status.update { it.copy(downloadingVariantId = null, lastError = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
          }

          if (targetFile.exists()) targetFile.delete()
          if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
          }

          refreshInstalledModels()
          _status.update {
            it.copy(
              downloadingVariantId = null,
              downloadProgress = 1f,
              lastError = null,
            )
          }
          Result.success(targetFile)
        }
      } catch (e: Exception) {
        partFile.delete()
        val msg = e.message ?: "Offline model download interrupted."
        _status.update { it.copy(downloadingVariantId = null, lastError = msg) }
        Result.failure(IllegalStateException(msg, e))
      }
    }

  suspend fun importLocalModelUri(
    uri: Uri,
    variant: OfflineGemmaVariant,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      try {
        if (!modelsDir.exists()) modelsDir.mkdirs()
        val targetFile = modelFileFor(variant)
        val partFile = File(modelsDir, "${variant.fileName}.import")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(partFile).use { output ->
            input.copyTo(output, bufferSize = 64 * 1024)
            output.fd.sync()
          }
        } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))

        if (partFile.length() < 1024L) {
          partFile.delete()
          return@withContext Result.failure(IllegalStateException("Selected .litertlm file is empty."))
        }
        releaseEngineSync()
        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
          partFile.copyTo(targetFile, overwrite = true)
          partFile.delete()
        }
        refreshInstalledModels()
        _status.update { it.copy(lastError = null) }
        Result.success(targetFile)
      } catch (e: Exception) {
        val msg = e.message ?: "Failed to import .litertlm file."
        _status.update { it.copy(lastError = msg) }
        Result.failure(IllegalStateException(msg, e))
      }
    }

  suspend fun deleteModel(variant: OfflineGemmaVariant) =
    withContext(engineDispatcher) {
      mutex.withLock {
        val file = modelFileFor(variant)
        if (loadedPath == file.absolutePath) {
          closeEngineLocked()
        }
        file.delete()
        File(modelsDir, "${variant.fileName}.part").delete()
        refreshInstalledModels()
      }
    }

  suspend fun testOfflineModel(modelId: String): Result<String> =
    withContext(engineDispatcher) {
      val variant = OfflineGemmaVariant.fromId(modelId)
      val file = modelFileFor(variant)
      if (!file.exists() || file.length() <= 1024L) {
        return@withContext Result.failure(
          IllegalStateException(
            "${variant.displayName} is not downloaded yet. Download or import ${variant.fileName} first."
          )
        )
      }
      mutex.withLock {
        _status.update { it.copy(isBusy = true, lastError = null) }
        try {
          val active = ensureEngineInitializedLocked(variant, file)
          active.createConversation(
            ConversationConfig(
              systemInstruction = Contents.of("Reply concisely."),
              samplerConfig = SamplerConfig(topK = 16, topP = 0.95, temperature = 0.2),
            )
          ).use { conv ->
            val sb = StringBuilder()
            conv.sendMessageAsync("Reply with OK.").collect { chunk -> sb.append(chunk.toString()) }
            val text = sb.toString().trim().ifBlank { "Ready" }
            _status.update { it.copy(isBusy = false, lastError = null) }
            Result.success("${variant.displayName} offline ready ($loadedBackendLabel): ${text.take(40)}")
          }
        } catch (e: Exception) {
          val msg = "Offline Gemma load error: ${e.message ?: "Failed to initialize"}"
          _status.update { it.copy(isBusy = false, lastError = msg) }
          Result.failure(IllegalStateException(msg, e))
        }
      }
    }

  suspend fun generateOffline(
    modelId: String,
    systemPrompt: String,
    userPrompt: String,
  ): Result<String> =
    withContext(engineDispatcher) {
      val variant = OfflineGemmaVariant.fromId(modelId)
      val file = modelFileFor(variant)
      if (!file.exists() || file.length() <= 1024L) {
        return@withContext Result.failure(
          IllegalStateException(
            "${variant.displayName} (${variant.fileName}) is missing. Download or import it in Model -> Offline Gemma 4."
          )
        )
      }
      mutex.withLock {
        _status.update { it.copy(isBusy = true, lastError = null) }
        try {
          val active = ensureEngineInitializedLocked(variant, file)
          runSingleConversation(active, systemPrompt, userPrompt)
        } catch (gpuOrRuntimeErr: Exception) {
          // Automatic GPU -> CPU fallback if device OpenCL runtime fails on first reply
          if (loadedBackendLabel == "GPU") {
            closeEngineLocked()
            return@withLock try {
              val cpuEngine = initializeSpecificBackendLocked(variant, file, Backend.CPU(), "CPU")
              runSingleConversation(cpuEngine, systemPrompt, userPrompt)
            } catch (cpuErr: Exception) {
              val msg = "Offline Gemma error: ${cpuErr.message ?: gpuOrRuntimeErr.message}"
              _status.update { it.copy(isBusy = false, lastError = msg) }
              Result.failure(IllegalStateException(msg, cpuErr))
            }
          }
          val msg = "Offline Gemma error: ${gpuOrRuntimeErr.message ?: "Inference failed"}"
          _status.update { it.copy(isBusy = false, lastError = msg) }
          Result.failure(IllegalStateException(msg, gpuOrRuntimeErr))
        }
      }
    }

  private suspend fun runSingleConversation(
    activeEngine: Engine,
    systemPrompt: String,
    userPrompt: String,
  ): Result<String> {
    var conv: Conversation? = null
    return try {
      conv =
        activeEngine.createConversation(
          ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            samplerConfig = SamplerConfig(topK = 24, topP = 0.95, temperature = 0.35),
          )
        )
      val out = StringBuilder()
      conv.sendMessageAsync(userPrompt).collect { chunk -> out.append(chunk.toString()) }
      val resultText = out.toString().trim()
      _status.update { it.copy(isBusy = false, lastError = null) }
      if (resultText.isBlank()) {
        Result.failure(IllegalStateException("Offline Gemma returned an empty response."))
      } else {
        Result.success(resultText)
      }
    } finally {
      runCatching { conv?.close() }
      _status.update { it.copy(isBusy = false) }
    }
  }

  private fun ensureEngineInitializedLocked(variant: OfflineGemmaVariant, file: File): Engine {
    val existing = engine
    if (existing != null && loadedPath == file.absolutePath) {
      return existing
    }
    closeEngineLocked()
    return try {
      initializeSpecificBackendLocked(variant, file, Backend.GPU(), "GPU")
    } catch (_: Exception) {
      initializeSpecificBackendLocked(variant, file, Backend.CPU(), "CPU")
    }
  }

  private fun initializeSpecificBackendLocked(
    variant: OfflineGemmaVariant,
    file: File,
    backend: Backend,
    backendLabel: String,
  ): Engine {
    val cfg =
      EngineConfig(
        modelPath = file.absolutePath,
        backend = backend,
        cacheDir = appContext.cacheDir.absolutePath,
      )
    val candidate = Engine(cfg)
    candidate.initialize()
    engine = candidate
    loadedPath = file.absolutePath
    loadedBackendLabel = backendLabel
    _status.update {
      it.copy(
        loadedVariantId = variant.id,
        activeBackend = backendLabel,
        lastError = null,
      )
    }
    return candidate
  }

  private fun closeEngineLocked() {
    val e = engine
    engine = null
    loadedPath = null
    loadedBackendLabel = ""
    _status.update { it.copy(loadedVariantId = null, activeBackend = "") }
    if (e != null) {
      runCatching { e.close() }
    }
  }

  suspend fun releaseEngineSync() {
    withContext(engineDispatcher) {
      mutex.withLock { closeEngineLocked() }
    }
  }
}
