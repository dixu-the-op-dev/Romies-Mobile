package com.example.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.RuntimeOverlayBus

class MediaProjectionPromptActivity : ComponentActivity() {
  private var pendingPromptAfterGrant: String? = null
  private var triggerVoiceAfterGrant: Boolean = false

  private val projectionLauncher =
    registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK && result.data != null) {
        val serviceIntent =
          Intent(this, RoamiesOverlayService::class.java).apply {
            action = RoamiesOverlayService.ACTION_SET_MEDIA_PROJECTION
            putExtra(RoamiesOverlayService.EXTRA_RESULT_CODE, result.resultCode)
            putExtra(RoamiesOverlayService.EXTRA_RESULT_DATA, result.data)
            putExtra(RoamiesOverlayService.EXTRA_TRIGGER_VOICE_AFTER_GRANT, triggerVoiceAfterGrant)
            pendingPromptAfterGrant?.let {
              putExtra(RoamiesOverlayService.EXTRA_FOLLOWUP_PROMPT, it)
            }
          }
        startForegroundService(serviceIntent)
      } else {
        RuntimeOverlayBus.setHasScreenVisionGrant(false)
        RuntimeOverlayBus.reportDynamicError("No Screen", "Screen Vision permission was declined.")
      }
      finish()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    pendingPromptAfterGrant = intent.getStringExtra(EXTRA_PENDING_PROMPT)
    triggerVoiceAfterGrant = intent.getBooleanExtra(EXTRA_TRIGGER_VOICE_AFTER_GRANT, false)
    val projectionManager =
      getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
  }

  companion object {
    const val EXTRA_PENDING_PROMPT = "extra_pending_prompt"
    const val EXTRA_TRIGGER_VOICE_AFTER_GRANT = "extra_trigger_voice_after_grant"
  }
}
