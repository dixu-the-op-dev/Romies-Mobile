package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import com.example.data.RuntimeOverlayBus
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class ScreenVisionCapturer(context: Context) {
  private val appContext = context.applicationContext
  private val projectionManager =
    appContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

  private var mediaProjection: MediaProjection? = null
  private var callbackThread: HandlerThread? = null
  private var callbackHandler: Handler? = null

  private val projectionCallback =
    object : MediaProjection.Callback() {
      override fun onStop() {
        mediaProjection = null
        RuntimeOverlayBus.setHasScreenVisionGrant(false)
      }
    }

  val hasActiveProjection: Boolean
    get() = mediaProjection != null

  fun setProjectionResult(resultCode: Int, data: Intent) {
    releaseProjection()
    val thread = HandlerThread("RoamiesVisionThread").apply { start() }
    val handler = Handler(thread.looper)
    callbackThread = thread
    callbackHandler = handler

    val projection = projectionManager.getMediaProjection(resultCode, data)
    projection?.registerCallback(projectionCallback, handler)
    mediaProjection = projection
    RuntimeOverlayBus.setHasScreenVisionGrant(projection != null)
  }

  suspend fun captureSingleFrameJpeg(
    screenWidth: Int,
    screenHeight: Int,
    densityDpi: Int,
  ): ByteArray? {
    val projection = mediaProjection ?: return null
    val scale =
      minOf(1f, 1080f / maxOf(screenWidth, screenHeight).coerceAtLeast(1))
    val captureW = (screenWidth * scale).toInt().coerceAtLeast(320)
    val captureH = (screenHeight * scale).toInt().coerceAtLeast(320)

    val workerHandler =
      callbackHandler ?: Handler(Looper.getMainLooper())

    return withTimeoutOrNull(3_000L) {
      suspendCancellableCoroutine { cont ->
        var reader: ImageReader? = null
        var virtualDisplay: VirtualDisplay? = null
        var completed = false

        fun cleanup() {
          try {
            virtualDisplay?.release()
          } catch (_: Exception) {}
          try {
            reader?.setOnImageAvailableListener(null, null)
            reader?.close()
          } catch (_: Exception) {}
        }

        cont.invokeOnCancellation { cleanup() }

        try {
          reader =
            ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 2).apply {
              setOnImageAvailableListener(
                { r ->
                  if (completed) return@setOnImageAvailableListener
                  val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                  completed = true
                  var rawBitmap: Bitmap? = null
                  var croppedBitmap: Bitmap? = null
                  try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * captureW

                    rawBitmap =
                      Bitmap.createBitmap(
                        captureW + rowPadding / pixelStride,
                        captureH,
                        Bitmap.Config.ARGB_8888,
                      )
                    rawBitmap.copyPixelsFromBuffer(buffer)

                    val finalBitmap =
                      if (rowPadding == 0) rawBitmap
                      else {
                        croppedBitmap = Bitmap.createBitmap(rawBitmap, 0, 0, captureW, captureH)
                        croppedBitmap
                      }

                    val out = ByteArrayOutputStream()
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                    val bytes = out.toByteArray()
                    cont.resume(bytes)
                  } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                  } finally {
                    image.close()
                    croppedBitmap?.recycle()
                    rawBitmap?.recycle()
                    cleanup()
                  }
                },
                workerHandler,
              )
            }

          virtualDisplay =
            projection.createVirtualDisplay(
              "RoamiesScreenShot",
              captureW,
              captureH,
              densityDpi.coerceAtLeast(160),
              DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
              reader.surface,
              null,
              workerHandler,
            )
        } catch (_: Exception) {
          cleanup()
          if (cont.isActive) cont.resume(null)
        }
      }
    }
  }

  fun releaseProjection() {
    try {
      mediaProjection?.unregisterCallback(projectionCallback)
      mediaProjection?.stop()
    } catch (_: Exception) {}
    mediaProjection = null
    RuntimeOverlayBus.setHasScreenVisionGrant(false)
    callbackThread?.quitSafely()
    callbackThread = null
    callbackHandler = null
  }
}
