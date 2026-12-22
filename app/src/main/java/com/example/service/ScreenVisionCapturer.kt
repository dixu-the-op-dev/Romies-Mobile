package com.example.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import com.example.data.RuntimeOverlayBus
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

data class CapturedScreenshotResult(
  val fullResPngBytes: ByteArray,
  val thumbnailJpegBase64: String,
  val savedToGallery: Boolean,
  val savedLocationLabel: String,
)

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
    maxWidthPx: Int = 720,
    jpegQuality: Int = 72,
  ): ByteArray? {
    val projection = mediaProjection ?: return null
    val scale =
      minOf(1f, maxWidthPx.toFloat() / screenWidth.coerceAtLeast(1))
    val captureW = (screenWidth * scale).toInt().coerceAtLeast(320)
    val captureH = (screenHeight * scale).toInt().coerceAtLeast(320)

    return captureProjectedBytes(
      projection = projection,
      captureW = captureW,
      captureH = captureH,
      densityDpi = densityDpi,
      format = Bitmap.CompressFormat.JPEG,
      quality = jpegQuality,
    )
  }

  suspend fun captureAndSaveScreenshot(
    screenWidth: Int,
    screenHeight: Int,
    densityDpi: Int,
  ): CapturedScreenshotResult? {
    val projection = mediaProjection ?: return null
    val fullW = screenWidth.coerceAtLeast(480)
    val fullH = screenHeight.coerceAtLeast(480)
    val fullBytes =
      captureProjectedBytes(
        projection = projection,
        captureW = fullW,
        captureH = fullH,
        densityDpi = densityDpi,
        format = Bitmap.CompressFormat.PNG,
        quality = 100,
      ) ?: return null

    var thumbB64 = ""
    var decoded: Bitmap? = null
    var thumb: Bitmap? = null
    try {
      decoded = android.graphics.BitmapFactory.decodeByteArray(fullBytes, 0, fullBytes.size)
      if (decoded != null) {
        val targetW = minOf(540, decoded.width).coerceAtLeast(160)
        val targetH = ((decoded.height.toFloat() / decoded.width.coerceAtLeast(1)) * targetW).toInt().coerceAtLeast(160)
        thumb = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        val out = ByteArrayOutputStream()
        thumb.compress(Bitmap.CompressFormat.JPEG, 74, out)
        thumbB64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
      }
    } catch (_: Exception) {
    } finally {
      if (thumb != decoded) thumb?.recycle()
      decoded?.recycle()
    }

    val (savedOk, label) = savePngToGallery(fullBytes)
    return CapturedScreenshotResult(
      fullResPngBytes = fullBytes,
      thumbnailJpegBase64 = thumbB64,
      savedToGallery = savedOk,
      savedLocationLabel = label,
    )
  }

  private fun savePngToGallery(bytes: ByteArray): Pair<Boolean, String> {
    val fileName = "Roamies_${System.currentTimeMillis()}.png"
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values =
          ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Roamies")
            put(MediaStore.Images.Media.IS_PENDING, 1)
          }
        val resolver = appContext.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false to "Gallery unavailable"
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        true to "Pictures/Roamies"
      } else {
        val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Roamies")
        dir.mkdirs()
        File(dir, fileName).writeBytes(bytes)
        true to "Pictures/Roamies"
      }
    } catch (_: Exception) {
      false to "Saved in cache"
    }
  }

  private suspend fun captureProjectedBytes(
    projection: MediaProjection,
    captureW: Int,
    captureH: Int,
    densityDpi: Int,
    format: Bitmap.CompressFormat,
    quality: Int,
  ): ByteArray? {
    val workerHandler =
      callbackHandler ?: Handler(Looper.getMainLooper())

    return withTimeoutOrNull(3_200L) {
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
                    finalBitmap.compress(format, quality, out)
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
