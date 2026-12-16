package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.ReminderEntity
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {
  private val appContext = context.applicationContext
  private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  private val workManager = WorkManager.getInstance(appContext)

  fun scheduleReminder(reminder: ReminderEntity) {
    if (!reminder.isEnabled || reminder.isCompleted) {
      cancelReminder(reminder.id)
      return
    }
    val intent =
      Intent(appContext, ReminderAlarmReceiver::class.java).apply {
        putExtra(EXTRA_REMINDER_ID, reminder.id)
        putExtra(EXTRA_REMINDER_TITLE, reminder.title)
      }
    val pendingIntent =
      PendingIntent.getBroadcast(
        appContext,
        reminder.id.toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val triggerAt = maxOf(System.currentTimeMillis() + 3_000L, reminder.triggerAtMillis)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (alarmManager.canScheduleExactAlarms()) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
      }
    } else {
      alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    // Mirror with WorkManager for Doze resilience
    val delayMs = (triggerAt - System.currentTimeMillis()).coerceAtLeast(3_000L)
    val workReq =
      OneTimeWorkRequestBuilder<RoutineWorker>()
        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
        .setInputData(
          Data.Builder()
            .putLong(EXTRA_REMINDER_ID, reminder.id)
            .putString(EXTRA_REMINDER_TITLE, reminder.title)
            .build()
        )
        .build()
    workManager.enqueueUniqueWork("roamies_rem_${reminder.id}", ExistingWorkPolicy.REPLACE, workReq)
  }

  fun cancelReminder(reminderId: Long) {
    val intent = Intent(appContext, ReminderAlarmReceiver::class.java)
    val pendingIntent =
      PendingIntent.getBroadcast(
        appContext,
        reminderId.toInt(),
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
    workManager.cancelUniqueWork("roamies_rem_$reminderId")
  }

  companion object {
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
  }
}
