package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.RoamiesApplication
import com.example.data.local.RoamiesPreferences
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.ui.components.CompanionAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RoamiesMobileTheme
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VideoVisionActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val app = applicationContext as RoamiesApplication
    setContent {
      val prefs by app.repository.preferencesFlow.collectAsState(initial = RoamiesPreferences())
      RoamiesMobileTheme(themeMode = prefs.themeMode) {
        VideoVisionScreen(
          preferences = prefs,
          onSendCapturedBytes = { jpegBytes, prompt ->
            dispatchCapturedFrame(jpegBytes, prompt)
          },
          onClose = { finish() },
        )
      }
    }
  }

  private fun dispatchCapturedFrame(jpegBytes: ByteArray, prompt: String) {
    val file = File(cacheDir, "video_vision_frame_${System.currentTimeMillis()}.jpg")
    file.writeBytes(jpegBytes)
    val intent =
      Intent(this, RoamiesOverlayService::class.java).apply {
        action = RoamiesOverlayService.ACTION_ASK_IMAGE_FILE
        putExtra(RoamiesOverlayService.EXTRA_IMAGE_FILE_PATH, file.absolutePath)
        putExtra(
          RoamiesOverlayService.EXTRA_FOLLOWUP_PROMPT,
          prompt.trim().ifBlank {
            "Look closely at this live camera view and explain or help concisely."
          },
        )
      }
    ContextCompat.startForegroundService(this, intent)
    finish()
  }
}

@Composable
private fun VideoVisionScreen(
  preferences: RoamiesPreferences,
  onSendCapturedBytes: (ByteArray, String) -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var lensFacing by remember { mutableIntStateOf(CameraCharacteristics.LENS_FACING_BACK) }
  var promptText by remember { mutableStateOf("") }
  var cameraStatusError by remember { mutableStateOf<String?>(null) }
  var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
  var surfaceAvailable by remember { mutableStateOf(false) }
  var isBusy by remember { mutableStateOf(false) }

  val permLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      if (!granted) {
        cameraStatusError = "Camera permission denied. Allow Camera or use System Camera below."
      } else {
        cameraStatusError = null
      }
    }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val fallbackFile = remember {
    val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    File(dir, "video_fallback_capture.jpg")
  }
  val takePictureLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
      if (ok && fallbackFile.exists()) {
        scope.launch {
          isBusy = true
          val compressed =
            withContext(Dispatchers.IO) {
              runCatching {
                val raw = BitmapFactory.decodeFile(fallbackFile.absolutePath) ?: return@runCatching null
                val bytes = compressBitmapToJpeg(raw)
                raw.recycle()
                fallbackFile.delete()
                bytes
              }.getOrNull()
            }
          isBusy = false
          if (compressed != null) {
            onSendCapturedBytes(compressed, promptText)
          } else {
            cameraStatusError = "Could not process captured photo."
          }
        }
      }
    }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CompanionAvatar(
          character = preferences.character,
          size = 40.dp,
          runtimeState = OverlayRuntimeState.ACTIVE,
          mood = RoamieMood.SCREEN_SCAN,
          showDropShadow = false,
          ledGlowIntensity = preferences.ledGlowIntensity,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Video Vision",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "LIVE CAMERA AI INSPECTOR",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = {
            lensFacing =
              if (lensFacing == CameraCharacteristics.LENS_FACING_BACK)
                CameraCharacteristics.LENS_FACING_FRONT
              else CameraCharacteristics.LENS_FACING_BACK
          },
          modifier = Modifier.testTag("video_vision_flip_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = "Switch camera lens",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("video_vision_close_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Close Video Vision",
          )
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Camera live viewfinder
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0A0F14),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp)),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          if (hasCameraPermission) {
            Camera2PreviewHost(
              lensFacing = lensFacing,
              onTextureViewReady = { tv, ready ->
                textureViewRef = tv
                surfaceAvailable = ready
              },
              onCameraError = { msg -> cameraStatusError = msg },
            )
          } else {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text = "Allow Camera access to point Roamies at notes, math, gadgets, or real-world objects.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
              )
              Button(
                onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("video_vision_allow_camera"),
              ) {
                Text("Allow Camera")
              }
            }
          }

          cameraStatusError?.let { err ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xD90A0F14),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
              modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
            ) {
              Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = promptText,
        onValueChange = { promptText = it },
        label = { Text("Question for Roamies (optional)") },
        placeholder = { Text("e.g., Solve this, translate, or explain what I'm holding") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions =
          KeyboardActions(
            onSend = {
              val tv = textureViewRef
              if (tv != null && surfaceAvailable && !isBusy) {
                val bmp = tv.bitmap
                if (bmp != null) {
                  isBusy = true
                  scope.launch {
                    val bytes =
                      withContext(Dispatchers.IO) {
                        val res = compressBitmapToJpeg(bmp)
                        bmp.recycle()
                        res
                      }
                    isBusy = false
                    onSendCapturedBytes(bytes, promptText)
                  }
                }
              }
            }
          ),
        modifier = Modifier.fillMaxWidth().testTag("video_vision_prompt_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = {
            val uri =
              FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fallbackFile,
              )
            takePictureLauncher.launch(uri)
          },
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.defaultMinSize(minHeight = 50.dp).testTag("video_vision_system_camera"),
        ) {
          Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = "System Camera",
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("System")
        }

        Button(
          enabled = hasCameraPermission && surfaceAvailable && !isBusy,
          onClick = {
            val bmp = textureViewRef?.bitmap
            if (bmp == null) {
              cameraStatusError = "Waiting for camera frame..."
              return@Button
            }
            isBusy = true
            scope.launch {
              val bytes =
                withContext(Dispatchers.IO) {
                  val res = compressBitmapToJpeg(bmp)
                  bmp.recycle()
                  res
                }
              isBusy = false
              onSendCapturedBytes(bytes, promptText)
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.weight(1f).defaultMinSize(minHeight = 50.dp).testTag("video_vision_capture_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (isBusy) "Analyzing..." else "Capture & Ask AI",
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2PreviewHost(
  lensFacing: Int,
  onTextureViewReady: (TextureView, Boolean) -> Unit,
  onCameraError: (String?) -> Unit,
) {
  val context = LocalContext.current
  var textureView by remember { mutableStateOf<TextureView?>(null) }
  var surfaceReady by remember { mutableStateOf(false) }

  AndroidView(
    factory = { ctx ->
      TextureView(ctx).apply {
        surfaceTextureListener =
          object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
              surfaceReady = true
              onTextureViewReady(this@apply, true)
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
              surfaceReady = false
              onTextureViewReady(this@apply, false)
              return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
          }
        textureView = this
      }
    },
    modifier = Modifier.fillMaxSize(),
  )

  DisposableEffect(lensFacing, surfaceReady, textureView) {
    val tv = textureView
    if (tv == null || !surfaceReady) {
      onDispose {}
    } else {
      val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
      val thread = HandlerThread("RoamiesCamera2").apply { start() }
      val handler = Handler(thread.looper)
      var cameraDevice: CameraDevice? = null
      var captureSession: CameraCaptureSession? = null

      val cameraId =
        runCatching {
          val ids = manager.cameraIdList
          ids.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == lensFacing
          } ?: ids.firstOrNull()
        }.getOrNull()

      if (cameraId == null) {
        onCameraError("No physical camera found. Use System Camera button below.")
      } else {
        onCameraError(null)
        runCatching {
          manager.openCamera(
            cameraId,
            object : CameraDevice.StateCallback() {
              override fun onOpened(camera: CameraDevice) {
                cameraDevice = camera
                val st = tv.surfaceTexture ?: return
                val surface = Surface(st)
                runCatching {
                  val reqBuilder =
                    camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                      addTarget(surface)
                    }
                  @Suppress("DEPRECATION")
                  camera.createCaptureSession(
                    listOf(surface),
                    object : CameraCaptureSession.StateCallback() {
                      override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        runCatching {
                          session.setRepeatingRequest(reqBuilder.build(), null, handler)
                        }
                      }

                      override fun onConfigureFailed(session: CameraCaptureSession) {
                        onCameraError("Camera preview session failed to configure.")
                      }
                    },
                    handler,
                  )
                }.onFailure { err ->
                  onCameraError(err.message ?: "Camera preview error.")
                }
              }

              override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                cameraDevice = null
              }

              override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                cameraDevice = null
                onCameraError("Camera error ($error). Try System Camera button.")
              }
            },
            handler,
          )
        }.onFailure { err ->
          onCameraError(err.message ?: "Unable to open camera.")
        }
      }

      onDispose {
        runCatching { captureSession?.close() }
        runCatching { cameraDevice?.close() }
        runCatching { thread.quitSafely() }
      }
    }
  }
}

private fun compressBitmapToJpeg(source: Bitmap): ByteArray {
  val maxWidth = 720
  val scaled =
    if (source.width > maxWidth) {
      val ratio = maxWidth.toFloat() / source.width.coerceAtLeast(1)
      val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
      Bitmap.createScaledBitmap(source, maxWidth, targetH, true)
    } else {
      source
    }
  val out = ByteArrayOutputStream()
  scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
  if (scaled !== source) {
    scaled.recycle()
  }
  return out.toByteArray()
}
