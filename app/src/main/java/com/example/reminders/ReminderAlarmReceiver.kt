package com.example.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RoamiesApplication
import com.example.data.RuntimeOverlayBus
import com.example.service.RoamiesOverlayService
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
    val fallbackTitle = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "Roamies Nudge"

    val app = context.applicationContext as RoamiesApplication
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val reminder = if (reminderId > 0) app.repository.getReminderById(reminderId) else null
        val title = reminder?.title ?: fallbackTitle

        showNotification(context, reminderId.toInt().coerceAtLeast(1001), title)

        if (reminder != null) {
          RuntimeOverlayBus.setActiveNudge(reminder)
          if (reminder.isRoutine) {
            val nextTrigger = computeNextRoutineMillis(reminder.hourOfDay, reminder.minuteOfDay)
            val updated = reminder.copy(triggerAtMillis = nextTrigger)
            app.repository.updateReminder(updated)
            app.reminderScheduler.scheduleReminder(updated)
          } else {
            app.repository.updateReminder(reminder.copy(isCompleted = true))
          }
        }

        // Wake the floating overlay if running
        val nudgeIntent =
          Intent(context, RoamiesOverlayService::class.java).apply {
            action = RoamiesOverlayService.ACTION_TRIGGER_NUDGE
            putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
          }
        if (RuntimeOverlayBus.overlayState.value != com.example.data.model.OverlayRuntimeState.OFF) {
          context.startService(nudgeIntent)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  private fun showNotification(context: Context, notifId: Int, title: String) {
    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingOpen =
      PendingIntent.getActivity(
        context,
        notifId,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, RoamiesApplication.CHANNEL_REMINDERS)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("Roamies Nudge")
        .setContentText(title)
        .setStyle(NotificationCompat.BigTextStyle().bigText(title))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingOpen)
        .build()

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(notifId, notification)
  }

  private fun computeNextRoutineMillis(hour: Int, minute: Int): Long {
    val cal =
      Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    return cal.timeInMillis
  }
}
