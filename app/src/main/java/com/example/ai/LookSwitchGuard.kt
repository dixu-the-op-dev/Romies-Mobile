package com.example.ai

import com.example.data.model.CompanionCharacter

/**
 * Native Android port of KenKaiii/Roamies `looknote.mjs`.
 * Remembers which companions spoke in the current session so switching characters mid-conversation
 * injects a transition note preventing the model from speaking as the previous character.
 */
object LookSwitchGuard {
  private val spokenCharacters = LinkedHashSet<CompanionCharacter>()

  @Synchronized
  fun recordSpeaker(character: CompanionCharacter) {
    spokenCharacters.add(character)
  }

  @Synchronized
  fun reset() {
    spokenCharacters.clear()
  }

  @Synchronized
  fun seenSpeakers(): List<CompanionCharacter> = spokenCharacters.toList()

  @Synchronized
  fun buildTransitionLine(
    current: CompanionCharacter,
    historyOverride: List<CompanionCharacter>? = null,
  ): String {
    val source = historyOverride ?: spokenCharacters.toList()
    val others = source.filter { it != current }.distinct().map { it.displayName }
    if (others.isEmpty()) return ""
    val me = current.displayName
    val them =
      if (others.size > 1) "${others.dropLast(1).joinToString(", ")} and ${others.last()}"
      else others.first()
    val noun = if (others.size > 1) "other characters" else "another character"
    return "- You are $me. The user switched your look since earlier in this conversation: earlier replies from $them were $noun. Speak only as $me, and never call yourself $them."
  }
}
