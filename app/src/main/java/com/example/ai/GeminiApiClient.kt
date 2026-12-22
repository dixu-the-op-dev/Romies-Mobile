package com.example.ai

import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class GeneratedImageResult(
  val imageBytes: ByteArray,
  val mimeType: String,
  val caption: String,
)

class GeminiApiClient {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  private fun sanitizeKey(raw: String): String =
    raw.trim().trim('"', '\'', '`', '\n', '\r', ' ')

  private fun buildEndpoints(model: String, key: String): List<Pair<String, Boolean>> {
    val devUrl = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
    val encodedKey = java.net.URLEncoder.encode(key, "UTF-8")
    val vertexExpressUrl =
      "https://aiplatform.googleapis.com/v1beta1/publishers/google/models/$model:generateContent?key=$encodedKey"
    return if (key.startsWith("AQ.")) {
      listOf(devUrl to true, vertexExpressUrl to true)
    } else {
      listOf(devUrl to true, vertexExpressUrl to true)
    }
  }

  suspend fun testSpeechConnection(apiKey: String, voiceName: String = "Charon"): Result<String> =
    withContext(Dispatchers.IO) {
      val trimmedKey = sanitizeKey(apiKey)
      if (trimmedKey.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Enter a Gemini API key first."))
      }

      val result = synthesizeSpeechWav(trimmedKey, "Voice check online.", voiceName)
      result.fold(
        onSuccess = { wav ->
          Result.success("Gemini Speech ready ($voiceName • ${wav.size / 1024} KB audio)")
        },
        onFailure = { err -> Result.failure(err) },
      )
    }

  suspend fun testImageConnection(apiKey: String): Result<String> =
    withContext(Dispatchers.IO) {
      val trimmedKey = sanitizeKey(apiKey)
      if (trimmedKey.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Enter a Gemini API key first."))
      }

      val result = generateImage(trimmedKey, "A minimal glowing mint-teal LED orb on dark slate")
      result.fold(
        onSuccess = { img ->
          Result.success("Gemini Image ready (${img.imageBytes.size / 1024} KB ${img.mimeType})")
        },
        onFailure = { err -> Result.failure(err) },
      )
    }

  suspend fun synthesizeSpeechWav(
    apiKey: String,
    text: String,
    voiceName: String = "Charon",
  ): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      val trimmedKey = sanitizeKey(apiKey)
      if (trimmedKey.isBlank()) {
        return@withContext Result.failure(
          IllegalStateException("Gemini API key is missing for speech generation.")
        )
      }

      val payload =
        JSONObject().apply {
          put(
            "contents",
            JSONArray().apply {
              put(
                JSONObject().apply {
                  put("role", "user")
                  put(
                    "parts",
                    JSONArray().apply {
                      put(JSONObject().put("text", text.trim()))
                    },
                  )
                }
              )
            },
          )
          put(
            "generationConfig",
            JSONObject().apply {
              put("responseModalities", JSONArray().apply { put("AUDIO") })
              put(
                "speechConfig",
                JSONObject().apply {
                  put(
                    "voiceConfig",
                    JSONObject().apply {
                      put(
                        "prebuiltVoiceConfig",
                        JSONObject().apply { put("voiceName", voiceName) },
                      )
                    },
                  )
                },
              )
            },
          )
        }

      val models = listOf(GEMINI_TTS_MODEL, GEMINI_TTS_FALLBACK_MODEL)
      var lastError: Throwable = IllegalStateException("Gemini speech generation failed.")

      for (model in models) {
        for ((url, attachHeader) in buildEndpoints(model, trimmedKey)) {
          val reqBuilder =
            Request.Builder()
              .url(url)
              .post(payload.toString().toRequestBody(jsonMediaType))
          if (attachHeader) {
            reqBuilder.addHeader("x-goog-api-key", trimmedKey)
          }
          val request = reqBuilder.build()
          try {
            httpClient.newCall(request).execute().use { response ->
              val raw = response.body?.string().orEmpty()
              if (!response.isSuccessful) {
                lastError = IllegalStateException(parseApiError(response.code, raw, "Speech"))
                if (response.code == 400 || response.code == 404 || response.code == 401 || response.code == 403) {
                  return@use
                }
                return@withContext Result.failure(lastError)
              }
              val audioResult = extractAudioPcmAndWrapWav(raw)
              if (audioResult != null) {
                return@withContext Result.success(audioResult)
              } else {
                lastError = IllegalStateException("Gemini TTS returned no audio payload.")
              }
            }
          } catch (e: IOException) {
            lastError = IOException("Gemini Speech network error: ${e.message ?: "Timed out"}")
          } catch (e: Exception) {
            lastError = e
          }
        }
      }

      Result.failure(lastError)
    }

  suspend fun generateImage(
    apiKey: String,
    prompt: String,
    referenceImageJpeg: ByteArray? = null,
  ): Result<GeneratedImageResult> =
    withContext(Dispatchers.IO) {
      val trimmedKey = sanitizeKey(apiKey)
      if (trimmedKey.isBlank()) {
        return@withContext Result.failure(
          IllegalStateException("Gemini API key is missing for image generation.")
        )
      }
      val cleanPrompt = prompt.trim()
      if (cleanPrompt.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Image prompt cannot be empty."))
      }

      val models = listOf(GEMINI_IMAGE_MODEL, GEMINI_IMAGE_FALLBACK_MODEL)
      var lastError: Throwable = IllegalStateException("Gemini image generation failed.")

      for (model in models) {
        val parts = JSONArray()
        if (referenceImageJpeg != null && referenceImageJpeg.isNotEmpty()) {
          val refB64 = Base64.encodeToString(referenceImageJpeg, Base64.NO_WRAP)
          parts.put(
            JSONObject().apply {
              put(
                "inlineData",
                JSONObject().apply {
                  put("mimeType", "image/jpeg")
                  put("data", refB64)
                },
              )
            }
          )
        }
        parts.put(JSONObject().put("text", cleanPrompt))

        val payload =
          JSONObject().apply {
            put(
              "contents",
              JSONArray().apply {
                put(
                  JSONObject().apply {
                    put("role", "user")
                    put("parts", parts)
                  }
                )
              },
            )
            put(
              "generationConfig",
              JSONObject().apply {
                put("responseModalities", JSONArray().apply { put("TEXT"); put("IMAGE") })
              },
            )
          }

        for ((url, attachHeader) in buildEndpoints(model, trimmedKey)) {
          val reqBuilder =
            Request.Builder()
              .url(url)
              .post(payload.toString().toRequestBody(jsonMediaType))
          if (attachHeader) {
            reqBuilder.addHeader("x-goog-api-key", trimmedKey)
          }
          val request = reqBuilder.build()

          try {
            httpClient.newCall(request).execute().use { response ->
              val raw = response.body?.string().orEmpty()
              if (!response.isSuccessful) {
                lastError = IllegalStateException(parseApiError(response.code, raw, "Image"))
                if (response.code == 404 || response.code == 400 || response.code == 401 || response.code == 403) {
                  return@use
                }
                return@withContext Result.failure(lastError)
              }
              val parsed = extractGeneratedImage(raw)
              if (parsed != null) {
                return@withContext Result.success(parsed)
              } else {
                lastError = IllegalStateException("Gemini returned text without an image.")
              }
            }
          } catch (e: IOException) {
            lastError = IOException("Gemini Image network error: ${e.message ?: "Timed out"}")
          } catch (e: Exception) {
            lastError = e
          }
        }
      }

      // Clean fallback to Imagen 3 (:predict) if generateContent image models failed or returned no image
      val imagenPayload =
        JSONObject().apply {
          put(
            "instances",
            JSONArray().put(JSONObject().put("prompt", cleanPrompt)),
          )
          put(
            "parameters",
            JSONObject().apply {
              put("sampleCount", 1)
            },
          )
        }
      val imagenUrl = "https://generativelanguage.googleapis.com/v1beta/models/$IMAGEN_FALLBACK_MODEL:predict"
      val imagenReq =
        Request.Builder()
          .url(imagenUrl)
          .addHeader("x-goog-api-key", trimmedKey)
          .post(imagenPayload.toString().toRequestBody(jsonMediaType))
          .build()
      try {
        httpClient.newCall(imagenReq).execute().use { response ->
          val raw = response.body?.string().orEmpty()
          if (response.isSuccessful) {
            extractImagenPredictResult(raw, cleanPrompt)?.let {
              return@withContext Result.success(it)
            }
          } else if (lastError.message.isNullOrBlank()) {
            lastError = IllegalStateException(parseApiError(response.code, raw, "Image"))
          }
        }
      } catch (_: Exception) {}

      Result.failure(lastError)
    }

  private fun extractGeneratedImage(rawBody: String): GeneratedImageResult? {
    return try {
      val root = JSONObject(rawBody)
      val candidates = root.optJSONArray("candidates") ?: return null
      if (candidates.length() == 0) return null
      val parts =
        candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return null

      var imageBytes: ByteArray? = null
      var imageMime = "image/png"
      val captionBuilder = StringBuilder()

      for (i in 0 until parts.length()) {
        val part = parts.getJSONObject(i)
        val txt = part.optString("text", "")
        if (txt.isNotBlank()) {
          if (captionBuilder.isNotEmpty()) captionBuilder.append(' ')
          captionBuilder.append(txt.trim())
        }
        val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
        val b64 = inline.optString("data", "")
        val mime = inline.optString("mimeType", inline.optString("mime_type", "image/png"))
        if (b64.isNotBlank() && mime.startsWith("image/", ignoreCase = true)) {
          imageBytes = Base64.decode(b64, Base64.DEFAULT)
          imageMime = mime
        }
      }

      val bytes = imageBytes ?: return null
      // Verify bytes actually decode cleanly as an in-memory Bitmap before recycling check bitmap
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
      if (opts.outWidth <= 0 || opts.outHeight <= 0) {
        val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        full.recycle()
      }
      GeneratedImageResult(
        imageBytes = bytes,
        mimeType = imageMime,
        caption = captionBuilder.toString().trim(),
      )
    } catch (_: Exception) {
      null
    }
  }

  private fun extractImagenPredictResult(rawBody: String, prompt: String): GeneratedImageResult? {
    return try {
      val root = JSONObject(rawBody)
      val predictions = root.optJSONArray("predictions") ?: return null
      if (predictions.length() == 0) return null
      val first = predictions.optJSONObject(0) ?: return null
      val b64 = first.optString("bytesBase64Encoded", "")
      if (b64.isBlank()) return null
      val mime = first.optString("mimeType", "image/png").ifBlank { "image/png" }
      val bytes = Base64.decode(b64, Base64.DEFAULT)
      if (bytes.isEmpty()) return null
      GeneratedImageResult(
        imageBytes = bytes,
        mimeType = mime,
        caption = prompt.take(80),
      )
    } catch (_: Exception) {
      null
    }
  }

  private fun extractAudioPcmAndWrapWav(rawBody: String): ByteArray? {
    return try {
      val root = JSONObject(rawBody)
      val candidates = root.optJSONArray("candidates") ?: return null
      if (candidates.length() == 0) return null
      val parts =
        candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return null

      for (i in 0 until parts.length()) {
        val part = parts.getJSONObject(i)
        val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
        val base64Audio = inline.optString("data", "")
        if (base64Audio.isBlank()) continue
        val mimeType =
          inline.optString("mimeType", inline.optString("mime_type", "audio/L16;codec=pcm;rate=24000"))
        val rawBytes = Base64.decode(base64Audio, Base64.DEFAULT)

        return if (mimeType.contains("wav", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true)) {
          rawBytes
        } else {
          val sampleRate = parseSampleRate(mimeType)
          wrapPcmAsWav(rawBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
        }
      }
      null
    } catch (_: Exception) {
      null
    }
  }

  private fun parseSampleRate(mimeType: String): Int {
    val match = Regex("rate=(\\d+)").find(mimeType)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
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
        putInt(16) // Subchunk1Size for PCM
        putShort(1.toShort()) // AudioFormat = 1 (PCM)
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

  private fun parseApiError(code: Int, rawBody: String, feature: String): String {
    return try {
      val msg = JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
      val snippet = msg.ifBlank { rawBody.take(260).trim() }
      if (snippet.isNotBlank()) "Gemini $feature ($code): $snippet"
      else "Gemini $feature returned HTTP $code."
    } catch (_: Exception) {
      val snippet = rawBody.take(260).trim()
      if (snippet.isNotBlank()) "Gemini $feature ($code): $snippet"
      else "Gemini $feature returned HTTP $code."
    }
  }

  companion object {
    const val GEMINI_TTS_MODEL = "gemini-2.5-flash-preview-tts"
    const val GEMINI_TTS_FALLBACK_MODEL = "gemini-2.5-flash-tts"
    const val GEMINI_IMAGE_MODEL = "gemini-2.5-flash-image"
    const val GEMINI_IMAGE_FALLBACK_MODEL = "gemini-2.0-flash-preview-image-generation"
    const val IMAGEN_FALLBACK_MODEL = "imagen-3.0-generate-002"
  }
}
