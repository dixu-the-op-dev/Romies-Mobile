package com.example.ai

import com.example.data.model.DeviceAction
import com.example.data.model.StructuredBuddyResponse

/**
 * Layer 1 Credit Saver: zero-credit, <150ms local intent router for unambiguous
 * device/navigation commands so we never burn cloud tokens on simple actions.
 */
object LocalFastPathRouter {
  private val appAliases = mapOf(
    "youtube" to "YouTube",
    "yt" to "YouTube",
    "whatsapp" to "WhatsApp",
    "instagram" to "Instagram",
    "insta" to "Instagram",
    "chatgpt" to "ChatGPT",
    "chrome" to "Chrome",
    "browser" to "Chrome",
    "settings" to "Settings",
    "camera" to "Camera",
    "calculator" to "Calculator",
    "calc" to "Calculator",
    "clock" to "Clock",
    "alarm" to "Clock",
    "timer" to "Clock",
    "maps" to "Google Maps",
    "google maps" to "Google Maps",
    "spotify" to "Spotify",
    "gmail" to "Gmail",
    "mail" to "Gmail",
    "play store" to "Play Store",
    "telegram" to "Telegram",
    "discord" to "Discord",
    "twitter" to "X",
    "x" to "X",
    "photos" to "Photos",
    "gallery" to "Photos",
    "calendar" to "Calendar",
    "notes" to "Notes",
    "files" to "Files",
    "phone" to "Phone",
    "dialer" to "Phone",
    "messages" to "Messages",
  )

  fun match(rawPrompt: String): StructuredBuddyResponse? {
    val clean = rawPrompt
      .trim()
      .lowercase()
      .replace(Regex("^(hey|hi|ok|okay|yo|please|plz)\\s+"), "")
      .replace(Regex("^(roamie|romie|roamies|buddy|jarvis)[,\\s]+"), "")
      .replace(Regex("[.!?]+$"), "")
      .trim()

    if (clean.isBlank()) return null

    // Reject multi-step / compound instructions so the cloud planner handles them completely.
    val isCompound =
      clean.contains(" and ") ||
        clean.contains(" then ") ||
        clean.contains(" aur ") ||
        clean.contains(" phir ") ||
        clean.contains(" after that ") ||
        clean.contains(" create ") ||
        clean.contains(" generate ") ||
        clean.contains(" write ") ||
        clean.contains(" search ") ||
        clean.contains(" play ") ||
        clean.contains(" send ") ||
        clean.contains(" type ") ||
        clean.contains(" full screen") ||
        clean.contains(" fullscreen") ||
        clean.contains(" explain ") ||
        clean.contains(" what ") ||
        clean.contains(" why ") ||
        clean.contains(" how ") ||
        clean.contains(",")

    // Stop / Cancel / Clear can always run locally even in a short phrase.
    when (clean) {
      "stop", "cancel", "ruko", "ruk jao", "bas", "abort", "halt" ->
        return StructuredBuddyResponse(
          mode = "chat",
          spokenSummary = "Stopped.",
          clearScreen = false,
        )
      "clear", "clear screen", "hide cards", "close card", "dismiss", "saaf karo" ->
        return StructuredBuddyResponse(
          mode = "chat",
          spokenSummary = "Cleared.",
          clearScreen = true,
        )
      "take screenshot", "take a screenshot", "screenshot", "screenshot lo", "ss lo", "capture screen" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Taking a screenshot.",
          deviceActions = listOf(DeviceAction(actionType = "take_screenshot")),
        )
      "go back", "back", "wapas", "peeche", "navigate back" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Going back.",
          deviceActions = listOf(DeviceAction(actionType = "back")),
        )
      "go home", "home", "home screen", "ghar chalo" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Going home.",
          deviceActions = listOf(DeviceAction(actionType = "home")),
        )
      "scroll down", "swipe down", "niche scroll karo", "neeche scroll karo", "scroll" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Scrolling down.",
          deviceActions = listOf(DeviceAction(actionType = "scroll", value = "down")),
        )
      "scroll up", "swipe up", "upar scroll karo", "up" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Scrolling up.",
          deviceActions = listOf(DeviceAction(actionType = "scroll", value = "up")),
        )
      "scroll left", "swipe left" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Swiping left.",
          deviceActions = listOf(DeviceAction(actionType = "scroll", value = "left")),
        )
      "scroll right", "swipe right" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Swiping right.",
          deviceActions = listOf(DeviceAction(actionType = "scroll", value = "right")),
        )
      "volume up", "louder", "awaz badhao", "increase volume" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Turning volume up.",
          deviceActions = listOf(DeviceAction(actionType = "volume", value = "up")),
        )
      "volume down", "quieter", "awaz kam karo", "decrease volume" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Turning volume down.",
          deviceActions = listOf(DeviceAction(actionType = "volume", value = "down")),
        )
      "mute", "silent", "mute volume", "awaz band karo" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Muted.",
          deviceActions = listOf(DeviceAction(actionType = "volume", value = "mute")),
        )
      "pause", "play pause", "pause music", "pause video", "resume", "resume music" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Toggling playback.",
          deviceActions = listOf(DeviceAction(actionType = "media", value = "play_pause")),
        )
      "next track", "next song", "skip song", "next" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Skipping track.",
          deviceActions = listOf(DeviceAction(actionType = "media", value = "next")),
        )
      "previous track", "previous song", "prev song" ->
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Previous track.",
          deviceActions = listOf(DeviceAction(actionType = "media", value = "previous")),
        )
    }

    if (isCompound) return null

    // Simple "open <app>" or "<app> kholo"
    val openMatch =
      Regex("^(?:open|launch|start)\\s+([a-z0-9 ]{2,24})$").find(clean)
        ?: Regex("^([a-z0-9 ]{2,24})\\s+(?:kholo|open karo|chalu karo)$").find(clean)
    if (openMatch != null) {
      val rawApp = openMatch.groupValues[1].trim()
      val resolved = appAliases[rawApp] ?: rawApp.replaceFirstChar { it.uppercase() }
      // Avoid matching sentences like "open first video" or "open description"
      val forbidden = listOf("video", "link", "file", "chat", "menu", "tab", "profile", "first", "second", "short", "long", "comment", "description", "notification")
      if (forbidden.none { rawApp.contains(it) }) {
        return StructuredBuddyResponse(
          mode = "act",
          spokenSummary = "Opening $resolved.",
          deviceActions = listOf(DeviceAction(actionType = "open_app", value = resolved)),
        )
      }
    }

    // Simple timer: "set timer 5 minutes" / "timer 30 seconds"
    val timerMatch = Regex("^(?:set\\s+(?:a\\s+)?)?timer\\s+(?:for\\s+)?(\\d+)\\s*(sec|secs|second|seconds|min|mins|minute|minutes|hr|hour|hours)$").find(clean)
    if (timerMatch != null) {
      val amount = timerMatch.groupValues[1].toIntOrNull() ?: return null
      val unit = timerMatch.groupValues[2]
      val seconds = when {
        unit.startsWith("h") -> amount * 3600
        unit.startsWith("m") -> amount * 60
        else -> amount
      }.coerceIn(1, 86_400)
      return StructuredBuddyResponse(
        mode = "act",
        spokenSummary = "Setting a timer for $amount $unit.",
        deviceActions = listOf(DeviceAction(actionType = "set_timer", value = seconds.toString())),
      )
    }

    return null
  }

  /**
   * Returns true if the command specifically requires fresh screen vision pixels
   * (e.g., visual disambiguation like YouTube Shorts vs Long Video, or user asks what's on screen).
   */
  fun requiresVisionPixels(prompt: String): Boolean {
    val lower = prompt.lowercase()
    val cues = listOf(
      "look at",
      "see my screen",
      "what is on",
      "what's on",
      "explain this",
      "read this",
      "analyze this",
      "describe",
      "screenshot",
      "thumbnail",
      "color",
      "colour",
      "photo",
      "image",
      "picture",
      "short",
      "shorts",
      "long video",
      "full screen",
      "fullscreen",
      "chart",
      "graph",
      "diagram",
      "meme",
      "solve",
      "math",
      "question",
      "yeh kya",
      "ye kya",
      "batao",
      "dekho",
    )
    return cues.any { lower.contains(it) }
  }
}
