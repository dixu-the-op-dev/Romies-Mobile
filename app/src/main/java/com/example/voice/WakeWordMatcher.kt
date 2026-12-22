package com.example.voice

import com.example.data.model.CompanionCharacter
import com.example.data.model.LlmProvider
import java.util.Locale

data class WakeWordMatch(
  val matchedAlias: String,
  val targetDisplayName: String,
  val characterMatch: CompanionCharacter? = null,
  val providerMatch: LlmProvider? = null,
  val trailingCommand: String = "",
)

/**
 * Matches spoken wake-up phrases for every AI companion character AND every AI model/provider
 * in Roamies Mobile (including common phonetic STT variants like "Romie/Romy", "Glay/GlayOS",
 * "Ultren/Ultron", "Jarvis", "Gemini", "Grok/Groq", "Claude", "ChatGPT", "Ollama", etc.).
 */
object WakeWordMatcher {

  private data class AliasEntry(
    val phrase: String,
    val displayName: String,
    val character: CompanionCharacter? = null,
    val provider: LlmProvider? = null,
    val allowStandalone: Boolean = true,
  )

  private val wakePrefixes =
    listOf(
      "wake up",
      "hey",
      "hay",
      "he",
      "ay",
      "a",
      "hi",
      "ok",
      "okay",
      "hello",
      "yo",
      "oye",
      "suno",
      "sun",
      "arey",
      "arre",
      "bhai",
      "excuse me",
    )

  // Ordered longest-phrase-first where overlapping so e.g. "rita x" matches before "rita"
  private val aliases: List<AliasEntry> =
    listOf(
      // Roamie LED
      AliasEntry("roamie led", "Roamie LED", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("roamie", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("romie", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("romy", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("romi", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("rami", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("rommy", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("roamy", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("roamies", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("roomie", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("roomy", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("romee", "Roamie", character = CompanionCharacter.ROAMIE_LED),
      AliasEntry("rome", "Roamie", character = CompanionCharacter.ROAMIE_LED, allowStandalone = false),
      // ChatGPT Skydive
      AliasEntry("chatgpt skydive", "ChatGPT Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("chat gpt skydive", "ChatGPT Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("sky dive", "Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("skydive", "Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("skydrive", "Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("sky drive", "Skydive", character = CompanionCharacter.SKYDIVE),
      AliasEntry("sky", "Skydive", character = CompanionCharacter.SKYDIVE, allowStandalone = false),
      // JARVIS
      AliasEntry("jarvis", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jarvish", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jarves", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jervis", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jerviz", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jarviz", "JARVIS", character = CompanionCharacter.JARVIS),
      AliasEntry("jarwis", "JARVIS", character = CompanionCharacter.JARVIS),
      // GlayOS
      AliasEntry("glay os", "GlayOS", character = CompanionCharacter.GLAYOS),
      AliasEntry("glayos", "GlayOS", character = CompanionCharacter.GLAYOS),
      AliasEntry("glados", "GlayOS", character = CompanionCharacter.GLAYOS),
      AliasEntry("glay", "GlayOS", character = CompanionCharacter.GLAYOS, allowStandalone = false),
      AliasEntry("gley", "GlayOS", character = CompanionCharacter.GLAYOS, allowStandalone = false),
      AliasEntry("clay", "GlayOS", character = CompanionCharacter.GLAYOS, allowStandalone = false),
      AliasEntry("glaze", "GlayOS", character = CompanionCharacter.GLAYOS, allowStandalone = false),
      // Ultren / Ultron
      AliasEntry("ultren", "Ultren", character = CompanionCharacter.ULTREN),
      AliasEntry("ultron", "Ultron", character = CompanionCharacter.ULTREN),
      AliasEntry("altron", "Ultron", character = CompanionCharacter.ULTREN),
      AliasEntry("ultran", "Ultren", character = CompanionCharacter.ULTREN),
      AliasEntry("altran", "Ultren", character = CompanionCharacter.ULTREN),
      AliasEntry("ultra", "Ultren", character = CompanionCharacter.ULTREN, allowStandalone = false),
      // Remaining Companion Characters
      AliasEntry("anime girl", "Anime Girl", character = CompanionCharacter.ANIME_GIRL),
      AliasEntry("anime", "Anime Girl", character = CompanionCharacter.ANIME_GIRL, allowStandalone = false),
      AliasEntry("sarah", "Sarah", character = CompanionCharacter.SARAH, allowStandalone = false),
      AliasEntry("sara", "Sarah", character = CompanionCharacter.SARAH, allowStandalone = false),
      AliasEntry("adrian", "Adrian", character = CompanionCharacter.ADRIAN, allowStandalone = false),
      AliasEntry("adrien", "Adrian", character = CompanionCharacter.ADRIAN, allowStandalone = false),
      AliasEntry("rita x", "Rita X", character = CompanionCharacter.RITA_X),
      AliasEntry("ritax", "Rita X", character = CompanionCharacter.RITA_X),
      AliasEntry("rita", "Rita X", character = CompanionCharacter.RITA_X, allowStandalone = false),
      AliasEntry("reeta", "Rita X", character = CompanionCharacter.RITA_X, allowStandalone = false),
      // AI Models & Providers in app
      AliasEntry("google gemini", "Google Gemini", provider = LlmProvider.GEMINI),
      AliasEntry("gemini", "Gemini", provider = LlmProvider.GEMINI),
      AliasEntry("jamini", "Gemini", provider = LlmProvider.GEMINI),
      AliasEntry("jemini", "Gemini", provider = LlmProvider.GEMINI),
      AliasEntry("groq", "Groq", provider = LlmProvider.GROQ),
      AliasEntry("grok", "Grok", provider = LlmProvider.GROK_XAI),
      AliasEntry("llama", "Llama", provider = LlmProvider.GROQ, allowStandalone = false),
      AliasEntry("scout", "Llama Scout", provider = LlmProvider.GROQ, allowStandalone = false),
      AliasEntry("whisper", "Whisper", provider = LlmProvider.GROQ, allowStandalone = false),
      AliasEntry("chat gpt", "ChatGPT", provider = LlmProvider.OPENAI),
      AliasEntry("chatgpt", "ChatGPT", provider = LlmProvider.OPENAI),
      AliasEntry("open ai", "OpenAI", provider = LlmProvider.OPENAI),
      AliasEntry("openai", "OpenAI", provider = LlmProvider.OPENAI),
      AliasEntry("gpt", "GPT", provider = LlmProvider.OPENAI, allowStandalone = false),
      AliasEntry("claude", "Claude", provider = LlmProvider.ANTHROPIC),
      AliasEntry("claud", "Claude", provider = LlmProvider.ANTHROPIC),
      AliasEntry("anthropic", "Anthropic", provider = LlmProvider.ANTHROPIC),
      AliasEntry("ollama", "Ollama", provider = LlmProvider.CUSTOM),
      AliasEntry("olama", "Ollama", provider = LlmProvider.CUSTOM),
      AliasEntry("qwen", "Qwen", provider = LlmProvider.CUSTOM),
      AliasEntry("gemma 4", "Gemma 4 Offline", provider = LlmProvider.GEMMA_ON_DEVICE),
      AliasEntry("gemma4", "Gemma 4 Offline", provider = LlmProvider.GEMMA_ON_DEVICE),
      AliasEntry("gemma", "Gemma 4 Offline", provider = LlmProvider.GEMMA_ON_DEVICE),
      AliasEntry("jemma", "Gemma 4 Offline", provider = LlmProvider.GEMMA_ON_DEVICE),
    )

  fun match(transcript: String): WakeWordMatch? {
    val cleaned =
      transcript
        .lowercase(Locale.US)
        .replace(Regex("[.,!?;:\"'`~()\\[\\]{}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (cleaned.isEmpty()) return null

    // 1. Check "<prefix> <alias> ..." anywhere at start (or after brief noise)
    for (prefix in wakePrefixes) {
      val prefixSpaced = "$prefix "
      val prefixIdx =
        if (cleaned.startsWith(prefixSpaced)) 0 else cleaned.indexOf(" $prefixSpaced").let { if (it >= 0) it + 1 else -1 }
      if (prefixIdx >= 0) {
        val afterPrefix = cleaned.substring(prefixIdx + prefixSpaced.length).trimStart()
        val matchedAlias = findAliasAtStart(afterPrefix, requireStandaloneAllowed = false)
        if (matchedAlias != null) {
          val trailing = extractTrailing(afterPrefix, matchedAlias.phrase)
          val rawPhrase = "$prefix ${matchedAlias.displayName}"
          return WakeWordMatch(
            matchedAlias = rawPhrase,
            targetDisplayName = matchedAlias.displayName,
            characterMatch = matchedAlias.character,
            providerMatch = matchedAlias.provider,
            trailingCommand = trailing,
          )
        }
      }
    }

    // 2. Check standalone distinctive AI/companion names (e.g. "Jarvis open YouTube", "Roamie", "Ultron")
    val standalone = findAliasAtStart(cleaned, requireStandaloneAllowed = true)
    if (standalone != null) {
      val trailing = extractTrailing(cleaned, standalone.phrase)
      return WakeWordMatch(
        matchedAlias = standalone.displayName,
        targetDisplayName = standalone.displayName,
        characterMatch = standalone.character,
        providerMatch = standalone.provider,
        trailingCommand = trailing,
      )
    }

    return null
  }

  private fun findAliasAtStart(text: String, requireStandaloneAllowed: Boolean): AliasEntry? {
    for (entry in aliases) {
      if (requireStandaloneAllowed && !entry.allowStandalone) continue
      if (text == entry.phrase || text.startsWith("${entry.phrase} ")) {
        return entry
      }
    }
    return null
  }

  private fun extractTrailing(sourceAfterPrefix: String, aliasPhrase: String): String {
    val raw = sourceAfterPrefix.removePrefix(aliasPhrase).trim()
    return raw.trimStart(',', ':', '-', ' ')
  }

  fun supportedExamples(): List<String> =
    listOf(
      "Hey Romie",
      "Hey Skydive",
      "Hey Jarvis",
      "Hey Glay",
      "Hey Ultren / Ultron",
      "Hey Sarah",
      "Hey Adrian",
      "Hey Rita X",
      "Hey Anime Girl",
      "Hey Gemini",
      "Hey Groq / Grok",
      "Hey Claude",
      "Hey ChatGPT",
      "Hey Gemma",
      "Hey Ollama",
    )
}
