package com.example.focus

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FocusBlock(
  val startedAtMs: Long,
  val untilMs: Long,
  val minutes: Int,
  val task: String = "",
  val streak: Int = 0,
  val drifts: Int = 0,
  val nudgedAtMs: Long = 0L,
  val currentDistraction: String? = null,
) {
  fun remainingMillis(nowMs: Long = System.currentTimeMillis()): Long =
    (untilMs - nowMs).coerceAtLeast(0L)

  fun formattedRemaining(nowMs: Long = System.currentTimeMillis()): String {
    val totalSeconds = (remainingMillis(nowMs) + 999L) / 1000L
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
  }
}

sealed interface FocusCheckResult {
  data object None : FocusCheckResult
  data object Ended : FocusCheckResult
  data class Nudge(val target: String, val task: String, val driftCount: Int) : FocusCheckResult
}

/**
 * Native Android port of KenKaiii/Roamies `focus.mjs`.
 * Runs a timed focus work block, watches foreground app packages/titles via Accessibility events,
 * and playfully nudges after [DRIFT_CHECKS] consecutive distraction hits with a [NUDGE_GAP_MS] cooldown.
 */
object FocusModeManager {
  const val CHECK_INTERVAL_MS = 20_000L
  const val DRIFT_CHECKS = 2
  const val NUDGE_GAP_MS = 3 * 60_000L
  const val MIN_MINUTES = 5
  const val MAX_MINUTES = 240

  val DEFAULT_DISTRACTIONS: List<String> =
    listOf(
      "youtube.com",
      "YouTube",
      "reddit.com",
      "Reddit",
      "x.com",
      "twitter.com",
      "tiktok.com",
      "TikTok",
      "instagram.com",
      "Instagram",
      "facebook.com",
      "Facebook",
      "netflix.com",
      "Netflix",
      "twitch.tv",
      "Twitch",
      "discord",
      "Roblox",
      "Minecraft",
      "disneyplus.com",
      "primevideo.com",
      "9gag.com",
    )

  private val packageHints: Map<String, String> =
    mapOf(
      "com.google.android.youtube" to "YouTube",
      "com.reddit.frontpage" to "Reddit",
      "com.twitter.android" to "X / Twitter",
      "com.zhiliaoapp.musically" to "TikTok",
      "com.ss.android.ugc.trill" to "TikTok",
      "com.instagram.android" to "Instagram",
      "com.facebook.katana" to "Facebook",
      "com.netflix.mediaclient" to "Netflix",
      "tv.twitch.android.app" to "Twitch",
      "com.discord" to "Discord",
      "com.roblox.client" to "Roblox",
      "com.mojang.minecraftpe" to "Minecraft",
      "com.disney.disneyplus" to "Disney+",
      "com.amazon.avod.thirdpartyclient" to "Prime Video",
    )

  private val _activeBlock = MutableStateFlow<FocusBlock?>(null)
  val activeBlock: StateFlow<FocusBlock?> = _activeBlock.asStateFlow()

  private var lastCheckAtMs: Long = 0L

  fun parseDistractions(text: String?): List<String> {
    val raw = text.orEmpty()
    val items =
      raw
        .split(Regex("[,;\\n]"))
        .map {
          it.trim()
            .replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "")
            .replace(Regex("/.*$"), "")
        }
        .filter { it.length in 2..60 }
    if (items.isEmpty()) return DEFAULT_DISTRACTIONS
    val seen = mutableSetOf<String>()
    return items.filter { seen.add(it.lowercase(Locale.US)) }.take(60)
  }

  fun matchDistraction(
    packageName: String?,
    appLabelOrTitle: String?,
    list: List<String> = DEFAULT_DISTRACTIONS,
    ownPackage: String = "com.aistudio.roamies.kxmpzq",
  ): String? {
    val pkg = packageName.orEmpty().trim().lowercase(Locale.US)
    val title = appLabelOrTitle.orEmpty().trim()
    if (pkg.isBlank() && title.isBlank()) return null
    if (pkg == ownPackage.lowercase(Locale.US) || pkg.startsWith("com.aistudio.roamies")) return null
    if (title.equals("Roamies", ignoreCase = true) || title.equals("Roamies Mobile", ignoreCase = true)) {
      return null
    }

    val friendlyFromPkg = packageHints.entries.firstOrNull { pkg.contains(it.key) }?.value
    val haystackApp = listOfNotNull(pkg, friendlyFromPkg).joinToString(" ").lowercase(Locale.US)

    for (entry in list) {
      val e = entry.trim().lowercase(Locale.US)
      if (e.length < 2) continue
      val isDomain = e.matches(Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$"))
      if (isDomain) {
        val domainStem = e.substringBefore('.')
        if (title.lowercase(Locale.US).contains(e) || (domainStem.length >= 4 && pkg.contains(domainStem))) {
          return entry
        }
      } else {
        if (haystackApp.contains(e)) return friendlyFromPkg ?: entry
        val wordBoundary = Regex("(^|[^\\p{L}\\p{N}])${Regex.escape(e)}($|[^\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
        if (wordBoundary.containsMatchIn(title)) return entry
      }
    }
    return null
  }

  fun nudgeAllowedNow(
    isBusy: Boolean,
    isVoiceActive: Boolean,
    isOnboarding: Boolean = false,
  ): Boolean = !isBusy && !isVoiceActive && !isOnboarding

  fun startBlock(
    minutes: Int,
    task: String = "",
    nowMs: Long = System.currentTimeMillis(),
  ): FocusBlock {
    val clamped = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
    val block =
      FocusBlock(
        startedAtMs = nowMs,
        untilMs = nowMs + clamped * 60_000L,
        minutes = clamped,
        task = task.trim().take(120),
      )
    lastCheckAtMs = 0L
    _activeBlock.value = block
    return block
  }

  fun stopBlock() {
    _activeBlock.value = null
    lastCheckAtMs = 0L
  }

  fun check(
    block: FocusBlock,
    packageName: String?,
    title: String?,
    list: List<String> = DEFAULT_DISTRACTIONS,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<FocusBlock?, FocusCheckResult> {
    if (nowMs >= block.untilMs) {
      return null to FocusCheckResult.Ended
    }
    val hit = matchDistraction(packageName, title, list)
    if (hit == null) {
      return block.copy(streak = 0, currentDistraction = null) to FocusCheckResult.None
    }
    val drifts = if (block.currentDistraction != hit) block.drifts + 1 else block.drifts
    val streak = block.streak + 1
    return if (streak >= DRIFT_CHECKS && nowMs - block.nudgedAtMs >= NUDGE_GAP_MS) {
      block.copy(
        streak = streak,
        drifts = drifts,
        nudgedAtMs = nowMs,
        currentDistraction = hit,
      ) to FocusCheckResult.Nudge(target = hit, task = block.task, driftCount = drifts)
    } else {
      block.copy(streak = streak, drifts = drifts, currentDistraction = hit) to FocusCheckResult.None
    }
  }

  fun onForegroundObserved(
    packageName: String?,
    title: String?,
    customDistractionsText: String?,
    canNudgeNow: Boolean,
    nowMs: Long = System.currentTimeMillis(),
  ): FocusCheckResult {
    val current = _activeBlock.value ?: return FocusCheckResult.None
    if (nowMs < current.untilMs && lastCheckAtMs > 0L && nowMs - lastCheckAtMs < CHECK_INTERVAL_MS) {
      return FocusCheckResult.None
    }
    lastCheckAtMs = nowMs
    val list = parseDistractions(customDistractionsText)
    val (updated, result) = check(current, packageName, title, list, nowMs)
    _activeBlock.value = updated
    if (result is FocusCheckResult.Nudge && !canNudgeNow) {
      // Revert nudgedAtMs so we nudge once the user finishes their active voice/chat turn
      _activeBlock.value = updated?.copy(nudgedAtMs = current.nudgedAtMs)
      return FocusCheckResult.None
    }
    return result
  }

  fun formatNudgeMessage(target: String, task: String): String =
    if (task.isNotBlank()) {
      "Focus check: looks like you drifted to $target. Want to hop back to \"$task\"?"
    } else {
      "Focus check: you've been on $target for a bit. Ready to jump back into your work block?"
    }
}
