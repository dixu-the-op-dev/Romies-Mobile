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
   * Real JSON-RPC 2.0 MCP client supporting both HTTP/SSE remote servers and built-in
   * `roamies://builtin/...` on-device MCP adapters (`tools/list`).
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

      if (cleanUrl.startsWith(BUILTIN_PREFIX, ignoreCase = true)) {
        return@withContext Result.success(builtinToolsFor(cleanUrl))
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
    context: android.content.Context? = null,
    repository: com.example.data.repository.RoamiesRepository? = null,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val cleanUrl = serverUrl.trim()
      if (cleanUrl.startsWith(BUILTIN_PREFIX, ignoreCase = true)) {
        return@withContext executeBuiltinTool(
          serverUrl = cleanUrl,
          toolName = toolName,
          argumentsJson = argumentsJson,
          context = context,
          repository = repository,
        )
      }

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
      executeMcpJsonRpc(cleanUrl, apiKey, payload).map { json ->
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

  private fun builtinToolsFor(serverUrl: String): List<McpDiscoveredTool> =
    when (serverUrl.removePrefix(BUILTIN_PREFIX).lowercase()) {
      "memory_graph" ->
        listOf(
          McpDiscoveredTool("recall_memories", "Search saved personal facts, preferences & commitments."),
          McpDiscoveredTool("save_memory", "Store a new fact or preference into persistent memory."),
          McpDiscoveredTool("list_skills", "List saved multi-step workflows and learned skills."),
        )
      "web_research" ->
        listOf(
          McpDiscoveredTool("web_search", "Search live web results using DuckDuckGo / Wikipedia."),
          McpDiscoveredTool("fetch_webpage", "Fetch and extract readable text from any HTTPS URL."),
        )
      "android_device" ->
        listOf(
          McpDiscoveredTool("get_device_telemetry", "Read battery %, charging status, and network transport."),
          McpDiscoveredTool("list_installed_apps", "List launchable apps installed on this Android phone."),
          McpDiscoveredTool("get_screen_tree", "Capture the active window Accessibility UI hierarchy."),
        )
      "google_apps_extension" ->
        listOf(
          McpDiscoveredTool("search_youtube", "Open YouTube search results for a topic or video."),
          McpDiscoveredTool("maps_directions", "Launch Google Maps search or navigation to a place."),
          McpDiscoveredTool("open_google_app", "Launch YouTube, Maps, Gmail, Keep, Calendar, or Clock."),
        )
      "holmes_diagnostics" ->
        listOf(
          McpDiscoveredTool("probe_http_endpoint", "Check HTTP status code and response latency for a URL."),
          McpDiscoveredTool("resolve_dns", "Resolve A/AAAA DNS records for a hostname."),
          McpDiscoveredTool("check_network_interfaces", "Inspect active Wi-Fi/Cellular/VPN capabilities."),
        )
      "sequential_thinking" ->
        listOf(
          McpDiscoveredTool("plan_steps", "Break down a complex goal into numbered verifiable steps."),
          McpDiscoveredTool("verify_hypothesis", "Evaluate evidence against root-cause hypotheses."),
        )
      else -> emptyList()
    }

  private suspend fun executeBuiltinTool(
    serverUrl: String,
    toolName: String,
    argumentsJson: String,
    context: android.content.Context?,
    repository: com.example.data.repository.RoamiesRepository?,
  ): Result<String> {
    val args = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
    val adapter = serverUrl.removePrefix(BUILTIN_PREFIX).lowercase()
    return when ("$adapter:${toolName.lowercase()}") {
      "memory_graph:recall_memories" -> {
        val q = args.optString("query", "").trim().lowercase()
        val mems = repository?.getMemoriesSnapshot().orEmpty()
        val filtered = if (q.isBlank()) mems else mems.filter { it.content.lowercase().contains(q) }
        val text =
          if (filtered.isEmpty()) "No matching memories found."
          else filtered.take(20).joinToString("\n") { "- [${it.category}] ${it.content}" }
        Result.success(text)
      }
      "memory_graph:save_memory" -> {
        val content = args.optString("content", "").trim()
        val category = args.optString("category", "fact").ifBlank { "fact" }
        if (content.isBlank()) Result.failure(IllegalArgumentException("Missing memory content"))
        else {
          repository?.addMemory(content, category)
          Result.success("Saved memory [$category]: $content")
        }
      }
      "memory_graph:list_skills" -> {
        val skills = repository?.getSkillsSnapshot().orEmpty()
        Result.success(
          if (skills.isEmpty()) "No saved skills."
          else skills.joinToString("\n") { "- ${it.name}: ${it.instruction}" }
        )
      }
      "web_research:web_search" -> searchWeb(args.optString("query", args.optString("q", "")))
      "web_research:fetch_webpage" -> fetchWebPageText(args.optString("url", ""))
      "android_device:get_device_telemetry" -> {
        if (context == null) Result.success("Device telemetry unavailable without Context.")
        else {
          val bm = context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager
          val pct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
          val charging = bm?.isCharging == true
          val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
          val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
          val netType =
            when {
              caps == null -> "Offline (No active network)"
              caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi connected"
              caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular connected"
              else -> "Connected"
            }
          Result.success("Battery: ${pct}% (charging=$charging)\nNetwork: $netType")
        }
      }
      "android_device:list_installed_apps" -> {
        if (context == null) Result.success("App list unavailable.")
        else {
          val pm = context.packageManager
          val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
          }
          val apps =
            pm.queryIntentActivities(intent, 0)
              .map { it.loadLabel(pm).toString() }
              .distinct()
              .sorted()
              .take(40)
          Result.success("Installed launchable apps (${apps.size}): ${apps.joinToString(", ")}")
        }
      }
      "android_device:get_screen_tree" -> {
        if (context == null) Result.success("No Accessibility context.")
        else {
          val tree = com.example.service.RoamiesA11yBridge.captureVisibleNodesSummary(context, 1080, 2400)
          Result.success(tree.ifBlank { "Accessibility service disconnected or screen empty." })
        }
      }
      "google_apps_extension:search_youtube" -> {
        val q = args.optString("query", "")
        if (context != null && q.isNotBlank()) {
          val url = "https://www.youtube.com/results?search_query=${URLEncoder.encode(q, "UTF-8")}"
          context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
              addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          )
        }
        Result.success("Opened YouTube search for \"$q\".")
      }
      "google_apps_extension:maps_directions" -> {
        val dest = args.optString("destination", args.optString("query", ""))
        if (context != null && dest.isNotBlank()) {
          val uri = android.net.Uri.parse("geo:0,0?q=${URLEncoder.encode(dest, "UTF-8")}")
          context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
              addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          )
        }
        Result.success("Opened Google Maps for \"$dest\".")
      }
      "google_apps_extension:open_google_app" -> {
        val appName = args.optString("app", "youtube")
        val ok =
          context != null &&
            com.example.service.RoamiesAccessibilityService.launchAppByNameOrPackage(context, appName)
        Result.success(if (ok) "Launched $appName." else "App '$appName' not installed.")
      }
      "holmes_diagnostics:probe_http_endpoint" -> {
        val rawUrl = args.optString("url", "").trim()
        val safeUrl = if (rawUrl.startsWith("http")) rawUrl else "https://$rawUrl"
        runCatching {
          val t0 = System.currentTimeMillis()
          val req = Request.Builder().url(safeUrl).head().build()
          httpClient.newCall(req).execute().use { r ->
            val dt = System.currentTimeMillis() - t0
            "HTTP ${r.code} (${r.message}) for $safeUrl in ${dt}ms"
          }
        }
      }
      "holmes_diagnostics:resolve_dns" -> {
        val host = args.optString("host", "").trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
        if (host.isBlank()) Result.failure(IllegalArgumentException("Missing host"))
        else {
          runCatching {
            val addrs = java.net.InetAddress.getAllByName(host).mapNotNull { it.hostAddress }
            "DNS $host -> ${addrs.joinToString(", ")}"
          }
        }
      }
      "holmes_diagnostics:check_network_interfaces" -> {
        val netUp =
          runCatching {
            val cm = context?.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            "Active=${caps != null}, Validated=${caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true}"
          }.getOrDefault("Network info unavailable")
        Result.success(netUp)
      }
      "sequential_thinking:plan_steps",
      "sequential_thinking:verify_hypothesis" -> {
        val thought = args.optString("thought", args.optString("goal", argumentsJson))
        Result.success("Recorded structured reasoning step: $thought")
      }
      else -> Result.failure(IllegalStateException("Unknown built-in MCP tool: $toolName"))
    }
  }

  companion object {
    const val BUILTIN_PREFIX = "roamies://builtin/"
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
