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
      val safeW = screenWidth.coerceAtLeast(1)
      val safeH = screenHeight.coerceAtLeast(1)
      val orientation = if (safeW > safeH) "LANDSCAPE" else "PORTRAIT"
      lines.add("Screen Orientation: $orientation (${safeW}x${safeH})")
      val activePkg = root.packageName?.toString().orEmpty()
      if (activePkg.isNotEmpty() && activePkg != packageName) {
        lines.add("Active App Package: $activePkg")
      }
      val rect = Rect()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)

      while (queue.isNotEmpty() && lines.size < 120) {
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
                  if (node.isFocused) "focused" else null,
                  if (node.isScrollable) "scrollable" else null,
                )
                .joinToString(",")
            val viewIdHint = node.viewIdResourceName?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            val displayLabel =
              when {
                label.isNotEmpty() -> label
                viewIdHint != null -> viewIdHint
                else -> "element"
              }.take(64)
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
      val safeW = screenWidth.coerceAtLeast(1)
      val safeH = screenHeight.coerceAtLeast(1)

      if (cleanLabel.isNotBlank() && root != null) {
        val (matched, isExact) = findBestMatchingNodeWithExactness(root, cleanLabel)
        if (matched != null) {
          val clickable =
            if (matched.isClickable) matched else findClickableAncestor(matched) ?: matched
          val rect = Rect()
          clickable.getBoundsInScreen(rect)
          if (rect.width() > 0 && rect.height() > 0) {
            val cxNorm = ((rect.centerX().toFloat() / safeW) * 1000f).toInt().coerceIn(0, 1000)
            val cyNorm = ((rect.centerY().toFloat() / safeH) * 1000f).toInt().coerceIn(0, 1000)
            val coordsUnspecified = (normX == 500 && normY == 500) || normX <= 0 || normY <= 0
            val driftedSignificantly =
              kotlin.math.abs(cxNorm - normX) > 120 || kotlin.math.abs(cyNorm - normY) > 120
            if (coordsUnspecified || (isExact && driftedSignificantly)) {
              val gestureOk = performTapNormalized(cxNorm, cyNorm, safeW, safeH)
              if (gestureOk) return true
              if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
          } else if ((normX == 500 && normY == 500) || normX <= 0 || normY <= 0) {
            if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
          }
        }
      }

      val tapped = performTapNormalized(normX, normY, safeW, safeH)
      if (tapped) return true
      if (cleanLabel.isNotBlank() && root != null) {
        val matched = findBestMatchingNode(root, cleanLabel) ?: return false
        val clickable =
          if (matched.isClickable) matched else findClickableAncestor(matched) ?: matched
        return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
      false
    }.getOrDefault(false)

  private fun findBestMatchingNode(
    root: AccessibilityNodeInfo,
    labelQuery: String,
  ): AccessibilityNodeInfo? = findBestMatchingNodeWithExactness(root, labelQuery).first

  private fun findBestMatchingNodeWithExactness(
    root: AccessibilityNodeInfo,
    labelQuery: String,
  ): Pair<AccessibilityNodeInfo?, Boolean> {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    val q = labelQuery.lowercase()
    var containsCandidate: AccessibilityNodeInfo? = null
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.packageName?.toString() != packageName && node.isVisibleToUser) {
        val text = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
        val viewId = node.viewIdResourceName?.substringAfterLast('/').orEmpty().trim()
        if (text.isNotEmpty()) {
          val lower = text.lowercase()
          if (lower == q) return node to true
          if (containsCandidate == null && (lower.contains(q) || q.contains(lower))) {
            containsCandidate = node
          }
        } else if (viewId.isNotEmpty()) {
          val lowerId = viewId.lowercase()
          if (lowerId == q) return node to true
          if (containsCandidate == null && (lowerId.contains(q) || q.contains(lowerId))) {
            containsCandidate = node
          }
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return containsCandidate to false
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

  fun performSetText(
    text: String,
    targetLabel: String = "",
    normX: Int = 500,
    normY: Int = 500,
    screenWidth: Int = 1080,
    screenHeight: Int = 2400,
  ): Boolean =
    runCatching {
      var root = rootInActiveWindow ?: return false
      var target = resolveEditableNode(root, targetLabel, normX, normY, screenWidth, screenHeight)

      if (target == null) {
        // Many chat/search bars open a real EditText only after tapping the prompt placeholder
        performSmartTap(normX, normY, targetLabel, screenWidth, screenHeight)
        Thread.sleep(160L)
        root = rootInActiveWindow ?: return false
        target = resolveEditableNode(root, targetLabel, normX, normY, screenWidth, screenHeight)
      }

      val editable = target ?: return false
      editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
      editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      val args =
        Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
      if (editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
        return true
      }
      // Retry once after tapping editable bounds directly
      val rect = Rect()
      editable.getBoundsInScreen(rect)
      if (rect.width() > 0 && rect.height() > 0) {
        val cx = ((rect.centerX().toFloat() / screenWidth.coerceAtLeast(1)) * 1000f).toInt()
        val cy = ((rect.centerY().toFloat() / screenHeight.coerceAtLeast(1)) * 1000f).toInt()
        performTapNormalized(cx, cy, screenWidth, screenHeight)
        Thread.sleep(140L)
        val refreshed =
          rootInActiveWindow?.let {
            resolveEditableNode(it, targetLabel, cx, cy, screenWidth, screenHeight)
          } ?: editable
        refreshed.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
      } else {
        false
      }
    }.getOrDefault(false)

  fun performImeEnter(): Boolean =
    runCatching {
      val root = rootInActiveWindow ?: return false
      val editable = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findFirstEditable(root)
      if (editable != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        if (editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
          return true
        }
      }
      val sendQueries = listOf("send", "send message", "submit", "search", "go")
      for (q in sendQueries) {
        val candidate = findBestMatchingNode(root, q)
        if (candidate != null) {
          val clickable =
            if (candidate.isClickable) candidate else findClickableAncestor(candidate) ?: candidate
          if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
          }
        }
      }
      false
    }.getOrDefault(false)

  private fun resolveEditableNode(
    root: AccessibilityNodeInfo,
    targetLabel: String,
    normX: Int,
    normY: Int,
    screenWidth: Int,
    screenHeight: Int,
  ): AccessibilityNodeInfo? {
    val cleanLabel = targetLabel.trim()
    if (cleanLabel.isNotBlank()) {
      val named = findBestMatchingNode(root, cleanLabel)
      if (named != null) {
        if (named.isEditable) return named
        findFirstEditable(named)?.let { return it }
      }
    }
    root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf {
      it.isEditable && it.isVisibleToUser && it.packageName?.toString() != packageName
    }?.let { return it }

    if (normX in 1..999 && normY in 1..999 && !(normX == 500 && normY == 500)) {
      findNearestEditable(root, normX, normY, screenWidth, screenHeight)?.let { return it }
    }
    return findFirstEditable(root)
  }

  private fun findNearestEditable(
    root: AccessibilityNodeInfo,
    normX: Int,
    normY: Int,
    screenWidth: Int,
    screenHeight: Int,
  ): AccessibilityNodeInfo? {
    val safeW = screenWidth.coerceAtLeast(1)
    val safeH = screenHeight.coerceAtLeast(1)
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var best: AccessibilityNodeInfo? = null
    var bestDist = Int.MAX_VALUE
    val rect = Rect()
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.packageName?.toString() != packageName && node.isEditable && node.isVisibleToUser) {
        node.getBoundsInScreen(rect)
        if (rect.width() > 0 && rect.height() > 0) {
          val cx = ((rect.centerX().toFloat() / safeW) * 1000f).toInt()
          val cy = ((rect.centerY().toFloat() / safeH) * 1000f).toInt()
          val dist = kotlin.math.abs(cx - normX) + kotlin.math.abs(cy - normY)
          if (dist < bestDist) {
            bestDist = dist
            best = node
          }
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return best
  }

  fun performSystemBack(): Boolean = runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }.getOrDefault(false)

  fun performSystemHome(): Boolean = runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }.getOrDefault(false)

  private fun findFirstEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.packageName?.toString() != packageName && node.isEditable && node.isVisibleToUser) {
        return node
      }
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
        "youtube music" to "com.google.android.apps.youtube.music",
        "yt music" to "com.google.android.apps.youtube.music",
        "chatgpt" to "com.openai.chatgpt",
        "chat gpt" to "com.openai.chatgpt",
        "openai" to "com.openai.chatgpt",
        "gemini" to "com.google.android.apps.bard",
        "claude" to "com.anthropic.claude",
        "grok" to "ai.x.grok",
        "perplexity" to "ai.perplexity.app.android",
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
        "discord" to "com.discord",
        "netflix" to "com.netflix.mediaclient",
        "x" to "com.twitter.android",
        "twitter" to "com.twitter.android",
        "reddit" to "com.reddit.frontpage",
        "clock" to "com.google.android.deskclock",
        "calculator" to "com.google.android.calculator",
        "calendar" to "com.google.android.calendar",
        "keep" to "com.google.android.keep",
        "messages" to "com.google.android.apps.messaging",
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
        }
      if (matched != null) {
        val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
      }

      if (clean.equals("camera", ignoreCase = true)) {
        runCatching {
          context.startActivity(
            Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
          )
          return true
        }
      }

      return false
    }
  }
}
