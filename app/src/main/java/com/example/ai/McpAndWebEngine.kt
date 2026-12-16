package com.example.ai

import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class McpDiscoveredTool(
  val name: String,
  val description: String,
)

class McpAndWebEngine {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun searchWeb(query: String): Result<String> =
    withContext(Dispatchers.IO) {
      val clean = query.trim()
      if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty query"))

      val encoded = URLEncoder.encode(clean, "UTF-8")
      // 1. Try DuckDuckGo HTML search for concise live web results
      val ddgResult =
        runCatching {
          val req =
            Request.Builder()
              .url("https://html.duckduckgo.com/html/?q=$encoded")
              .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) RoamiesMobile/1.0")
              .get()
              .build()
          httpClient.newCall(req).execute().use { resp ->
            val html = resp.body?.string().orEmpty()
            extractDuckDuckGoResults(html)
          }
        }.getOrNull()

      if (!ddgResult.isNullOrBlank()) {
        return@withContext Result.success(ddgResult)
      }

      // 2. Fallback to Wikipedia REST summary search
      val wikiResult =
        runCatching {
          val req =
            Request.Builder()
              .url(
                "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=4"
              )
              .header("User-Agent", "RoamiesMobile/1.0")
              .get()
              .build()
          httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val arr =
              JSONObject(raw).optJSONObject("query")?.optJSONArray("search") ?: JSONArray()
            buildString {
              for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title")
                val snippet = cleanHtmlText(item.optString("snippet"))
                if (title.isNotBlank()) {
                  append("- ").append(title).append(": ").append(snippet).append("\n")
                }
              }
            }.trim()
          }
        }.getOrNull()

      if (!wikiResult.isNullOrBlank()) {
        Result.success(wikiResult)
      } else {
        Result.failure(IllegalStateException("No web search results found for \"$clean\"."))
      }
    }

  suspend fun fetchWebPageText(url: String): Result<String> =
    withContext(Dispatchers.IO) {
      val safeUrl = if (url.startsWith("http")) url.trim() else "https://${url.trim()}"
      return@withContext try {
        val req =
          Request.Builder()
            .url(safeUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) RoamiesMobile/1.0")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            return@withContext Result.failure(
              IllegalStateException("Webpage fetch failed (${resp.code})")
            )
          }
          val html = resp.body?.string().orEmpty()
          val clean = cleanHtmlText(html).take(5500)
          if (clean.isBlank()) Result.failure(IllegalStateException("Webpage had no readable text."))
          else Result.success(clean)
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  /**
   * Real JSON-RPC 2.0 MCP client supporting HTTP and SSE response streams (`tools/list`).
   */
  suspend fun discoverMcpTools(
    serverUrl: String,
    apiKey: String = "",
  ): Result<List<McpDiscoveredTool>> =
    withContext(Dispatchers.IO) {
      val cleanUrl = serverUrl.trim()
      if (cleanUrl.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Enter an MCP server URL."))
      }

      // Send initialize notification/call (ignore error if stateless server skips initialize)
      val initPayload =
        JSONObject().apply {
          put("jsonrpc", "2.0")
          put("id", 1)
          put("method", "initialize")
          put(
            "params",
            JSONObject().apply {
              put("protocolVersion", "2024-11-05")
              put("capabilities", JSONObject())
              put(
                "clientInfo",
                JSONObject().apply {
                  put("name", "RoamiesMobile")
                  put("version", "0.1.63")
                },
              )
            },
          )
        }
      executeMcpJsonRpc(cleanUrl, apiKey, initPayload)

      val listPayload =
        JSONObject().apply {
          put("jsonrpc", "2.0")
          put("id", 2)
          put("method", "tools/list")
          put("params", JSONObject())
        }

      val rpcResult = executeMcpJsonRpc(cleanUrl, apiKey, listPayload)
      rpcResult.fold(
        onSuccess = { jsonObj ->
          val toolsArr =
            jsonObj.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
          val list = mutableListOf<McpDiscoveredTool>()
          for (i in 0 until toolsArr.length()) {
            val t = toolsArr.optJSONObject(i) ?: continue
            val name = t.optString("name", "")
            if (name.isNotBlank()) {
              list.add(
                McpDiscoveredTool(
                  name = name,
                  description = t.optString("description", "").take(160),
                )
              )
            }
          }
          Result.success(list)
        },
        onFailure = { Result.failure(it) },
      )
    }

  suspend fun callMcpTool(
    serverUrl: String,
    apiKey: String,
    toolName: String,
    argumentsJson: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val argsObj = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
      val payload =
        JSONObject().apply {
          put("jsonrpc", "2.0")
          put("id", System.currentTimeMillis() % 100000)
          put("method", "tools/call")
          put(
            "params",
            JSONObject().apply {
              put("name", toolName)
              put("arguments", argsObj)
            },
          )
        }
      executeMcpJsonRpc(serverUrl.trim(), apiKey, payload).map { json ->
        val contentArr = json.optJSONObject("result")?.optJSONArray("content")
        if (contentArr != null && contentArr.length() > 0) {
          buildString {
            for (i in 0 until contentArr.length()) {
              val item = contentArr.optJSONObject(i) ?: continue
              append(item.optString("text", item.toString())).append("\n")
            }
          }.trim()
        } else {
          json.optJSONObject("result")?.toString() ?: json.toString()
        }
      }
    }

  private fun executeMcpJsonRpc(
    serverUrl: String,
    apiKey: String,
    payload: JSONObject,
  ): Result<JSONObject> {
    return try {
      val builder =
        Request.Builder()
          .url(serverUrl)
          .addHeader("Accept", "application/json, text/event-stream")
          .addHeader("Content-Type", "application/json")
          .post(payload.toString().toRequestBody(jsonMediaType))
      if (apiKey.isNotBlank()) {
        builder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
      }
      httpClient.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty().trim()
        if (!resp.isSuccessful) {
          return Result.failure(IllegalStateException("MCP error (${resp.code}): ${raw.take(140)}"))
        }
        val jsonText =
          if (raw.startsWith("data:") || raw.contains("\ndata:")) {
            raw
              .lineSequence()
              .filter { it.startsWith("data:") }
              .map { it.removePrefix("data:").trim() }
              .lastOrNull { it.startsWith("{") }
              .orEmpty()
          } else raw

        if (jsonText.isBlank()) {
          Result.failure(IllegalStateException("MCP server returned empty response."))
        } else {
          val parsed = JSONObject(jsonText)
          val err = parsed.optJSONObject("error")
          if (err != null) {
            Result.failure(IllegalStateException(err.optString("message", "MCP tool error")))
          } else {
            Result.success(parsed)
          }
        }
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun extractDuckDuckGoResults(html: String): String {
    if (html.isBlank()) return ""
    val linkRegex =
      Regex("""<a[^>]*class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    val snippetRegex =
      Regex("""<a[^>]*class="result__snippet"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)

    val links = linkRegex.findAll(html).take(5).toList()
    val snippets = snippetRegex.findAll(html).take(5).toList()
    if (links.isEmpty()) return ""

    return buildString {
      links.forEachIndexed { idx, match ->
        val url = match.groupValues[1]
        val title = cleanHtmlText(match.groupValues[2])
        val snippet = cleanHtmlText(snippets.getOrNull(idx)?.groupValues?.getOrNull(1).orEmpty())
        append("${idx + 1}. $title\n   URL: $url\n")
        if (snippet.isNotBlank()) append("   $snippet\n")
      }
    }.trim()
  }

  private fun cleanHtmlText(html: String): String {
    return html
      .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("<[^>]+>"), " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&nbsp;", " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }
}
