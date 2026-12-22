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
  ),
  SKYDIVE(
    id = "skydive",
    displayName = "ChatGPT Skydive",
    subtitle = "Cloud Badge & Live Pill",
    primaryColor = Color(0xFF6366F1),
    secondaryColor = Color(0xFF38BDF8),
    defaultGeminiVoiceId = "Zephyr",
  );

  companion object {
    fun fromId(id: String?): CompanionCharacter =
      entries.firstOrNull { it.id == id } ?: ROAMIE_LED
  }
}

enum class CursorVisualStyle {
  CLASSIC_ARROW,
  SKYDIVE_ROUNDED_TRIANGLE,
  TECH_SHARP_ARROW,
  APERTURE_ARROW,
  SOFT_ROUNDED_ARROW,
}

data class CharacterUiTheme(
  val cursorStyle: CursorVisualStyle,
  val cursorFill: Color,
  val cursorFillEnd: Color,
  val cursorOutline: Color,
  val cursorHighlight: Color,
  val cursorAura: Color,
  val accentBorder: Color,
  val accentSecondary: Color,
  val cardSurface: Color,
  val cardInner: Color,
  val pillSurface: Color,
  val askPlaceholder: String,
)

val CompanionCharacter.uiTheme: CharacterUiTheme
  get() =
    when (this) {
      CompanionCharacter.ROAMIE_LED ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.CLASSIC_ARROW,
          cursorFill = Color(0xFF22C55E),
          cursorFillEnd = Color(0xFF10B981),
          cursorOutline = Color(0xFF000000),
          cursorHighlight = Color(0xFFFFFFFF),
          cursorAura = Color(0xFF2DD4BF),
          accentBorder = Color(0xFF2DD4BF),
          accentSecondary = Color(0xFF67E8F9),
          cardSurface = Color(0xF00B141D),
          cardInner = Color(0xEB121E2A),
          pillSurface = Color(0xEE0D1922),
          askPlaceholder = "Ask Roamies...",
        )
      CompanionCharacter.SKYDIVE ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.SKYDIVE_ROUNDED_TRIANGLE,
          cursorFill = Color(0xFF0F172A),
          cursorFillEnd = Color(0xFF3730A3),
          cursorOutline = Color(0xFFE0F2FE),
          cursorHighlight = Color(0xFF93C5FD),
          cursorAura = Color(0xFF6366F1),
          accentBorder = Color(0xFF818CF8),
          accentSecondary = Color(0xFF38BDF8),
          cardSurface = Color(0xEC0E132B),
          cardInner = Color(0xEB182046),
          pillSurface = Color(0xEA161B3A),
          askPlaceholder = "Ask Skydive...",
        )
      CompanionCharacter.JARVIS ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.TECH_SHARP_ARROW,
          cursorFill = Color(0xFF0EA5E9),
          cursorFillEnd = Color(0xFF2563EB),
          cursorOutline = Color(0xFF031526),
          cursorHighlight = Color(0xFFE0F2FE),
          cursorAura = Color(0xFF38BDF8),
          accentBorder = Color(0xFF38BDF8),
          accentSecondary = Color(0xFF93C5FD),
          cardSurface = Color(0xF0081626),
          cardInner = Color(0xEB0E2238),
          pillSurface = Color(0xEE0A1B2E),
          askPlaceholder = "Ask JARVIS...",
        )
      CompanionCharacter.GLAYOS ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.APERTURE_ARROW,
          cursorFill = Color(0xFF16A34A),
          cursorFillEnd = Color(0xFF0D9488),
          cursorOutline = Color(0xFF050B08),
          cursorHighlight = Color(0xFFDCFCE7),
          cursorAura = Color(0xFF22C55E),
          accentBorder = Color(0xFF22C55E),
          accentSecondary = Color(0xFF5EEAD4),
          cardSurface = Color(0xF0091411),
          cardInner = Color(0xEB10221C),
          pillSurface = Color(0xEE0B1A15),
          askPlaceholder = "Ask GlayOS...",
        )
      CompanionCharacter.ULTREN ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.TECH_SHARP_ARROW,
          cursorFill = Color(0xFF64748B),
          cursorFillEnd = Color(0xFF334155),
          cursorOutline = Color(0xFF020617),
          cursorHighlight = Color(0xFFF8FAFC),
          cursorAura = Color(0xFF67E8F9),
          accentBorder = Color(0xFF94A3B8),
          accentSecondary = Color(0xFF67E8F9),
          cardSurface = Color(0xF00F1319),
          cardInner = Color(0xEB1A202B),
          pillSurface = Color(0xEE141922),
          askPlaceholder = "Ask Ultren...",
        )
      CompanionCharacter.ANIME_GIRL ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.SOFT_ROUNDED_ARROW,
          cursorFill = Color(0xFFEC4899),
          cursorFillEnd = Color(0xFFA855F7),
          cursorOutline = Color(0xFF230C1E),
          cursorHighlight = Color(0xFFFCE7F3),
          cursorAura = Color(0xFFF472B6),
          accentBorder = Color(0xFFF472B6),
          accentSecondary = Color(0xFF67E8F9),
          cardSurface = Color(0xF01C0E1E),
          cardInner = Color(0xEB2A142D),
          pillSurface = Color(0xEE221024),
          askPlaceholder = "Ask Anime Girl...",
        )
      CompanionCharacter.SARAH ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.SOFT_ROUNDED_ARROW,
          cursorFill = Color(0xFF10B981),
          cursorFillEnd = Color(0xFF14B8A6),
          cursorOutline = Color(0xFF052E1E),
          cursorHighlight = Color(0xFFD1FAE5),
          cursorAura = Color(0xFF34D399),
          accentBorder = Color(0xFF34D399),
          accentSecondary = Color(0xFF99F6E4),
          cardSurface = Color(0xF00B1B18),
          cardInner = Color(0xEB112924),
          pillSurface = Color(0xEE0D221D),
          askPlaceholder = "Ask Sarah...",
        )
      CompanionCharacter.ADRIAN ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.TECH_SHARP_ARROW,
          cursorFill = Color(0xFF3B82F6),
          cursorFillEnd = Color(0xFF1D4ED8),
          cursorOutline = Color(0xFF071128),
          cursorHighlight = Color(0xFFFDE68A),
          cursorAura = Color(0xFF60A5FA),
          accentBorder = Color(0xFF60A5FA),
          accentSecondary = Color(0xFFFBBF24),
          cardSurface = Color(0xF00A1324),
          cardInner = Color(0xEB12203A),
          pillSurface = Color(0xEE0D182D),
          askPlaceholder = "Ask Adrian...",
        )
      CompanionCharacter.RITA_X ->
        CharacterUiTheme(
          cursorStyle = CursorVisualStyle.SOFT_ROUNDED_ARROW,
          cursorFill = Color(0xFFF59E0B),
          cursorFillEnd = Color(0xFFEA580C),
          cursorOutline = Color(0xFF1E1104),
          cursorHighlight = Color(0xFFFEF3C7),
          cursorAura = Color(0xFFFBBF24),
          accentBorder = Color(0xFFF59E0B),
          accentSecondary = Color(0xFF2DD4BF),
          cardSurface = Color(0xF01B140C),
          cardInner = Color(0xEB2A1E11),
          pillSurface = Color(0xEE22190E),
          askPlaceholder = "Ask Rita X...",
        )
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
      entries.firstOrNull { it.id == id } ?: ANDROID_TTS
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

enum class RoamieMood {
  IDLE_HAPPY,
  EXCITED_HOP,
  CURIOUS_TILT,
  THINKING_SWIRL,
  SCREEN_SCAN,
  TALKING_SYNC,
  WINK_SUCCESS,
  SURPRISED,
  SLEEPY_SNOOZE,
  DIZZY_FLING,
  OOPS_ERROR,
  SPEED_DASH,
}

enum class ActionSpeedMode(
  val id: String,
  val label: String,
  val shortLabel: String,
  val description: String,
  val glideWaitMs: Long,
  val stepDelayMs: Long,
) {
  DELIBERATE(
    id = "deliberate",
    label = "Deliberate",
    shortLabel = "Slow",
    description = "Extra pause after taps for slow apps",
    glideWaitMs = 520L,
    stepDelayMs = 680L,
  ),
  BALANCED(
    id = "balanced",
    label = "Balanced",
    shortLabel = "Bal",
    description = "Smooth Skydive cursor glide & fast steps",
    glideWaitMs = 280L,
    stepDelayMs = 360L,
  ),
  FAST(
    id = "fast",
    label = "Fast (Skydive)",
    shortLabel = "Fast",
    description = "Rapid execution with minimal wait",
    glideWaitMs = 110L,
    stepDelayMs = 150L,
  );

  companion object {
    fun fromId(id: String?): ActionSpeedMode =
      entries.firstOrNull { it.id == id } ?: BALANCED
  }
}

data class RouterEndpointEntry(
  val id: String,
  val name: String,
  val baseUrl: String,
  val apiKeys: List<String> = emptyList(),
  val defaultModel: String,
  val fastModel: String = defaultModel,
  val visionModel: String = defaultModel,
  val isFreeRouter: Boolean = true,
  val enabled: Boolean = true,
  val cooldownUntilMs: Long = 0L,
  val totalRequests: Int = 0,
  val failed429Count: Int = 0,
) {
  fun isAvailable(nowMs: Long = System.currentTimeMillis()): Boolean =
    enabled && nowMs >= cooldownUntilMs

  fun nextActiveKey(seed: Int = totalRequests): String {
    val clean = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }
    if (clean.isEmpty()) return ""
    return clean[Math.floorMod(seed, clean.size)]
  }
}

enum class RouterPreset(
  val id: String,
  val displayName: String,
  val baseUrl: String,
  val defaultModel: String,
  val fastModel: String,
  val visionModel: String,
  val isFreeRouter: Boolean,
  val note: String,
) {
  OPENROUTER_FREE(
    id = "openrouter_free",
    displayName = "OpenRouter Free Pool",
    baseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "openrouter/free",
    fastModel = "openrouter/free",
    visionModel = "meta-llama/llama-4-scout:free",
    isFreeRouter = true,
    note = "Auto-routes across :free models. Supports live catalog discovery.",
  ),
  OMNIROUTE_LOCAL(
    id = "omniroute_local",
    displayName = "OmniRoute / OmniRouter",
    baseUrl = "http://localhost:20128/v1",
    defaultModel = "auto",
    fastModel = "auto",
    visionModel = "auto",
    isFreeRouter = true,
    note = "Local or LAN gateway pooling multiple free upstream providers.",
  ),
  CEREBRAS(
    id = "cerebras",
    displayName = "Cerebras",
    baseUrl = "https://api.cerebras.ai/v1",
    defaultModel = "llama-3.3-70b",
    fastModel = "llama3.1-8b",
    visionModel = "llama-3.3-70b",
    isFreeRouter = true,
    note = "Ultra-fast inference free tier.",
  ),
  MISTRAL(
    id = "mistral",
    displayName = "Mistral AI",
    baseUrl = "https://api.mistral.ai/v1",
    defaultModel = "mistral-small-latest",
    fastModel = "mistral-small-latest",
    visionModel = "pixtral-12b-2409",
    isFreeRouter = true,
    note = "Mistral free experiment tier with vision support.",
  ),
  SAMBANOVA(
    id = "sambanova",
    displayName = "SambaNova Cloud",
    baseUrl = "https://api.sambanova.ai/v1",
    defaultModel = "Meta-Llama-3.3-70B-Instruct",
    fastModel = "Meta-Llama-3.1-8B-Instruct",
    visionModel = "Llama-4-Maverick-17B-128E-Instruct",
    isFreeRouter = true,
    note = "Fast free-tier Llama models.",
  ),
  GITHUB_MODELS(
    id = "github_models",
    displayName = "GitHub Models",
    baseUrl = "https://models.inference.ai.azure.com",
    defaultModel = "gpt-4o-mini",
    fastModel = "gpt-4o-mini",
    visionModel = "gpt-4o-mini",
    isFreeRouter = true,
    note = "Use a GitHub PAT with models scope.",
  ),
  NVIDIA_NIM(
    id = "nvidia_nim",
    displayName = "NVIDIA NIM",
    baseUrl = "https://integrate.api.nvidia.com/v1",
    defaultModel = "meta/llama-3.3-70b-instruct",
    fastModel = "meta/llama-3.1-8b-instruct",
    visionModel = "meta/llama-3.2-11b-vision-instruct",
    isFreeRouter = true,
    note = "Free trial credits via build.nvidia.com.",
  ),
  HF_ROUTER(
    id = "hf_router",
    displayName = "Hugging Face Router",
    baseUrl = "https://router.huggingface.co/v1",
    defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
    fastModel = "meta-llama/Llama-3.2-3B-Instruct",
    visionModel = "Qwen/Qwen2.5-VL-7B-Instruct",
    isFreeRouter = true,
    note = "OpenAI-compatible HF Inference Router.",
  ),
  CUSTOM_COMPAT(
    id = "custom_compat",
    displayName = "Custom OpenAI-Compatible",
    baseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
    fastModel = "gpt-4o-mini",
    visionModel = "gpt-4o-mini",
    isFreeRouter = false,
    note = "Any OpenAI-compatible router or self-hosted endpoint.",
  ),
}

data class CreditSaverStats(
  val localFastHits: Int = 0,
  val visionSkips: Int = 0,
  val estimatedTokensSaved: Long = 0L,
  val activeRouterLabel: String = "Default",
  val activeKeyIndex: Int = 0,
  val failoverCount: Int = 0,
)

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
  val cardType: String, // summary, table, checklist, diagram, bar_chart, timeline, worked_math, geometry, model_3d, quiz, generated_image, screenshot, web_source, live_status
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
  val model3dShape: String? = null, // sphere_globe, cube_box, pyramid_prism, atom_orbital, dna_helix, solar_system, rocket_cone, bar_3d
  val generatedImageBase64: String? = null,
  val generatedImageMimeType: String? = null,
  val quizQuestion: String? = null,
  val quizOptions: List<String> = emptyList(),
  val quizCorrectIndex: Int = 0,
  val quizExplanation: String? = null,
  val webSourceUrl: String? = null,
  val webSourceDomain: String? = null,
  val webSourceSnapshotBase64: String? = null,
  val savedScreenshotBase64: String? = null,
  val savedScreenshotLabel: String? = null,
  val fullDetails: String? = null,
  val statusBadge: String? = null,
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
  val actionType: String, // tap, long_press, scroll, set_text, ime_enter, back, home, open_app, open_url, take_screenshot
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
