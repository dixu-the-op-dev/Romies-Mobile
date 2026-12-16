package com.example.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.RoamiesApplication

class RoutineWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val reminderId = inputData.getLong(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
    val title = inputData.getString(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "Routine Nudge"
    val app = applicationContext as RoamiesApplication
    val reminder = if (reminderId > 0) app.repository.getReminderById(reminderId) else null
    if (reminder != null && (!reminder.isEnabled || reminder.isCompleted)) {
      return Result.success()
    }

    val intent =
      Intent(applicationContext, ReminderAlarmReceiver::class.java).apply {
        putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
        putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
      }
    applicationContext.sendBroadcast(intent)
    return Result.success()
  }
}
