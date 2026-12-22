package com.example.ai

import com.example.data.RuntimeOverlayBus
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * Lightweight OkHttp WebSocket client for optional Gemini Live real-time bidirectional sessions.
 * Uses wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent
 * Gracefully falls back to standard Hybrid Credit-Saver when disconnected, missing key, or rejected.
 */
class GeminiLiveClient {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket keeps connection open
      .pingInterval(20, TimeUnit.SECONDS)
      .build()

  @Volatile private var activeSocket: WebSocket? = null
  private val connected = AtomicBoolean(false)

  fun isConnected(): Boolean = connected.get() && activeSocket != null

  /**
   * Sends a single prompt over Gemini Live WebSocket (opening/setting up a session if needed),
   * streaming partial text deltas via [onPartialText] and returning the complete spoken reply.
   */
  suspend fun sendTurn(
    apiKey: String,
    prompt: String,
    systemInstruction: String,
    modelId: String = DEFAULT_LIVE_MODEL,
    onPartialText: (String) -> Unit = {},
  ): Result<String> {
    val cleanKey = apiKey.trim()
    if (cleanKey.isBlank()) {
      return Result.failure(IllegalArgumentException("Gemini API key is required for Live mode."))
    }

    return suspendCancellableCoroutine { cont ->
      val wsUrl =
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$cleanKey"
      val textBuffer = StringBuilder()
      val resumed = AtomicBoolean(false)

      fun finish(res: Result<String>) {
        if (resumed.compareAndSet(false, true)) {
          connected.set(false)
          RuntimeOverlayBus.setGeminiLiveConnected(false)
          runCatching { activeSocket?.close(1000, "done") }
          activeSocket = null
          if (cont.isActive) cont.resume(res)
        }
      }

      val request = Request.Builder().url(wsUrl).build()
      val socket =
        client.newWebSocket(
          request,
          object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
              connected.set(true)
              RuntimeOverlayBus.setGeminiLiveConnected(true)
              val normalizedModel =
                if (modelId.startsWith("models/")) modelId else "models/$modelId"
              val setupMsg =
                JSONObject().put(
                  "setup",
                  JSONObject()
                    .put("model", normalizedModel)
                    .put(
                      "generationConfig",
                      JSONObject().put("responseModalities", JSONArray().put("TEXT")),
                    )
                    .put(
                      "systemInstruction",
                      JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction.take(1500))),
                      ),
                    ),
                )
              webSocket.send(setupMsg.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
              try {
                val obj = JSONObject(text)
                if (obj.has("setupComplete")) {
                  val clientContent =
                    JSONObject().put(
                      "clientContent",
                      JSONObject()
                        .put(
                          "turns",
                          JSONArray().put(
                            JSONObject()
                              .put("role", "user")
                              .put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", prompt)),
                              )
                          ),
                        )
                        .put("turnComplete", true),
                    )
                  webSocket.send(clientContent.toString())
                  return
                }

                val serverContent = obj.optJSONObject("serverContent") ?: return
                val modelTurn = serverContent.optJSONObject("modelTurn")
                val parts = modelTurn?.optJSONArray("parts")
                if (parts != null) {
                  for (i in 0 until parts.length()) {
                    val delta = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (delta.isNotEmpty()) {
                      textBuffer.append(delta)
                      onPartialText(textBuffer.toString())
                    }
                  }
                }
                if (serverContent.optBoolean("turnComplete", false)) {
                  val finalStr = textBuffer.toString().trim()
                  if (finalStr.isNotEmpty()) {
                    finish(Result.success(finalStr))
                  } else {
                    finish(Result.failure(IllegalStateException("Gemini Live returned empty text.")))
                  }
                }
              } catch (e: Exception) {
                finish(Result.failure(e))
              }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              finish(Result.failure(t))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
              if (!resumed.get()) {
                val partial = textBuffer.toString().trim()
                if (partial.isNotEmpty()) {
                  finish(Result.success(partial))
                } else {
                  finish(Result.failure(IllegalStateException("Gemini Live closed ($code): $reason")))
                }
              }
            }
          },
        )
      activeSocket = socket

      cont.invokeOnCancellation {
        connected.set(false)
        RuntimeOverlayBus.setGeminiLiveConnected(false)
        runCatching { socket.cancel() }
        if (activeSocket === socket) activeSocket = null
      }
    }
  }

  fun disconnect() {
    connected.set(false)
    RuntimeOverlayBus.setGeminiLiveConnected(false)
    runCatching { activeSocket?.close(1000, "client_disconnect") }
    activeSocket = null
  }

  companion object {
    const val DEFAULT_LIVE_MODEL = "gemini-2.0-flash-exp"
  }
}
