package com.example.ai

import com.example.data.local.ReminderEntity
import com.example.data.model.CompanionCharacter
import java.util.Calendar
import java.util.Locale

/**
 * Native Android port of KenKaiii/Roamies `brief.mjs`.
 * Day turns over at 4:00 AM local time so late-night usage still counts as the previous day.
 */
object MorningBriefingHelper {
  const val DAY_STARTS_HOUR = 4

  fun briefDay(nowMs: Long = System.currentTimeMillis()): String {
    val shifted = Calendar.getInstance().apply { timeInMillis = nowMs - DAY_STARTS_HOUR * 3_600_000L }
    val year = shifted.get(Calendar.YEAR)
    val month = shifted.get(Calendar.MONTH) + 1
    val day = shifted.get(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
  }

  fun buildBriefNote(
    enabled: Boolean,
    lastDay: String,
    byVoice: Boolean,
    reminders: List<ReminderEntity>,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<String, String>? {
    if (!enabled || !byVoice) return null
    val today = briefDay(nowMs)
    if (lastDay == today) return null
    val summary = summarizeDueReminders(reminders, nowMs)
    val note =
      "System, not the user: this is the first time the user has talked to you today ($today), so start your reply with their morning briefing in character: a greeting that fits the time of day, then what is due today or overdue ($summary). Keep the briefing to about four short spoken sentences, then answer what they just said."
    return note to today
  }

  fun buildInstantBriefingText(
    character: CompanionCharacter,
    reminders: List<ReminderEntity>,
    nowMs: Long = System.currentTimeMillis(),
  ): String {
    val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
    val greeting =
      when (hour) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
      }
    val open = reminders.filter { !it.isCompleted && it.isEnabled }.sortedBy { it.triggerAtMillis }
    val overdue = open.filter { !it.isRoutine && it.triggerAtMillis < nowMs }
    val endOfDay =
      Calendar.getInstance()
        .apply {
          timeInMillis = nowMs
          set(Calendar.HOUR_OF_DAY, 23)
          set(Calendar.MINUTE, 59)
          set(Calendar.SECOND, 59)
          set(Calendar.MILLISECOND, 999)
        }
        .timeInMillis
    val dueToday = open.filter { it.isRoutine || it.triggerAtMillis in nowMs..endOfDay }

    return buildString {
      append("$greeting! Here is your ${character.displayName} briefing. ")
      if (overdue.isEmpty() && dueToday.isEmpty()) {
        append("You have a clear slate today with no pending reminders or routines.")
      } else {
        if (overdue.isNotEmpty()) {
          val titles = overdue.take(3).joinToString(", ") { it.title }
          append("Overdue (${overdue.size}): $titles. ")
        }
        if (dueToday.isNotEmpty()) {
          val titles = dueToday.take(4).joinToString(", ") {
            if (it.isRoutine && it.routineLabel.isNotBlank()) "${it.title} (${it.routineLabel})"
            else it.title
          }
          append("On today (${dueToday.size}): $titles.")
        }
      }
    }
  }

  private fun summarizeDueReminders(reminders: List<ReminderEntity>, nowMs: Long): String {
    val open = reminders.filter { !it.isCompleted && it.isEnabled }.sortedBy { it.triggerAtMillis }
    if (open.isEmpty()) return "no open reminders or routines"
    val overdueCount = open.count { !it.isRoutine && it.triggerAtMillis < nowMs }
    val listed =
      open.take(6).joinToString("; ") { rem ->
        when {
          rem.isRoutine && rem.routineLabel.isNotBlank() -> "${rem.title} (${rem.routineLabel})"
          rem.triggerAtMillis < nowMs -> "${rem.title} (overdue)"
          else -> rem.title
        }
      }
    return if (overdueCount > 0) "$overdueCount overdue. Open items: $listed" else "Open items: $listed"
  }
}
