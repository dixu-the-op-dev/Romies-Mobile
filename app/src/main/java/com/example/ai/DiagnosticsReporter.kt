package com.example.ai

import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Native Android port of KenKaiii/Roamies `diagnostics.mjs`.
 * Builds a plain-text `.log` diagnostics report with API keys, bearer tokens, JWTs,
 * emails, and user paths scrubbed before saving or sharing.
 */
object DiagnosticsReporter {
  private val secretPatterns: List<Pair<Regex, String>> =
    listOf(
      Regex("\\b(?:sk|rk|pk)-(?:ant-|proj-|or-|svcacct-)?[A-Za-z0-9_-]{12,}") to "<key>",
      Regex("\\bgsk_[A-Za-z0-9_-]{12,}") to "<key>",
      Regex("\\bxai-[A-Za-z0-9_-]{12,}") to "<key>",
      Regex("\\bAIza[0-9A-Za-z_-]{20,}") to "<key>",
      Regex("\\bAQ\\.[0-9A-Za-z._-]{16,}") to "<key>",
      Regex("\\bgh[pousr]_[A-Za-z0-9]{16,}") to "<key>",
      Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}") to "<token>",
      Regex("\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]{12,}", RegexOption.IGNORE_CASE) to "$1 <token>",
      Regex("([?&](?:key|token|access_token|refresh_token|api_key|apikey|code|sig|signature)=)[^&\\s\"']+", RegexOption.IGNORE_CASE) to "$1<redacted>",
      Regex("(\"(?:[A-Za-z_]*(?:key|token|secret|password)[A-Za-z_]*)\"\\s*:\\s*)\"[^\"]{4,}\"", RegexOption.IGNORE_CASE) to "$1\"<redacted>\"",
      Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}") to "<email>",
    )

  fun redact(text: String, homePath: String? = null, userName: String? = null): String {
    var out = text
    if (!homePath.isNullOrBlank() && homePath.length > 3) {
      out = out.replace(homePath, "~", ignoreCase = true)
      out = out.replace(homePath.replace('\\', '/'), "~", ignoreCase = true)
    }
    for ((regex, replacement) in secretPatterns) {
      out = out.replace(regex, replacement)
    }
    if (!userName.isNullOrBlank() && userName.length > 2) {
      val userRegex = Regex("(?<![A-Za-z0-9])${Regex.escape(userName)}(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
      out = out.replace(userRegex, "<user>")
    }
    return out
  }

  fun scrubConfig(entries: Map<String, Any?>): Map<String, Any?> {
    val sensitiveKeyRegex = Regex("key|token|secret|password|auth|cookie|email", RegexOption.IGNORE_CASE)
    return entries.mapValues { (k, v) ->
      if (v is String && sensitiveKeyRegex.containsMatchIn(k)) {
        if (v.isBlank()) "" else "<redacted>"
      } else {
        v
      }
    }
  }

  fun reportFileName(nowMs: Long = System.currentTimeMillis()): String {
    val fmt =
      SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    return "roamies-diagnostics-${fmt.format(Date(nowMs))}.log"
  }

  fun buildReport(
    appVersion: String,
    sections: List<Pair<String, String>>,
    nowMs: Long = System.currentTimeMillis(),
  ): String {
    val isoFmt =
      SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    val sb = StringBuilder()
    sb.appendLine("Roamies Mobile diagnostics")
    sb.appendLine("Made ${isoFmt.format(Date(nowMs))} by Roamies Mobile $appVersion.")
    sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
    sb.appendLine("API keys, bearer tokens, JWTs, emails, and user paths have been scrubbed before writing.")
    for ((title, body) in sections) {
      val pad = (68 - title.length).coerceAtLeast(4)
      sb.appendLine()
      sb.appendLine("-------- $title ${"-".repeat(pad)}")
      sb.appendLine(body.trimEnd().ifBlank { "(none)" })
    }
    return redact(sb.toString())
  }
}
