package com.example.data.model

data class WhatsNewItem(
  val kind: String, // new, improved, fixed
  val title: String,
  val text: String,
)

data class WhatsNewRelease(
  val version: String,
  val date: String,
  val items: List<WhatsNewItem>,
)

/**
 * In-app release notes synced with KenKaiii/Roamies v0.1.64 and mobile-native additions.
 */
object WhatsNewCatalog {
  const val CURRENT_VERSION = "v0.1.64-mobile"

  val releases: List<WhatsNewRelease> =
    listOf(
      WhatsNewRelease(
        version = "v0.1.64-mobile",
        date = "2026-12-22",
        items =
          listOf(
            WhatsNewItem(
              kind = "new",
              title = "Focus Mode",
              text = "Start a timed focus block with customizable distraction apps and playful drift nudges.",
            ),
            WhatsNewItem(
              kind = "new",
              title = "Morning Briefing",
              text = "4 AM day rollover with an in-character daily briefing of due and overdue reminders.",
            ),
            WhatsNewItem(
              kind = "new",
              title = "Safety Guardrails (HANDS_OFF)",
              text = "Blocks autonomous accessibility taps and typing on password vaults, authenticators, and payment apps.",
            ),
            WhatsNewItem(
              kind = "new",
              title = "Scrubbed Diagnostics Report",
              text = "Export a plain-text .log report with API keys, tokens, JWTs, and emails automatically redacted.",
            ),
            WhatsNewItem(
              kind = "new",
              title = "Custom Wake Name",
              text = "Pick your own single-word wake name with everyday-word collision checks.",
            ),
            WhatsNewItem(
              kind = "improved",
              title = "Look-Switch Identity Guard",
              text = "Switching companions mid-conversation keeps each buddy speaking strictly in character.",
            ),
            WhatsNewItem(
              kind = "fixed",
              title = "GitHub Actions APK CI",
              text = "Removed deprecated Android SDK 'tools' step so automated Romies.apk builds stay green.",
            ),
          ),
      ),
      WhatsNewRelease(
        version = "v0.1.63-mobile",
        date = "2026-12-13",
        items =
          listOf(
            WhatsNewItem(
              kind = "new",
              title = "iOS Liquid Glass & 105+ Animations",
              text = "Animated mesh backdrop, frosted glass cards, floating capsule tab bar, and 105 named motion presets.",
            ),
            WhatsNewItem(
              kind = "new",
              title = "ChatGPT Skydive & 4-Layer Credit Saver",
              text = "8-lobe puffy cloud badge, minimal Listening pill, Local Fast-Path Router, FrameDiff gate, and Free Router pool.",
            ),
          ),
      ),
    )
}
