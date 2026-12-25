package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.RuntimeOverlayBus
import java.lang.ref.WeakReference

class RoamiesAccessibilityService : AccessibilityService() {

  @Volatile private var lastFocusBroadcastAtMs = 0L

  override fun onServiceConnected() {
    super.onServiceConnected()
    instanceRef = WeakReference(this)
    RuntimeOverlayBus.setAccessibilityConnected(true)
    notifyConnectionChanged(connected = true)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val eventPkg = event.packageName?.toString().orEmpty()
    if (eventPkg.isNotEmpty() && eventPkg == packageName) return

    val now = System.currentTimeMillis()
    val isHighPriorityEvent =
      event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
        event.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED ||
        event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED ||
        event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
        event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
        event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
    if (!isHighPriorityEvent && now - lastFocusBroadcastAtMs < 130L) return
    if (isHighPriorityEvent && now - lastFocusBroadcastAtMs < 65L) return

    val (safeW, safeH) = getAuthoritativeScreenSize(1080, 2400)
    val rect = Rect()
    val sourceNode = event.source ?: rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    var normX = 500
    var normY = if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) 300 else 500
    var focusLabel = event.text.firstOrNull()?.toString().orEmpty().trim()

    if (sourceNode != null && sourceNode.packageName?.toString() != packageName) {
      sourceNode.getBoundsInScreen(rect)
      val hugeContainer = rect.width() >= safeW * 0.90f && rect.height() >= safeH * 0.90f
      if (rect.width() > 0 && rect.height() > 0 && (!hugeContainer || event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) {
        normX = ((rect.centerX().toFloat() / safeW) * 1000f).toInt().coerceIn(20, 980)
        normY = ((rect.centerY().toFloat() / safeH) * 1000f).toInt().coerceIn(20, 980)
      } else if (!isHighPriorityEvent) {
        return
      }
      if (focusLabel.isBlank()) {
        focusLabel =
          (sourceNode.text?.toString() ?: sourceNode.contentDescription?.toString()).orEmpty().trim()
      }
    } else if (!isHighPriorityEvent) {
      return
    }

    lastFocusBroadcastAtMs = now
    broadcastActivityFocus(
      normX = normX,
      normY = normY,
      label = focusLabel.ifBlank { eventPkg.substringAfterLast('.') },
      appPackage = eventPkg,
    )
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

  private fun isActiveWindowHandsOff(): Boolean {
    val activePkg = rootInActiveWindow?.packageName?.toString().orEmpty()
    val verdict = com.example.ai.SafetyGuard.checkPackageHandsOff(activePkg)
    return verdict.level == com.example.ai.SafetyLevel.BLOCK
  }

  private fun broadcastActivityFocus(
    normX: Int,
    normY: Int,
    label: String,
    appPackage: String = "",
  ) {
    RuntimeOverlayBus.reportActivityFocus(normX, normY, label)
    runCatching {
      sendBroadcast(
        Intent(ACTION_A11Y_ACTIVITY_FOCUS)
          .setPackage(packageName)
          .putExtra(EXTRA_FOCUS_X, normX.coerceIn(0, 1000))
          .putExtra(EXTRA_FOCUS_Y, normY.coerceIn(0, 1000))
          .putExtra(EXTRA_FOCUS_LABEL, label.take(40))
          .putExtra(EXTRA_FOCUS_PACKAGE, appPackage.take(120))
      )
    }
  }

  private data class ScreenMetricsInfo(
    val widthPx: Int,
    val heightPx: Int,
    val topInsetPx: Int,
    val bottomInsetPx: Int,
    val leftInsetPx: Int,
    val rightInsetPx: Int,
  )

  private fun getScreenMetricsInfo(fallbackW: Int, fallbackH: Int): ScreenMetricsInfo =
    runCatching {
      val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val metrics = wm.maximumWindowMetrics
        val bounds = metrics.bounds
        val insets =
          metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
          )
        ScreenMetricsInfo(
          widthPx = bounds.width().coerceAtLeast(fallbackW).coerceAtLeast(1),
          heightPx = bounds.height().coerceAtLeast(fallbackH).coerceAtLeast(1),
          topInsetPx = insets.top.coerceAtLeast(0),
          bottomInsetPx = insets.bottom.coerceAtLeast(0),
          leftInsetPx = insets.left.coerceAtLeast(0),
          rightInsetPx = insets.right.coerceAtLeast(0),
        )
      } else {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
        ScreenMetricsInfo(
          widthPx = dm.widthPixels.coerceAtLeast(1),
          heightPx = dm.heightPixels.coerceAtLeast(1),
          topInsetPx = 0,
          bottomInsetPx = 0,
          leftInsetPx = 0,
          rightInsetPx = 0,
        )
      }
    }.getOrElse {
      ScreenMetricsInfo(
        widthPx = fallbackW.coerceAtLeast(1),
        heightPx = fallbackH.coerceAtLeast(1),
        topInsetPx = 0,
        bottomInsetPx = 0,
        leftInsetPx = 0,
        rightInsetPx = 0,
      )
    }

  private fun getAuthoritativeScreenSize(fallbackW: Int, fallbackH: Int): Pair<Int, Int> {
    val info = getScreenMetricsInfo(fallbackW, fallbackH)
    return info.widthPx to info.heightPx
  }

  fun captureVisibleNodesSummary(screenWidth: Int, screenHeight: Int): String =
    runCatching {
      val root = rootInActiveWindow ?: return ""
      val lines = mutableListOf<String>()
      val info = getScreenMetricsInfo(screenWidth, screenHeight)
      val safeW = info.widthPx
      val safeH = info.heightPx
      val orientation = if (safeW > safeH) "LANDSCAPE" else "PORTRAIT"
      val topInsetN = ((info.topInsetPx.toFloat() / safeH) * 1000f).toInt().coerceIn(0, 200)
      val bottomInsetN = ((info.bottomInsetPx.toFloat() / safeH) * 1000f).toInt().coerceIn(0, 200)
      val leftInsetN = ((info.leftInsetPx.toFloat() / safeW) * 1000f).toInt().coerceIn(0, 200)
      val rightInsetN = ((info.rightInsetPx.toFloat() / safeW) * 1000f).toInt().coerceIn(0, 200)

      lines.add("Screen Orientation: $orientation (${safeW}x${safeH})")
      lines.add("Safe Area Insets (0..1000): top=$topInsetN, bottom=$bottomInsetN, left=$leftInsetN, right=$rightInsetN")
      val activePkg = root.packageName?.toString().orEmpty()
      if (activePkg.isNotEmpty() && activePkg != packageName) {
        lines.add("Active App Package: $activePkg")
      }
      val nodeRect = Rect()
      val ancestorRect = Rect()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)

      while (queue.isNotEmpty() && lines.size < 160) {
        val node = queue.removeFirst()
        if (node.packageName?.toString() == packageName) continue

        val label =
          (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
        val viewIdHint = node.viewIdResourceName?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        val shortClass = node.className?.toString()?.substringAfterLast('.')?.takeIf { it.isNotBlank() } ?: "View"
        val clickableAncestor = findTightClickableAncestor(node, safeH)
        val effectiveClickable = node.isClickable || clickableAncestor != null

        if (
          node.isVisibleToUser &&
            (label.isNotEmpty() || node.isEditable || (node.isClickable && viewIdHint != null) || node.isScrollable)
        ) {
          node.getBoundsInScreen(nodeRect)
          var targetRect = nodeRect
          if (!node.isClickable && clickableAncestor != null && label.isNotEmpty()) {
            clickableAncestor.getBoundsInScreen(ancestorRect)
            val reasonableHeight =
              ancestorRect.height() <= safeH * 0.25f &&
                (nodeRect.height() <= 0 || ancestorRect.height() <= nodeRect.height() * 2.5f)
            if (reasonableHeight && ancestorRect.width() > 0 && ancestorRect.height() > 0) {
              targetRect = ancestorRect
            }
          }
          if (targetRect.width() > 0 && targetRect.height() > 0) {
            lines.add(
              formatNodeLine(
                label = label.ifBlank { viewIdHint ?: "element" },
                className = shortClass,
                clickable = effectiveClickable,
                editable = node.isEditable,
                focused = node.isFocused,
                scrollable = node.isScrollable,
                leftPx = targetRect.left,
                topPx = targetRect.top,
                rightPx = targetRect.right,
                bottomPx = targetRect.bottom,
                screenW = safeW,
                screenH = safeH,
              )
            )
          }
        }
        for (i in 0 until node.childCount) {
          node.getChild(i)?.let { queue.add(it) }
        }
      }
      lines.joinToString("\n")
    }.getOrDefault("")

  private fun findTightClickableAncestor(node: AccessibilityNodeInfo, safeH: Int): AccessibilityNodeInfo? =
    runCatching {
      val nodeRect = Rect()
      node.getBoundsInScreen(nodeRect)
      val ancRect = Rect()
      var parent = node.parent
      var hops = 0
      while (parent != null && hops < 4) {
        if (parent.isClickable && parent.isVisibleToUser) {
          parent.getBoundsInScreen(ancRect)
          val notBloated =
            ancRect.height() <= safeH * 0.28f &&
              (nodeRect.height() <= 0 || ancRect.height() <= nodeRect.height() * 2.8f)
          if (notBloated) return parent
        }
        parent = parent.parent
        hops++
      }
      null
    }.getOrNull()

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
      val (safeW, safeH) = getAuthoritativeScreenSize(screenWidth, screenHeight)
      var root = rootInActiveWindow

      fun attemptTapOnNode(node: AccessibilityNodeInfo): Boolean {
        val nodeRect = Rect()
        node.getBoundsInScreen(nodeRect)
        val tightAncestor = findTightClickableAncestor(node, safeH)
        val boundsNode =
          if (node.isClickable || tightAncestor == null) node else tightAncestor
        val tapRect = Rect()
        boundsNode.getBoundsInScreen(tapRect)
        val finalRect = if (tapRect.width() > 0 && tapRect.height() > 0) tapRect else nodeRect
        if (finalRect.width() > 0 && finalRect.height() > 0 && finalRect.height() <= safeH * 0.48f) {
          val cxNorm = ((finalRect.centerX().toFloat() / safeW) * 1000f).toInt().coerceIn(1, 999)
          val cyNorm = ((finalRect.centerY().toFloat() / safeH) * 1000f).toInt().coerceIn(1, 999)
          broadcastActivityFocus(cxNorm, cyNorm, cleanLabel)
          if (performTapNormalized(cxNorm, cyNorm, safeW, safeH)) return true
        }
        val clickable = if (node.isClickable) node else tightAncestor ?: findClickableAncestor(node) ?: node
        return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }

      if (cleanLabel.isNotBlank() && root != null) {
        val matched = findBestMatchingNodeWeighted(root, cleanLabel, safeW, safeH)
        if (matched != null) {
          if (attemptTapOnNode(matched)) return true
        }

        // YouTube player HUD controls auto-fade after ~2.5s; wake player controls and re-resolve live node
        val activePkg = root.packageName?.toString().orEmpty().lowercase()
        if (activePkg.contains("youtube") && isPlayerControlQuery(cleanLabel)) {
          val wakeY = if (safeW > safeH) 500 else 215
          performTapNormalized(500, wakeY, safeW, safeH)
          Thread.sleep(280L)
          root = rootInActiveWindow
          if (root != null) {
            val revealed = findBestMatchingNodeWeighted(root, cleanLabel, safeW, safeH)
            if (revealed != null && attemptTapOnNode(revealed)) {
              return true
            }
          }
          // Safeguard: NEVER blindly tap the description/title band below YouTube portrait player
          if (!isSafePortraitPlayerControlFallback(cleanLabel, normY, safeW, safeH)) {
            return false
          }
        }
      }

      broadcastActivityFocus(normX, normY, cleanLabel)
      val tapped = performTapNormalized(normX, normY, safeW, safeH)
      if (tapped) return true
      if (cleanLabel.isNotBlank() && root != null) {
        val matched = findBestMatchingNodeWeighted(root, cleanLabel, safeW, safeH) ?: return false
        val clickable =
          if (matched.isClickable) matched else findClickableAncestor(matched) ?: matched
        return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      }
      false
    }.getOrDefault(false)

  private fun findBestMatchingNode(
    root: AccessibilityNodeInfo,
    labelQuery: String,
  ): AccessibilityNodeInfo? {
    val (safeW, safeH) = getAuthoritativeScreenSize(1080, 2400)
    return findBestMatchingNodeWeighted(root, labelQuery, safeW, safeH)
  }

  private fun findBestMatchingNodeWeighted(
    root: AccessibilityNodeInfo,
    labelQuery: String,
    safeW: Int,
    safeH: Int,
  ): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    val rect = Rect()
    var bestNode: AccessibilityNodeInfo? = null
    var bestScore = 0
    while (queue.isNotEmpty()) {
      val node = queue.removeFirst()
      if (node.packageName?.toString() != packageName && node.isVisibleToUser) {
        val text = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty().trim()
        val viewId = node.viewIdResourceName?.substringAfterLast('/').orEmpty().trim()
        if (text.isNotEmpty() || viewId.isNotEmpty()) {
          node.getBoundsInScreen(rect)
          if (rect.width() > 0 && rect.height() > 0) {
            val score =
              scoreNodeMatch(
                query = labelQuery,
                nodeText = text,
                nodeViewId = viewId,
                isClickable = node.isClickable || findTightClickableAncestor(node, safeH) != null,
                widthRatio = rect.width().toFloat() / safeW.coerceAtLeast(1),
                heightRatio = rect.height().toFloat() / safeH.coerceAtLeast(1),
              )
            if (score > bestScore) {
              bestScore = score
              bestNode = node
            }
          }
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return bestNode
  }

  fun performTapNormalized(normX: Int, normY: Int, screenWidth: Int, screenHeight: Int): Boolean =
    runCatching {
      if (isActiveWindowHandsOff()) return false
      val info = getScreenMetricsInfo(screenWidth, screenHeight)
      val (xPx, yPx) =
        mapNormalizedToScreenPx(
          normX = normX,
          normY = normY,
          screenWidth = info.widthPx,
          screenHeight = info.heightPx,
          leftInsetPx = info.leftInsetPx,
          rightInsetPx = info.rightInsetPx,
        )
      broadcastActivityFocus(normX, normY, "")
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
      if (isActiveWindowHandsOff()) return false
      val (safeW, safeH) = getAuthoritativeScreenSize(screenWidth, screenHeight)
      val xPx = ((normX.coerceIn(0, 1000) / 1000f) * safeW.coerceAtLeast(2)).coerceIn(1f, safeW - 1f)
      val yPx = ((normY.coerceIn(0, 1000) / 1000f) * safeH.coerceAtLeast(2)).coerceIn(1f, safeH - 1f)
      broadcastActivityFocus(normX, normY, "Long press")
      val path = Path().apply { moveTo(xPx, yPx) }
      val stroke = GestureDescription.StrokeDescription(path, 0L, 620L)
      dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }.getOrDefault(false)

  fun performSwipeDirection(direction: String, screenWidth: Int, screenHeight: Int): Boolean =
    runCatching {
      if (isActiveWindowHandsOff()) return false
      val (safeW, safeH) = getAuthoritativeScreenSize(screenWidth, screenHeight)
      val wF = safeW.coerceAtLeast(2).toFloat()
      val hF = safeH.coerceAtLeast(2).toFloat()
      val cx = wF / 2f
      val cy = hF / 2f
      val path = Path()
      when (direction.lowercase()) {
        "up" -> {
          path.moveTo(cx, hF * 0.28f)
          path.lineTo(cx, hF * 0.74f)
        }
        "left" -> {
          path.moveTo(wF * 0.80f, cy)
          path.lineTo(wF * 0.20f, cy)
        }
        "right" -> {
          path.moveTo(wF * 0.20f, cy)
          path.lineTo(wF * 0.80f, cy)
        }
        else -> {
          path.moveTo(cx, hF * 0.74f)
          path.lineTo(cx, hF * 0.28f)
        }
      }
      broadcastActivityFocus(500, 500, "Swipe $direction")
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
      if (isActiveWindowHandsOff()) return false
      val (safeW, safeH) = getAuthoritativeScreenSize(screenWidth, screenHeight)
      var root = rootInActiveWindow ?: return false
      var target = resolveEditableNode(root, targetLabel, normX, normY, safeW, safeH)

      if (target == null) {
        // Many chat/search bars open a real EditText only after tapping the prompt placeholder
        performSmartTap(normX, normY, targetLabel, safeW, safeH)
        Thread.sleep(160L)
        root = rootInActiveWindow ?: return false
        target = resolveEditableNode(root, targetLabel, normX, normY, safeW, safeH)
      }

      val editable = target ?: return false
      val editRect = Rect()
      editable.getBoundsInScreen(editRect)
      if (editRect.width() > 0 && editRect.height() > 0) {
        val ex = ((editRect.centerX().toFloat() / safeW) * 1000f).toInt().coerceIn(0, 1000)
        val ey = ((editRect.centerY().toFloat() / safeH) * 1000f).toInt().coerceIn(0, 1000)
        broadcastActivityFocus(ex, ey, targetLabel.ifBlank { "Input" })
      }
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
      if (editRect.width() > 0 && editRect.height() > 0) {
        val cx = ((editRect.centerX().toFloat() / safeW.coerceAtLeast(1)) * 1000f).toInt()
        val cy = ((editRect.centerY().toFloat() / safeH.coerceAtLeast(1)) * 1000f).toInt()
        performTapNormalized(cx, cy, safeW, safeH)
        Thread.sleep(140L)
        val refreshed =
          rootInActiveWindow?.let {
            resolveEditableNode(it, targetLabel, cx, cy, safeW, safeH)
          } ?: editable
        refreshed.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
      } else {
        false
      }
    }.getOrDefault(false)

  fun performImeEnter(): Boolean =
    runCatching {
      if (isActiveWindowHandsOff()) return false
      val root = rootInActiveWindow ?: return false
      val editable = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findFirstEditable(root)
      if (editable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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

    const val ACTION_A11Y_ACTIVITY_FOCUS = "com.example.action.A11Y_ACTIVITY_FOCUS"
    const val EXTRA_FOCUS_X = "extra_focus_x"
    const val EXTRA_FOCUS_Y = "extra_focus_y"
    const val EXTRA_FOCUS_LABEL = "extra_focus_label"
    const val EXTRA_FOCUS_PACKAGE = "extra_focus_package"

    @Volatile private var instanceRef: WeakReference<RoamiesAccessibilityService>? = null

    fun current(): RoamiesAccessibilityService? = instanceRef?.get()

    internal fun mapNormalizedToScreenPx(
      normX: Int,
      normY: Int,
      screenWidth: Int,
      screenHeight: Int,
      leftInsetPx: Int = 0,
      rightInsetPx: Int = 0,
    ): Pair<Float, Float> {
      val safeW = screenWidth.coerceAtLeast(2)
      val safeH = screenHeight.coerceAtLeast(2)
      val minX = (leftInsetPx + 1).coerceAtMost(safeW - 2).toFloat()
      val maxX = (safeW - rightInsetPx - 1).toFloat().coerceAtLeast(minX + 1f)
      val xPx = ((normX.coerceIn(0, 1000) / 1000f) * safeW).coerceIn(minX, maxX)
      val yPx = ((normY.coerceIn(0, 1000) / 1000f) * safeH).coerceIn(1f, safeH - 1f)
      return xPx to yPx
    }

    internal fun formatNodeLine(
      label: String,
      className: String,
      clickable: Boolean,
      editable: Boolean,
      focused: Boolean,
      scrollable: Boolean,
      leftPx: Int,
      topPx: Int,
      rightPx: Int,
      bottomPx: Int,
      screenW: Int,
      screenH: Int,
    ): String {
      val safeW = screenW.coerceAtLeast(1).toFloat()
      val safeH = screenH.coerceAtLeast(1).toFloat()
      val lN = ((leftPx / safeW) * 1000f).toInt().coerceIn(0, 1000)
      val tN = ((topPx / safeH) * 1000f).toInt().coerceIn(0, 1000)
      val rN = ((rightPx / safeW) * 1000f).toInt().coerceIn(lN, 1000)
      val bN = ((bottomPx / safeH) * 1000f).toInt().coerceIn(tN, 1000)
      val cx = ((lN + rN) / 2).coerceIn(0, 1000)
      val cy = ((tN + bN) / 2).coerceIn(0, 1000)
      val flags =
        listOfNotNull(
            if (clickable) "clickable" else null,
            if (editable) "editable" else null,
            if (focused) "focused" else null,
            if (scrollable) "scrollable" else null,
          )
          .joinToString(",")
      val cleanLabel = label.replace("\n", " ").trim().take(68)
      return "- \"$cleanLabel\" ($className, $flags) bounds=[$lN,$tN,$rN,$bN] @ [$cx, $cy]"
    }

    internal fun isPlayerControlQuery(query: String): Boolean {
      val q = query.lowercase()
      return q.contains("fullscreen") ||
        q.contains("full screen") ||
        q.contains("play video") ||
        q == "play" ||
        q.contains("pause") ||
        q.contains("captions") ||
        q.contains("mute") ||
        q.contains("replay")
    }

    internal fun isSafePortraitPlayerControlFallback(
      query: String,
      normY: Int,
      screenWidth: Int,
      screenHeight: Int,
    ): Boolean {
      if (screenWidth > screenHeight) return true // Landscape has no portrait description strip beneath player
      if (!isPlayerControlQuery(query)) return true
      val q = query.lowercase()
      if (q.contains("description") || q.contains("more") || q.contains("title")) return true
      // In YouTube portrait, video player occupies y ~ 40..335; description/title starts immediately at y ~ 340..540.
      return normY !in 336..560
    }

    internal fun scoreNodeMatch(
      query: String,
      nodeText: String,
      nodeViewId: String,
      isClickable: Boolean,
      widthRatio: Float,
      heightRatio: Float,
    ): Int {
      val q = query.trim().lowercase()
      if (q.isEmpty()) return 0

      val expandedQueries = buildSet {
        add(q)
        if (q.contains("fullscreen") || q.contains("full screen")) {
          add("enter fullscreen")
          add("fullscreen")
          add("fullscreen_button")
          add("maximize")
        }
        if (q == "play" || q.contains("play video")) {
          add("play video")
          add("play")
          add("player_control_play_pause_replay_button")
        }
        if (q == "pause" || q.contains("pause video")) {
          add("pause video")
          add("pause")
          add("player_control_play_pause_replay_button")
        }
      }

      val tLower = nodeText.trim().lowercase()
      val idLower = nodeViewId.trim().lowercase()

      // Guardrail: reject description/title/social rows when targeting video player controls
      if (isPlayerControlQuery(q)) {
        val forbidden = listOf("description", "expand description", "more", "subscribe", "comments", "download", "share", "dislike")
        if (forbidden.any { f -> tLower.contains(f) || idLower.contains(f) }) {
          return -200
        }
      }

      var baseScore = 0
      for (cand in expandedQueries) {
        if (tLower == cand) {
          baseScore = maxOf(baseScore, 140)
        } else if (idLower == cand) {
          baseScore = maxOf(baseScore, 125)
        } else if (tLower.isNotEmpty() && tLower.startsWith(cand)) {
          baseScore = maxOf(baseScore, 95)
        } else if (tLower.contains(cand)) {
          baseScore = maxOf(baseScore, 75)
        } else if (idLower.contains(cand)) {
          baseScore = maxOf(baseScore, 65)
        } else if (tLower.length >= 4 && cand.contains(tLower)) {
          baseScore = maxOf(baseScore, 42)
        }
      }
      if (baseScore == 0) return 0

      if (isClickable) baseScore += 22
      if (heightRatio > 0.42f || (widthRatio > 0.90f && heightRatio > 0.30f)) {
        baseScore -= 95
      } else if (heightRatio <= 0.14f && widthRatio <= 0.25f) {
        // Small crisp button icon (like Enter fullscreen or Play icon)
        baseScore += 14
      }
      return baseScore
    }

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
