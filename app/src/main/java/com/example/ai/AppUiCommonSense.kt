package com.example.ai

import java.util.Locale

/**
 * Common-sense UI playbooks and spatial/state-transition intelligence for popular Android
 * user apps and system default apps. Guides the autonomous Accessibility agent so it handles
 * app launches, keyboard/send-button transitions, and portrait->landscape layout shifts cleanly.
 */
object AppUiCommonSense {

  private data class AppPlaybook(
    val packageHints: List<String>,
    val keywordHints: List<String>,
    val appTitle: String,
    val guidance: String,
  )

  private val playbooks =
    listOf(
      AppPlaybook(
        packageHints = listOf("com.google.android.youtube", "youtube"),
        keywordHints = listOf("youtube", "yt", "video", "fullscreen", "full screen", "shorts", "subscribe", "playlist"),
        appTitle = "YouTube",
        guidance =
          """
          YouTube UI Rules:
          - SHORTS vs LONG VIDEO DISAMBIGUATION: Before tapping any video, inspect BOTH the screenshot AND node `bounds=[left, top, right, bottom]`!
            • Shorts cards: marked "Shorts" or appear inside a Shorts shelf with tall vertical 9:16 portrait thumbnails (`bottom - top > right - left`).
            • Regular Long-Form Videos: wide horizontal 16:9 thumbnails (`right - left > bottom - top`), full title text, channel name, views, and timestamp badge (e.g. "14:20").
            • If user wants a normal/long video ("long video chala do", "play a long video") and ONLY Shorts or headers are visible, NEVER tap Shorts or a random top item — emit ONLY `scroll("down")` with `continueObserving=true` so Roamies gets a fresh screenshot of the 16:9 feed below!
          - Half-screen Portrait Player: Video sits in the top band (y ~ 60..335). Immediately BELOW y=340 sits the Video Title & "...more" Description row!
          - ANTI-DESCRIPTION SAFEGUARD: NEVER tap y >= 335 in portrait when trying to Fullscreen — tapping slightly below the video opens the Description sheet instead! ALWAYS set targetLabel="Enter fullscreen" (exact label from the live UI tree) and target the exact [x, y] shown next to "Enter fullscreen" in the Accessibility tree (if player controls faded, smart-tap auto-wakes the HUD or you can first tap center of video [500, 210] with continueObserving=true).
          - CRITICAL ROTATION RULE: Tapping Fullscreen rotates YouTube to LANDSCAPE (horizontal). Controls move completely and auto-hide after ~2.5s! NEVER batch Fullscreen + Play in the same step. First emit ONLY tap(targetLabel="Enter fullscreen") with continueObserving=true.
          - Landscape Fullscreen Player: When orientation is LANDSCAPE, look at the fresh UI tree for "Play video" / "Play" or "Pause video". If player HUD controls are hidden (not visible in the tree), tap center of video (x=500, y=500, targetLabel="Video player") with continueObserving=true to wake the HUD, then tap "Play video" at its new live [x, y] on the next step!
          - Search & Play Video: Tap "Search" (top-right ~x:840, y:75) with continueObserving=true -> set_text query + ime_enter -> inspect results for wide 16:9 video thumbnail/title card (skip Shorts shelf & Ad badges unless user asked for Shorts).
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.openai.chatgpt", "com.google.android.bard", "com.anthropic.claude", "ai.x.grok", "ai.perplexity.app.android"),
        keywordHints = listOf("chatgpt", "chat gpt", "openai", "gemini", "claude", "grok", "perplexity", "prompt", "new chat"),
        appTitle = "AI Chat Apps (ChatGPT / Gemini / Claude / Grok / Perplexity)",
        guidance =
          """
          AI Chat App UI Rules (ChatGPT, Gemini, Claude, Grok, Perplexity):
          - Step 1: If the target AI app is NOT currently the Active App Package, emit ONLY open_app with continueObserving=true.
          - Step 2: Once open, inspect the UI tree for an editable prompt bar ("Message", "Message ChatGPT", "Ask anything", "Ask Gemini", "Reply to Claude", or any editable node). Dismiss/skip popups if blocking, or start "New chat" if needed.
          - Step 3: Tap the prompt bar (if not focused) AND use set_text with the user's exact prompt, and set continueObserving=true! Why? On ChatGPT/Gemini/Claude the Send/Submit arrow button replaces the Voice/Mic icon ONLY AFTER text is entered.
          - Step 4: On the next screen observation, tap the newly visible "Send" / "Send message" / "Submit" button (bottom-right next to prompt box) or ime_enter, then set continueObserving=false.
          - IMPORTANT: When the user says "open ChatGPT and ask him to create/write/generate ...", perform those actions INSIDE ChatGPT via deviceActions — do NOT set Roamies' own imagePrompt field unless the user asked Roamies directly.
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.whatsapp", "org.telegram.messenger", "com.google.android.apps.messaging", "com.discord"),
        keywordHints = listOf("whatsapp", "telegram", "messages", "sms", "text message", "discord", "dm", "chat with", "reply to"),
        appTitle = "Messaging (WhatsApp / Telegram / Messages / Discord)",
        guidance =
          """
          Messaging App UI Rules:
          - Chat list screen: Use "Search" icon/bar to find the contact/group, tap the chat row, and set continueObserving=true.
          - Inside a chat: Look for the bottom editable input ("Message", "Type a message", "Text message"). Use set_text with continueObserving=true because the "Send" paper-plane button only appears after typing text (replacing the Voice Note mic button).
          - Final step: Tap "Send" button (bottom-right) and finish.
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser", "com.brave.browser", "com.google.android.googlequicksearchbox"),
        keywordHints = listOf("chrome", "browser", "google", "website", "url", "search web", "incognito", "tab"),
        appTitle = "Chrome / Browser / Google Search",
        guidance =
          """
          Browser UI Rules:
          - Tap the top Omnibox / URL bar ("Search or type web address" / "Search or type URL") -> set_text with URL or search query -> use ime_enter (or tap suggestion) with continueObserving=true.
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.twitter.android"),
        keywordHints = listOf("instagram", "insta", "reels", "tiktok", "twitter", "x app", "post", "story"),
        appTitle = "Social Apps (Instagram / Reels / X)",
        guidance =
          """
          Social App UI Rules:
          - Bottom navigation bar holds Home, Search/Explore, Create (+), Reels, Profile (y ~ 940).
          - Tap Search tab -> tap search input -> set_text + ime_enter -> select target account/post.
          - On Reels/Shorts vertical feed, use scroll("down") for next video or scroll("up") for previous video.
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.spotify.music", "com.google.android.apps.youtube.music"),
        keywordHints = listOf("spotify", "music", "song", "album", "podcast", "yt music", "youtube music"),
        appTitle = "Music (Spotify / YouTube Music)",
        guidance =
          """
          Music App UI Rules:
          - Tap Search tab/icon -> tap "What do you want to listen to?" / search input -> set_text song/artist + ime_enter -> tap the top result or "Play" button.
          """.trimIndent(),
      ),
      AppPlaybook(
        packageHints = listOf("com.google.android.gm", "com.google.android.apps.maps", "com.android.settings", "com.google.android.deskclock", "com.android.deskclock", "com.google.android.calculator", "com.android.calculator2", "com.android.camera", "com.google.android.GoogleCamera", "com.android.vending"),
        keywordHints = listOf("gmail", "email", "mail", "maps", "directions", "navigate", "settings", "wifi", "bluetooth", "alarm", "timer", "clock", "calculator", "camera", "photo", "play store"),
        appTitle = "Android Default Apps (Settings / Gmail / Maps / Clock / Camera / Play Store)",
        guidance =
          """
          Android Default Apps UI Rules:
          - Settings: Use "Search settings" at top to jump directly to Wi-Fi, Bluetooth, Display, Battery, Accessibility, etc.
          - Gmail: Tap "Compose" FAB (bottom-right) -> fill "To", "Subject", "Compose email" -> tap "Send" (top-right).
          - Google Maps: Tap "Search here" -> set_text destination + ime_enter -> tap "Directions" -> tap "Start".
          - Clock/Timer/Alarm: Switch bottom tabs ("Alarm", "Clock", "Timer", "Stopwatch") -> tap "+" FAB or numeric keypad.
          - Play Store: Tap "Search" tab/bar -> set_text app name + ime_enter -> tap "Install" / "Open".
          """.trimIndent(),
      ),
    )

  fun extractActivePackage(accessibilitySummary: String?): String {
    if (accessibilitySummary.isNullOrBlank()) return ""
    val line =
      accessibilitySummary.lineSequence().firstOrNull {
        it.startsWith("Active App Package:", ignoreCase = true)
      } ?: return ""
    return line.substringAfter(":").trim()
  }

  fun buildCommonSenseContext(
    accessibilitySummary: String?,
    userGoal: String,
    screenWidth: Int,
    screenHeight: Int,
  ): String {
    val activePkg = extractActivePackage(accessibilitySummary).lowercase(Locale.US)
    val goalLower = userGoal.lowercase(Locale.US)
    val orientation =
      if (screenWidth > screenHeight) {
        "LANDSCAPE / HORIZONTAL (${screenWidth}x${screenHeight}) — coordinates use horizontal grid (width > height)"
      } else {
        "PORTRAIT / VERTICAL (${screenWidth}x${screenHeight})"
      }

    val matchedPlaybooks =
      playbooks.filter { pb ->
        (activePkg.isNotEmpty() && pb.packageHints.any { activePkg.contains(it) }) ||
          pb.keywordHints.any { goalLower.contains(it) }
      }

    val sb = StringBuilder()
    sb.appendLine("Common-Sense Agent State & Device Context:")
    sb.appendLine("- Current Screen Orientation: $orientation")
    if (activePkg.isNotEmpty()) {
      sb.appendLine("- Current Foreground App Package: $activePkg")
    }
    sb.appendLine(
      """
      Universal Common-Sense Rules:
      1. NEVER guess UI coordinates across an app launch, screen rotation, modal popup, or keyboard/composer transition. Stop the batch at the transition action and set "continueObserving": true so you receive the fresh UI tree and updated orientation!
      2. Typing Flow: When entering text into ANY app (ChatGPT, YouTube Search, WhatsApp, Chrome), tap/focus the editable field if needed, execute set_text, and set "continueObserving": true when a Submit/Send button needs to appear before tapping Send (or pair set_text with ime_enter for search bars).
      3. Multi-Step Persistence: Do NOT stop and reply "Opened ChatGPT" or "Went fullscreen" when the user's goal has more steps (like typing a prompt, hitting send, or playing the video). Keep "continueObserving": true until every part of the user's request is actually complete!
      4. Always prefer exact clickable/editable labels and live [x, y] coordinates from the latest Active Screen Accessibility UI Tree over memorized guesses.
      """.trimIndent()
    )

    if (matchedPlaybooks.isNotEmpty()) {
      sb.appendLine("\nApp-Specific UI Knowledge:")
      matchedPlaybooks.take(3).forEach { pb ->
        sb.appendLine(pb.guidance)
      }
    }
    return sb.toString().trim()
  }
}
