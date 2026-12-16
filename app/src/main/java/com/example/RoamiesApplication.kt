package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.ai.GeminiApiClient
import com.example.ai.LlmApiClient
import com.example.ai.McpAndWebEngine
import com.example.data.local.PreferencesRepository
import com.example.data.local.RoamiesDatabase
import com.example.data.local.SecureKeyStore
import com.example.data.repository.RoamiesRepository
import com.example.reminders.ReminderScheduler
import com.example.voice.SpeechVoiceController
import java.io.File

class RoamiesApplication : Application() {
  val database: RoamiesDatabase by lazy { RoamiesDatabase.getInstance(this) }
  val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
  val secureKeyStore: SecureKeyStore by lazy { SecureKeyStore(this) }
  val repository: RoamiesRepository by lazy {
    RoamiesRepository(
      dao = database.roamiesDao(),
      preferencesRepository = preferencesRepository,
      secureKeyStore = secureKeyStore,
    )
  }
  val llmApiClient: LlmApiClient by lazy { LlmApiClient() }
  val geminiApiClient: GeminiApiClient by lazy { GeminiApiClient() }
  val mcpAndWebEngine: McpAndWebEngine by lazy { McpAndWebEngine() }
  val voiceController: SpeechVoiceController by lazy {
    SpeechVoiceController(this, geminiApiClient, llmApiClient)
  }
  val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(this) }

  override fun onCreate() {
    super.onCreate()
    if (!isAccessibilityProcess()) {
      createNotificationChannels()
    }
  }

  private fun isAccessibilityProcess(): Boolean {
    val name =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        getProcessName()
      } else {
        runCatching { File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n') }.getOrNull()
      }
    return name?.endsWith(":accessibility") == true
  }

  private fun createNotificationChannels() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val overlayChannel =
      NotificationChannel(
        CHANNEL_OVERLAY,
        getString(R.string.overlay_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply { description = getString(R.string.overlay_channel_desc) }

    val reminderChannel =
      NotificationChannel(
        CHANNEL_REMINDERS,
        getString(R.string.reminder_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply { description = getString(R.string.reminder_channel_desc) }

    nm.createNotificationChannel(overlayChannel)
    nm.createNotificationChannel(reminderChannel)
  }

  companion object {
    const val CHANNEL_OVERLAY = "roamies_overlay"
    const val CHANNEL_REMINDERS = "roamies_reminders"
  }
}
