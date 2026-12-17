package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class CompanionCharacter(
  val id: String,
  val displayName: String,
  val subtitle: String,
  val primaryColor: Color,
  val secondaryColor: Color,
  val defaultGeminiVoiceId: String,
) {
  ROAMIE_LED(
    id = "roamie_led",
    displayName = "Roamie LED",
    subtitle = "18x18 Mint-Teal Matrix",
    primaryColor = Color(0xFF2DD4BF),
    secondaryColor = Color(0xFF67E8F9),
    defaultGeminiVoiceId = "Puck",
  ),
  JARVIS(
    id = "jarvis",
    displayName = "JARVIS",
    subtitle = "Cyan LED Sphere",
    primaryColor = Color(0xFF38BDF8),
    secondaryColor = Color(0xFF60A5FA),
    defaultGeminiVoiceId = "Charon",
  ),
  GLAYOS(
    id = "glayos",
    displayName = "GlayOS",
    subtitle = "One-Eyed Pixel Bot",
    primaryColor = Color(0xFF22C55E),
    secondaryColor = Color(0xFF2DD4BF),
    defaultGeminiVoiceId = "Fenrir",
  ),
  ULTREN(
    id = "ultren",
    displayName = "Ultren",
    subtitle = "Chrome Pixel Bot",
    primaryColor = Color(0xFF94A3B8),
    secondaryColor = Color(0xFF67E8F9),
    defaultGeminiVoiceId = "Charon",
  ),
  ANIME_GIRL(
    id = "anime_girl",
    displayName = "Anime Girl",
    subtitle = "Pixel Companion",
    primaryColor = Color(0xFFF472B6),
    secondaryColor = Color(0xFF67E8F9),
    defaultGeminiVoiceId = "Aoede",
  ),
  SARAH(
    id = "sarah",
    displayName = "Sarah",
    subtitle = "Friendly Pixel Pal",
    primaryColor = Color(0xFF34D399),
    secondaryColor = Color(0xFF2DD4BF),
    defaultGeminiVoiceId = "Zephyr",
  ),
  ADRIAN(
    id = "adrian",
    displayName = "Adrian",
    subtitle = "Tech Pixel Buddy",
    primaryColor = Color(0xFF60A5FA),
    secondaryColor = Color(0xFFF59E0B),
    defaultGeminiVoiceId = "Orus",
  ),
  RITA_X(
    id = "rita_x",
    displayName = "Rita X",
    subtitle = "Cat-Eye Secretary",
    primaryColor = Color(0xFFF59E0B),
    secondaryColor = Color(0xFF2DD4BF),
    defaultGeminiVoiceId = "Kore",
  );

  companion object {
    fun fromId(id: String?): CompanionCharacter =
      entries.firstOrNull { it.id == id } ?: ROAMIE_LED
  }
}

enum class BuddySize(val id: String, val label: String, val dpValue: Int) {
  SMALL("small", "Small (48dp)", 48),
  DEFAULT("default", "Default (68dp)", 68),
  LARGE("large", "Large (84dp)", 84);

  companion object {
    fun fromId(id: String?): BuddySize = entries.firstOrNull { it.id == id } ?: DEFAULT
  }
}

enum class ThemeMode(val id: String, val label: String) {
  DARK("dark", "Dark"),
  LIGHT("light", "Light"),
  SYSTEM("system", "System");

  companion object {
    fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: DARK
  }
}

enum class VoiceOutputMode(
  val id: String,
  val label: String,
  val description: String,
  val costLabel: String,
) {
  GEMINI_VOICE(
    id = "gemini_voice",
    label = "Gemini Voice",
    description = "Gemini neural TTS (Charon / Sharon for JARVIS, Puck for Roamie)",
    costLabel = "Free tier / ~$0.015 per 1k chars",
  ),
  FISH_AUDIO(
    id = "fish_audio",
    label = "Fish Audio",
    description = "Fish Audio neural voice clone / TTS",
    costLabel = "~$0.015 per 1k chars",
  ),
  ANDROID_TTS(
    id = "android_tts",
    label = "Android TTS",
    description = "Built-in offline system voice",
    costLabel = "Free • Offline",
  ),
  OFF(
    id = "off",
    label = "Off",
    description = "Visual drawings & glowing ink cards only",
    costLabel = "Free",
  );

  companion object {
    fun fromId(id: String?): VoiceOutputMode =
      entries.firstOrNull { it.id == id } ?: GEMINI_VOICE
  }
}

enum class SpeechInputMode(
  val id: String,
  val label: String,
  val description: String,
) {
  ANDROID_FLOW(
    id = "android_flow",
    label = "Whisper Flow (Android Live STT)",
    description = "Claude/Wispr-style live streaming transcript with partial-word recovery & Groq Whisper fallback",
  ),
  GROQ_WHISPER(
    id = "groq_whisper",
    label = "Groq Whisper HD",
    description = "Records speech directly and transcribes via Groq whisper-large-v3-turbo (great for Hinglish & noisy rooms)",
  );

  companion object {
    fun fromId(id: String?): SpeechInputMode =
      entries.firstOrNull { it.id == id } ?: ANDROID_FLOW
  }
}

enum class GeminiTtsVoice(val voiceName: String, val displayLabel: String) {
  CHARON("Charon", "Charon (Sharon) • Jarvis Default"),
  PUCK("Puck", "Puck • Roamie Upbeat"),
  ZEPHYR("Zephyr", "Zephyr • Bright"),
  KORE("Kore", "Kore • Crisp"),
  FENRIR("Fenrir", "Fenrir • Bold"),
  ORUS("Orus", "Orus • Steady"),
  AOEDE("Aoede", "Aoede • Warm");

  companion object {
    fun fromName(name: String?): GeminiTtsVoice =
      entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: CHARON
  }
}

enum class LlmProvider(
  val id: String,
  val displayName: String,
  val defaultModel: String,
  val suggestedModels: List<String>,
  val defaultBaseUrl: String,
) {
  GROQ(
    id = "groq",
    displayName = "Groq",
    defaultModel = "meta-llama/llama-4-scout-17b-16e-instruct",
    suggestedModels =
      listOf(
        "meta-llama/llama-4-scout-17b-16e-instruct",
        "qwen/qwen3.8-27b",
        "openai/gpt-oss-120b",
        "llama-3.1-8b-instant",
      ),
    defaultBaseUrl = "https://api.groq.com/openai/v1",
  ),
  GEMINI(
    id = "gemini",
    displayName = "Google Gemini",
    defaultModel = "gemini-2.5-flash",
    suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"),
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
  ),
  OPENAI(
    id = "openai",
    displayName = "OpenAI",
    defaultModel = "gpt-4o-mini",
    suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"),
    defaultBaseUrl = "https://api.openai.com/v1",
  ),
  ANTHROPIC(
    id = "anthropic",
    displayName = "Anthropic Claude",
    defaultModel = "claude-sonnet-4-20250514",
    suggestedModels = listOf("claude-sonnet-4-20250514", "claude-3-5-haiku-latest"),
    defaultBaseUrl = "https://api.anthropic.com/v1",
  ),
  GROK_XAI(
    id = "grok_xai",
    displayName = "xAI Grok",
    defaultModel = "grok-2-vision-1212",
    suggestedModels = listOf("grok-2-vision-1212", "grok-3-mini"),
    defaultBaseUrl = "https://api.x.ai/v1",
  ),
  CUSTOM(
    id = "custom",
    displayName = "Ollama / Custom",
    defaultModel = "qwen3-vl:8b",
    suggestedModels = listOf("qwen3-vl:8b", "qwen3.5:9b", "llama3.2-vision", "qwen2.5-vl"),
    defaultBaseUrl = "http://127.0.0.1:11434/v1",
  ),
  GEMMA_ON_DEVICE(
    id = "gemma_on_device",
    displayName = "Gemma 4 Offline",
    defaultModel = "gemma-4-E2B-it",
    suggestedModels = listOf("gemma-4-E2B-it", "gemma-4-E4B-it", "Qwen3-0.6B"),
    defaultBaseUrl = "offline://litert-lm",
  );

  companion object {
    fun fromId(id: String?): LlmProvider = entries.firstOrNull { it.id == id } ?: GROQ
  }
}

enum class OverlayRuntimeState(val label: String) {
  OFF("Inactive"),
  ACTIVE("Overlay Active"),
  SNOOZED("Snoozed (5m)"),
  LISTENING("Listening"),
  THINKING("Thinking"),
  ACTING("Acting"),
  GUIDING("Guiding"),
}

enum class ToolUseAnimation {
  NONE,
  SCREEN_VISION,
  WEB_MCP,
  HANDS_CONTROL,
}

enum class CursorMode {
  POINTER,
  SCROLL_DRAG,
  TYPE_TEXT,
  THINKING_SCAN,
  HIGHLIGHT_RING,
}

enum class GyroscopicMode(
  val id: String,
  val label: String,
  val subtitle: String,
  val gyroThresholdRadS: Float,
  val singleFlickRadS: Float,
  val accelThresholdMps2: Float,
) {
  GENTLE(
    id = "gentle",
    label = "Gentle",
    subtitle = "Light wrist twist or soft shake wakes immediately",
    gyroThresholdRadS = 2.1f,
    singleFlickRadS = 4.4f,
    accelThresholdMps2 = 4.8f,
  ),
  BALANCED(
    id = "balanced",
    label = "Balanced",
    subtitle = "Gyroscope + accelerometer fusion (Recommended)",
    gyroThresholdRadS = 3.1f,
    singleFlickRadS = 6.2f,
    accelThresholdMps2 = 6.5f,
  ),
  TURBO(
    id = "turbo",
    label = "Firm",
    subtitle = "Requires deliberate firm shake (prevents pocket wakes)",
    gyroThresholdRadS = 4.5f,
    singleFlickRadS = 8.4f,
    accelThresholdMps2 = 9.0f,
  ),
  OFF(
    id = "off",
    label = "Classic",
    subtitle = "Accelerometer shake only (gyroscope tilt off)",
    gyroThresholdRadS = Float.MAX_VALUE,
    singleFlickRadS = Float.MAX_VALUE,
    accelThresholdMps2 = 7.4f,
  );

  companion object {
    fun fromId(id: String?): GyroscopicMode =
      entries.firstOrNull { it.id == id } ?: BALANCED
  }
}

data class WalkthroughStep(
  val stepNumber: Int,
  val title: String,
  val instruction: String,
  val x: Int,
  val y: Int,
)

data class DiagramNode(
  val id: String,
  val label: String,
  val nextIds: List<String> = emptyList(),
)

data class ChartBar(
  val label: String,
  val value: Float,
)

data class TimelineEntry(
  val timeLabel: String,
  val eventLabel: String,
)

data class GeometryFigure(
  val shape: String, // triangle, circle, vector_grid
  val caption: String,
  val labels: List<String> = emptyList(),
)

data class ExplainCardContent(
  val cardType: String, // summary, table, checklist, diagram, bar_chart, timeline, worked_math, geometry, model_3d, quiz, generated_image
  val title: String,
  val summary: String,
  val bullets: List<String> = emptyList(),
  val tableHeaders: List<String> = emptyList(),
  val tableRows: List<List<String>> = emptyList(),
  val checklistItems: List<String> = emptyList(),
  val diagramNodes: List<DiagramNode> = emptyList(),
  val chartBars: List<ChartBar> = emptyList(),
  val timelineItems: List<TimelineEntry> = emptyList(),
  val mathSteps: List<String> = emptyList(),
  val geometry: GeometryFigure? = null,
  val model3dShape: String? = null, // cube, pyramid, sphere
  val generatedImageBase64: String? = null,
  val generatedImageMimeType: String? = null,
  val quizQuestion: String? = null,
  val quizOptions: List<String> = emptyList(),
  val quizCorrectIndex: Int = 0,
  val quizExplanation: String? = null,
)

data class MemoryFactProposal(
  val content: String,
  val category: String = "fact",
)

data class ReminderProposal(
  val title: String,
  val delayMinutes: Int = 20,
  val isRoutine: Boolean = false,
  val routineLabel: String = "",
)

data class SkillProposal(
  val name: String,
  val instruction: String,
)

data class McpToolCallProposal(
  val serverName: String,
  val toolName: String,
  val argumentsJson: String = "{}",
)

data class DeviceAction(
  val actionType: String, // tap, long_press, scroll, set_text, back, home, open_app, open_url
  val targetLabel: String = "",
  val value: String = "",
  val x: Int = 500,
  val y: Int = 500,
)

data class StructuredBuddyResponse(
  val mode: String, // walkthrough, explain, act, chat
  val spokenSummary: String,
  val clearScreen: Boolean = false,
  val walkthroughSteps: List<WalkthroughStep> = emptyList(),
  val explainCard: ExplainCardContent? = null,
  val memoryToSave: MemoryFactProposal? = null,
  val reminderToSchedule: ReminderProposal? = null,
  val skillToSave: SkillProposal? = null,
  val webSearchQuery: String? = null,
  val fetchPageUrl: String? = null,
  val imagePrompt: String? = null,
  val mcpToolCall: McpToolCallProposal? = null,
  val deviceActions: List<DeviceAction> = emptyList(),
  val continueObserving: Boolean = false,
)
