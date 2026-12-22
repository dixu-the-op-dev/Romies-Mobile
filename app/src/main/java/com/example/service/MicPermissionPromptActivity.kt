package com.example.service

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.data.RuntimeOverlayBus

class MicPermissionPromptActivity : ComponentActivity() {
  private var askScreenAfterGrant: Boolean = false

  private val micLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        val intent =
          Intent(this, RoamiesOverlayService::class.java).apply {
            action =
              if (askScreenAfterGrant) RoamiesOverlayService.ACTION_START_ASK_SCREEN_VOICE
              else RoamiesOverlayService.ACTION_START_TALK_VOICE
          }
        startService(intent)
      } else {
        RuntimeOverlayBus.reportDynamicError(
          shortTitle = "Mic Denied",
          details = "Microphone permission required for voice. Hold buddy 3s to Type instead.",
        )
      }
      finish()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    askScreenAfterGrant = intent.getBooleanExtra(EXTRA_ASK_SCREEN, false)
    if (
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    ) {
      val intent =
        Intent(this, RoamiesOverlayService::class.java).apply {
          action =
            if (askScreenAfterGrant) RoamiesOverlayService.ACTION_START_ASK_SCREEN_VOICE
            else RoamiesOverlayService.ACTION_START_TALK_VOICE
        }
      startService(intent)
      finish()
    } else {
      micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  companion object {
    const val EXTRA_ASK_SCREEN = "extra_ask_screen"
  }
}
