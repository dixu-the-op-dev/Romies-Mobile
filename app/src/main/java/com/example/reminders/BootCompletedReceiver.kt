package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.RoamiesApplication
import com.example.service.RoamiesOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
    val app = context.applicationContext as RoamiesApplication
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val active = app.repository.getActiveRemindersSnapshot()
        active.forEach { app.reminderScheduler.scheduleReminder(it) }
        val prefs = app.repository.preferencesFlow.first()
        if (prefs.startOnBoot && Settings.canDrawOverlays(context)) {
          ContextCompat.startForegroundService(
            context,
            Intent(context, RoamiesOverlayService::class.java),
          )
        }
      } finally {
        pending.finish()
      }
    }
  }
}
