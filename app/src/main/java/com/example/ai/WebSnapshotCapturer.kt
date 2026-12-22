package com.example.ai

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Base64
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayOutputStream
import java.net.URI
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class WebSnapshotResult(
  val url: String,
  val domain: String,
  val jpegBase64: String,
)

object WebSnapshotCapturer {

  fun extractDomain(rawUrl: String?): String {
    val clean = rawUrl?.trim().orEmpty()
    if (clean.isBlank()) return ""
    return runCatching {
      val withScheme = if (clean.startsWith("http")) clean else "https://$clean"
      URI(withScheme).host.orEmpty().removePrefix("www.")
    }.getOrDefault("")
  }

  fun extractFirstWebUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = Regex("""https?://[^\s<>"')\]}]+""", RegexOption.IGNORE_CASE).find(text)
    return match?.value?.trimEnd('.', ',', ';')
  }

  @SuppressLint("SetJavaScriptEnabled")
  suspend fun captureSnapshot(
    context: Context,
    url: String,
    widthPx: Int = 720,
    heightPx: Int = 480,
    timeoutMs: Long = 3_500L,
  ): WebSnapshotResult? {
    val cleanUrl = url.trim().let { if (it.startsWith("http")) it else "https://$it" }
    val domain = extractDomain(cleanUrl).ifBlank { return null }

    return withContext(Dispatchers.Main) {
      var webView: WebView? = null
      var bitmap: Bitmap? = null
      try {
        webView =
          WebView(context.applicationContext).apply {
            settings.javaScriptEnabled = false
            settings.loadsImagesAutomatically = true
            settings.blockNetworkImage = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.safeBrowsingEnabled = true
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            measure(
              View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
              View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, widthPx, heightPx)
          }

        val loaded =
          withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Boolean> { cont ->
              val wv = webView ?: run {
                cont.resume(false)
                return@suspendCancellableCoroutine
              }
              wv.webViewClient =
                object : WebViewClient() {
                  override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                    if (cont.isActive) cont.resume(true)
                  }

                  override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                  ) {
                    if (request?.isForMainFrame == true && cont.isActive) {
                      cont.resume(false)
                    }
                  }
                }
              wv.loadUrl(cleanUrl)
            }
          } ?: false

        if (!loaded) return@withContext null

        val wv = webView ?: return@withContext null
        wv.measure(
          View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        wv.layout(0, 0, widthPx, heightPx)

        bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        wv.draw(canvas)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 65, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        if (b64.isBlank()) null else WebSnapshotResult(cleanUrl, domain, b64)
      } catch (_: Exception) {
        null
      } finally {
        bitmap?.recycle()
        runCatching {
          webView?.stopLoading()
          webView?.loadUrl("about:blank")
          webView?.clearHistory()
          webView?.destroy()
        }
      }
    }
  }
}
