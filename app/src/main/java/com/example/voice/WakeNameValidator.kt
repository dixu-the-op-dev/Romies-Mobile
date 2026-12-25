package com.example.voice

import java.util.Locale

sealed interface WakeNameResult {
  data class Valid(val normalizedName: String) : WakeNameResult
  data class Invalid(val reason: String) : WakeNameResult
}

/**
 * Native Android port of KenKaiii/Roamies `wakename.mjs`.
 * Validates a user-chosen single-word wake name (e.g. "Jarvis", "Nova") with common-word blocking.
 */
object WakeNameValidator {
  const val DEFAULT_WAKE_NAME = "Roamies"

  private val commonWords =
    setOf(
      "hello",
      "there",
      "okay",
      "yeah",
      "thanks",
      "sorry",
      "right",
      "what",
      "this",
      "that",
      "with",
      "have",
      "just",
      "like",
      "about",
      "would",
      "could",
      "really",
      "maybe",
      "guys",
      "everyone",
      "everybody",
      "buddy",
      "listen",
      "look",
      "siri",
      "alexa",
      "google",
    )

  fun cleanWakeName(raw: String?): WakeNameResult {
    val trimmed =
      raw
        .orEmpty()
        .trim()
        .replace(Regex("^(hey|hi)[\\s,]+", RegexOption.IGNORE_CASE), "")
    if (trimmed.isEmpty() || trimmed.matches(Regex("^roamies?$", RegexOption.IGNORE_CASE))) {
      return WakeNameResult.Valid("")
    }
    if (trimmed.any { it.isWhitespace() }) {
      return WakeNameResult.Invalid("Just one word, please, like Jarvis.")
    }
    val lettersOnly = trimmed.filter { it.isLetter() }
    if (lettersOnly.length != trimmed.length) {
      return WakeNameResult.Invalid("Letters only, please.")
    }
    if (lettersOnly.length < 4) {
      return WakeNameResult.Invalid("At least 4 letters, so it isn't heard by mistake.")
    }
    if (lettersOnly.length > 20) {
      return WakeNameResult.Invalid("That's a bit long. 20 letters at most.")
    }
    if (lettersOnly.lowercase(Locale.US) in commonWords) {
      return WakeNameResult.Invalid(
        "\"$lettersOnly\" comes up in everyday talk (or wakes another assistant), so pick another name."
      )
    }
    val normalized =
      lettersOnly.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
    return WakeNameResult.Valid(normalized)
  }

  fun displayWakeName(stored: String?): String =
    stored?.takeIf { it.isNotBlank() } ?: DEFAULT_WAKE_NAME
}
