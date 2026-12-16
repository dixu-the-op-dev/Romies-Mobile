package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.RuntimeOverlayBus
import java.lang.ref.WeakReference

class RoamiesAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instanceRef = WeakReference(this)
    RuntimeOverlayBus.setAccessibilityConnected(true)
    notifyConnectionChanged(connected = true)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // On-demand hierarchy reading only
  }

  override fun onInterrupt() {
    RuntimeOverlayBus.setAccessibilityConnected(false)
    notifyConnectionChanged(connected = false)
  }

  override fun onUnbind(intent: Intent?): Boolean {
    if (instanceRef?.get() == this) {
      instanceRef = null
    }
    RuntimeOverlayBus.setAccessibilityConnected(false)
    notifyConnectionChanged(connected = false)
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    super.onDestroy()
    if (instanceRef?.get() == this) {
      instanceRef = null
    }
    RuntimeOverlayBus.setAccessibilityConnected(false)
    notifyConnectionChanged(connected = false)
  }

  private fun notifyConnectionChanged(connected: Boolean) {
    runCatching {
      sendBroadcast(
        Intent(ACTION_A11Y_STATE_CHANGED)
          .setPackage(packageName)
          .putExtra(EXTRA_CONNECTED, connected)
      )
    }
  }

  fun captureVisibleNodesSummary(screenWidth: Int, screenHeight: Int): String =
    runCatching {
      val root = rootInActiveWindow ?: return ""
      val lines = mutableListOf<String>()
      val activePkg = root.packageName?.toString().orEmpty()
      if (activePkg.isNotEmpty() && activePkg != packageName) {
        lines.add("Active App Package: $activePkg")
      }
      val rect = Rect()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)
      val safeW = screenWidth.coerceAtLeast(1)
      val safeH = screenHeight.coerceAtLeast(1)

      while (queue.isNotEmpty() && lines.size < 90) {
        val node = queue.removeFirst()
        if (node.packageName?.toString() == packageName) continue

        val label =
          (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
        val clickableAncestor = findClickableAncestor(node)
        val effectiveClickable = node.isClickable || clickableAncestor != null

        if (
          node.isVisibleToUser &&
            (label.isNotEmpty() || node.isClickable || node.isEditable || node.isScrollable)
        ) {
          val boundsNode =
            if (!node.isClickable && clickableAncestor != null && label.isNotEmpty()) {
              clickableAncestor
            } else {
              node
            }
          boundsNode.getBoundsInScreen(rect)
          if (rect.width() > 0 && rect.height() > 0) {
            val cx = ((rect.centerX().toFloat() / safeW) * 1000f).toInt().coerceIn(0, 1000)
            val cy = ((rect.centerY().toFloat() / safeH) * 1000f).toInt().coerceIn(0, 1000)
            val flags =
              listOfNotNull(
                  if (effectiveClickable) "clickable" else null,
                  if (node.isEditable) "editable" else null,
                  if (node.isScrollable) "scrollable" else null,
                )
                .joinToString(",")
            val displayLabel =
              label.ifEmpty { node.viewIdResourceName?.substringAfterLast('/') ?: "element" }.take(64)
            lines.add("- \"$displayLabel\" ($flags) @ [$cx, $cy]")
          }
        }
        for (i in 0 until node.childCount) {
          node.getChild(i)?.let { queue.add(it) }
        }
      }
      lines.joinToString("\n")
    }.getOrDefault("")

  private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? =
    runCatching {
      var parent = node.parent
      var hops = 0
      while (parent != null && hops < 4) {
        if (parent.isClickable && parent.isVisibleToUser) return parent
        parent = parent.parent
        hops++
      }
      null
    }.getOrNull()

  fun performSmartTap(
    normX: Int,
    normY: Int,
    targetLabel: String,
    screenWidth: Int,
    screenHeight: Int,
  ): Boolean =
    runCatching {
      val cleanLabel = targetLabel.trim()
      val root = rootInActiveWindow
      if (cleanLabel.isNotBlank() && root != null && (normX == 500 && normY == 500 || normX <= 0 || normY <= 0)) {
        val matched = findBestMatchingNode(root, cleanLabel)
        if (matched != null) {
          val clickable = if (matched.isClickable) matched else findClickableAncestor(matched) ?: matched
          val rect = Rect()
          clickable.getBoundsInScreen(rect)
          if (rect.width() > 0 && rect.height() > 0) {
            val cxNorm = ((rect.centerX().toFloat() / screenWidth.coerceAtLeast(1)) * 1000f).toInt()
            val cyNorm = ((rect.centerY().toFloat() / screenHeight.coerceAtLeast(1)) * 1000f).toInt()
            val gestureOk = performTapNormalized(cxNorm, cyNorm, screenWidth, screenHeight)
            if (gestureOk) return true
          }
          if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
      }
      val tapped = performTapNormalized(normX, normY, screenWidth, screenHeight)
      if (tapped) return true
      if (cleanLabel.isNotBlank() && root != null) {
        val matched = findBestMatchingNode(root, cleanLabel) ?: return false
        val clickable = if (matched.isClickable) matched else findClickableAncestor(matched) ?: matched
        return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
      false
    }.getOrDefault(false)

  private fun findBestMatchingNode(
    root: AccessibilityNodeInfo,
    labelQuery: String,
  ): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    val q = labelQuery.lowercase()
    var containsCandidate: AccessibilityNodeInfo? = null
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.packageName?.toString() != packageName && node.isVisibleToUser) {
        val text = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
        if (text.isNotEmpty()) {
          val lower = text.lowercase()
          if (lower == q) return node
          if (containsCandidate == null && (lower.contains(q) || q.contains(lower))) {
            containsCandidate = node
          }
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return containsCandidate
  }

  fun performTapNormalized(normX: Int, normY: Int, screenWidth: Int, screenHeight: Int): Boolean =
    runCatching {
      val safeW = screenWidth.coerceAtLeast(2)
      val safeH = screenHeight.coerceAtLeast(2)
      val xPx = ((normX.coerceIn(0, 1000) / 1000f) * safeW).coerceIn(1f, safeW - 1f)
      val yPx = ((normY.coerceIn(0, 1000) / 1000f) * safeH).coerceIn(1f, safeH - 1f)
      val path = Path().apply { moveTo(xPx, yPx) }
      val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
      dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }.getOrDefault(false)

  fun performLongPressNormalized(
    normX: Int,
    normY: Int,
    screenWidth: Int,
    screenHeight: Int,
  ): Boolean =
    runCatching {
      val safeW = screenWidth.coerceAtLeast(2)
      val safeH = screenHeight.coerceAtLeast(2)
      val xPx = ((normX.coerceIn(0, 1000) / 1000f) * safeW).coerceIn(1f, safeW - 1f)
      val yPx = ((normY.coerceIn(0, 1000) / 1000f) * safeH).coerceIn(1f, safeH - 1f)
      val path = Path().apply { moveTo(xPx, yPx) }
      val stroke = GestureDescription.StrokeDescription(path, 0L, 620L)
      dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }.getOrDefault(false)

  fun performSwipeDirection(direction: String, screenWidth: Int, screenHeight: Int): Boolean =
    runCatching {
      val safeW = screenWidth.coerceAtLeast(2)
      val safeH = screenHeight.coerceAtLeast(2)
      val cx = safeW / 2f
      val cy = safeH / 2f
      val path = Path()
      when (direction.lowercase()) {
        "up" -> {
          path.moveTo(cx, safeH * 0.28f)
          path.lineTo(cx, safeH * 0.74f)
        }
        "left" -> {
          path.moveTo(safeW * 0.80f, cy)
          path.lineTo(safeW * 0.20f, cy)
        }
        "right" -> {
          path.moveTo(safeW * 0.20f, cy)
          path.lineTo(safeW * 0.80f, cy)
        }
        else -> {
          path.moveTo(cx, safeH * 0.74f)
          path.lineTo(cx, safeH * 0.28f)
        }
      }
      val stroke = GestureDescription.StrokeDescription(path, 0L, 300L)
      dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }.getOrDefault(false)

  fun performSetText(text: String): Boolean =
    runCatching {
      val root = rootInActiveWindow ?: return false
      val focused =
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findFirstEditable(root) ?: return false
      val args =
        Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
      focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }.getOrDefault(false)

  fun performSystemBack(): Boolean = runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }.getOrDefault(false)

  fun performSystemHome(): Boolean = runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }.getOrDefault(false)

  private fun findFirstEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.isEditable && node.isVisibleToUser) return node
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return null
  }

  companion object {
    const val ACTION_A11Y_STATE_CHANGED = "com.example.action.A11Y_STATE_CHANGED"
    const val EXTRA_CONNECTED = "extra_connected"

    @Volatile private var instanceRef: WeakReference<RoamiesAccessibilityService>? = null

    fun current(): RoamiesAccessibilityService? = instanceRef?.get()

    private val COMMON_APP_PACKAGES =
      mapOf(
        "youtube" to "com.google.android.youtube",
        "yt" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "chrome" to "com.android.chrome",
        "spotify" to "com.spotify.music",
        "instagram" to "com.instagram.android",
        "insta" to "com.instagram.android",
        "gmail" to "com.google.android.gm",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "settings" to "com.android.settings",
        "play store" to "com.android.vending",
        "telegram" to "org.telegram.messenger",
      )

    fun launchAppByNameOrPackage(context: Context, query: String): Boolean {
      val clean = query.trim()
      if (clean.isEmpty()) return false
      val pm = context.packageManager

      COMMON_APP_PACKAGES[clean.lowercase()]?.let { knownPkg ->
        pm.getLaunchIntentForPackage(knownPkg)?.let { intent ->
          intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          context.startActivity(intent)
          return true
        }
      }

      pm.getLaunchIntentForPackage(clean)?.let { intent ->
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
      }

      val launcherIntent =
        Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
      val activities = pm.queryIntentActivities(launcherIntent, 0)
      val matched =
        activities.firstOrNull { info ->
          val label = info.loadLabel(pm).toString()
          label.equals(clean, ignoreCase = true) ||
            label.contains(clean, ignoreCase = true) ||
            info.activityInfo.packageName.contains(clean, ignoreCase = true)
        } ?: return false

      val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName) ?: return false
      launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(launch)
      return true
    }
  }
}
