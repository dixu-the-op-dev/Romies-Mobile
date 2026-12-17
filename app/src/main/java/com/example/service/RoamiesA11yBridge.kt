package com.example.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

data class AccessibilityHealth(
  val enabledInSettings: Boolean,
  val connected: Boolean,
) {
  val isMalfunctioning: Boolean
    get() = enabledInSettings && !connected
}

class RoamiesA11yBridgeProvider : ContentProvider() {
  override fun onCreate(): Boolean = true

  override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
    val service = RoamiesAccessibilityService.current()
    val result = Bundle()
    if (service == null) {
      result.putBoolean(KEY_CONNECTED, false)
      result.putBoolean(KEY_OK, false)
      return result
    }
    result.putBoolean(KEY_CONNECTED, true)
    when (method) {
      METHOD_PING -> {
        result.putBoolean(KEY_OK, true)
      }
      METHOD_CAPTURE_TREE -> {
        val w = extras?.getInt(KEY_WIDTH, 1080) ?: 1080
        val h = extras?.getInt(KEY_HEIGHT, 2400) ?: 2400
        result.putString(KEY_SUMMARY, service.captureVisibleNodesSummary(w, h))
        result.putBoolean(KEY_OK, true)
      }
      METHOD_SMART_TAP -> {
        val x = extras?.getInt(KEY_X, 500) ?: 500
        val y = extras?.getInt(KEY_Y, 500) ?: 500
        val label = extras?.getString(KEY_LABEL).orEmpty()
        val w = extras?.getInt(KEY_WIDTH, 1080) ?: 1080
        val h = extras?.getInt(KEY_HEIGHT, 2400) ?: 2400
        result.putBoolean(KEY_OK, service.performSmartTap(x, y, label, w, h))
      }
      METHOD_LONG_PRESS -> {
        val x = extras?.getInt(KEY_X, 500) ?: 500
        val y = extras?.getInt(KEY_Y, 500) ?: 500
        val w = extras?.getInt(KEY_WIDTH, 1080) ?: 1080
        val h = extras?.getInt(KEY_HEIGHT, 2400) ?: 2400
        result.putBoolean(KEY_OK, service.performLongPressNormalized(x, y, w, h))
      }
      METHOD_SWIPE -> {
        val dir = extras?.getString(KEY_DIRECTION, "down") ?: "down"
        val w = extras?.getInt(KEY_WIDTH, 1080) ?: 1080
        val h = extras?.getInt(KEY_HEIGHT, 2400) ?: 2400
        result.putBoolean(KEY_OK, service.performSwipeDirection(dir, w, h))
      }
      METHOD_SET_TEXT -> {
        val text = extras?.getString(KEY_TEXT).orEmpty()
        val label = extras?.getString(KEY_LABEL).orEmpty()
        val x = extras?.getInt(KEY_X, 500) ?: 500
        val y = extras?.getInt(KEY_Y, 500) ?: 500
        val w = extras?.getInt(KEY_WIDTH, 1080) ?: 1080
        val h = extras?.getInt(KEY_HEIGHT, 2400) ?: 2400
        result.putBoolean(KEY_OK, service.performSetText(text, label, x, y, w, h))
      }
      METHOD_IME_ENTER -> {
        result.putBoolean(KEY_OK, service.performImeEnter())
      }
      METHOD_BACK -> {
        result.putBoolean(KEY_OK, service.performSystemBack())
      }
      METHOD_HOME -> {
        result.putBoolean(KEY_OK, service.performSystemHome())
      }
    }
    return result
  }

  override fun query(
    uri: Uri,
    projection: Array<out String>?,
    selection: String?,
    selectionArgs: Array<out String>?,
    sortOrder: String?,
  ): Cursor? = null

  override fun getType(uri: Uri): String? = null

  override fun insert(uri: Uri, values: ContentValues?): Uri? = null

  override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

  override fun update(
    uri: Uri,
    values: ContentValues?,
    selection: String?,
    selectionArgs: Array<out String>?,
  ): Int = 0

  companion object {
    const val METHOD_PING = "ping"
    const val METHOD_CAPTURE_TREE = "capture_tree"
    const val METHOD_SMART_TAP = "smart_tap"
    const val METHOD_LONG_PRESS = "long_press"
    const val METHOD_SWIPE = "swipe"
    const val METHOD_SET_TEXT = "set_text"
    const val METHOD_IME_ENTER = "ime_enter"
    const val METHOD_BACK = "back"
    const val METHOD_HOME = "home"

    const val KEY_CONNECTED = "connected"
    const val KEY_OK = "ok"
    const val KEY_SUMMARY = "summary"
    const val KEY_WIDTH = "width"
    const val KEY_HEIGHT = "height"
    const val KEY_X = "x"
    const val KEY_Y = "y"
    const val KEY_LABEL = "label"
    const val KEY_DIRECTION = "direction"
    const val KEY_TEXT = "text"
  }
}

object RoamiesA11yBridge {
  private fun bridgeUri(context: Context): Uri =
    Uri.parse("content://${context.packageName}.a11ybridge")

  fun isEnabledInSystemSettings(context: Context): Boolean {
    val targetComponent = ComponentName(context, RoamiesAccessibilityService::class.java)
    val expectedFlat = targetComponent.flattenToString()
    val expectedShort = targetComponent.flattenToShortString()

    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val inEnabledList =
      runCatching {
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
          ?.any { info ->
            val svc = info.resolveInfo?.serviceInfo
            svc != null &&
              svc.packageName == context.packageName &&
              svc.name == RoamiesAccessibilityService::class.java.name
          } == true
      }.getOrDefault(false)

    val secureSetting =
      runCatching {
        Settings.Secure.getString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
      }.getOrNull().orEmpty()

    val inSecureSetting =
      secureSetting.split(':').any { entry ->
        val trimmed = entry.trim()
        trimmed.equals(expectedFlat, ignoreCase = true) ||
          trimmed.equals(expectedShort, ignoreCase = true)
      }

    return inEnabledList || inSecureSetting
  }

  fun checkHealth(context: Context): AccessibilityHealth {
    if (RoamiesAccessibilityService.current() != null) {
      return AccessibilityHealth(enabledInSettings = true, connected = true)
    }
    val enabled = isEnabledInSystemSettings(context)
    if (!enabled) {
      return AccessibilityHealth(enabledInSettings = false, connected = false)
    }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_PING,
          null,
          null,
        )
      }.getOrNull()
    val connected = reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_CONNECTED, false) == true
    return AccessibilityHealth(enabledInSettings = true, connected = connected)
  }

  fun isConnected(context: Context): Boolean = checkHealth(context).connected

  fun captureVisibleNodesSummary(context: Context, screenWidth: Int, screenHeight: Int): String {
    RoamiesAccessibilityService.current()?.let {
      return it.captureVisibleNodesSummary(screenWidth, screenHeight)
    }
    if (!isEnabledInSystemSettings(context)) return ""
    val extras =
      Bundle().apply {
        putInt(RoamiesA11yBridgeProvider.KEY_WIDTH, screenWidth)
        putInt(RoamiesA11yBridgeProvider.KEY_HEIGHT, screenHeight)
      }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_CAPTURE_TREE,
          null,
          extras,
        )
      }.getOrNull()
    return reply?.getString(RoamiesA11yBridgeProvider.KEY_SUMMARY).orEmpty()
  }

  fun performSmartTap(
    context: Context,
    normX: Int,
    normY: Int,
    targetLabel: String,
    screenWidth: Int,
    screenHeight: Int,
  ): Boolean {
    RoamiesAccessibilityService.current()?.let {
      return it.performSmartTap(normX, normY, targetLabel, screenWidth, screenHeight)
    }
    if (!isEnabledInSystemSettings(context)) return false
    val extras =
      Bundle().apply {
        putInt(RoamiesA11yBridgeProvider.KEY_X, normX)
        putInt(RoamiesA11yBridgeProvider.KEY_Y, normY)
        putString(RoamiesA11yBridgeProvider.KEY_LABEL, targetLabel)
        putInt(RoamiesA11yBridgeProvider.KEY_WIDTH, screenWidth)
        putInt(RoamiesA11yBridgeProvider.KEY_HEIGHT, screenHeight)
      }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_SMART_TAP,
          null,
          extras,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performLongPressNormalized(
    context: Context,
    normX: Int,
    normY: Int,
    screenWidth: Int,
    screenHeight: Int,
  ): Boolean {
    RoamiesAccessibilityService.current()?.let {
      return it.performLongPressNormalized(normX, normY, screenWidth, screenHeight)
    }
    if (!isEnabledInSystemSettings(context)) return false
    val extras =
      Bundle().apply {
        putInt(RoamiesA11yBridgeProvider.KEY_X, normX)
        putInt(RoamiesA11yBridgeProvider.KEY_Y, normY)
        putInt(RoamiesA11yBridgeProvider.KEY_WIDTH, screenWidth)
        putInt(RoamiesA11yBridgeProvider.KEY_HEIGHT, screenHeight)
      }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_LONG_PRESS,
          null,
          extras,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performSwipeDirection(
    context: Context,
    direction: String,
    screenWidth: Int,
    screenHeight: Int,
  ): Boolean {
    RoamiesAccessibilityService.current()?.let {
      return it.performSwipeDirection(direction, screenWidth, screenHeight)
    }
    if (!isEnabledInSystemSettings(context)) return false
    val extras =
      Bundle().apply {
        putString(RoamiesA11yBridgeProvider.KEY_DIRECTION, direction)
        putInt(RoamiesA11yBridgeProvider.KEY_WIDTH, screenWidth)
        putInt(RoamiesA11yBridgeProvider.KEY_HEIGHT, screenHeight)
      }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_SWIPE,
          null,
          extras,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performSetText(
    context: Context,
    text: String,
    targetLabel: String = "",
    normX: Int = 500,
    normY: Int = 500,
    screenWidth: Int = 1080,
    screenHeight: Int = 2400,
  ): Boolean {
    RoamiesAccessibilityService.current()?.let {
      return it.performSetText(text, targetLabel, normX, normY, screenWidth, screenHeight)
    }
    if (!isEnabledInSystemSettings(context)) return false
    val extras =
      Bundle().apply {
        putString(RoamiesA11yBridgeProvider.KEY_TEXT, text)
        putString(RoamiesA11yBridgeProvider.KEY_LABEL, targetLabel)
        putInt(RoamiesA11yBridgeProvider.KEY_X, normX)
        putInt(RoamiesA11yBridgeProvider.KEY_Y, normY)
        putInt(RoamiesA11yBridgeProvider.KEY_WIDTH, screenWidth)
        putInt(RoamiesA11yBridgeProvider.KEY_HEIGHT, screenHeight)
      }
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_SET_TEXT,
          null,
          extras,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performImeEnter(context: Context): Boolean {
    RoamiesAccessibilityService.current()?.let { return it.performImeEnter() }
    if (!isEnabledInSystemSettings(context)) return false
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_IME_ENTER,
          null,
          null,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performSystemBack(context: Context): Boolean {
    RoamiesAccessibilityService.current()?.let { return it.performSystemBack() }
    if (!isEnabledInSystemSettings(context)) return false
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_BACK,
          null,
          null,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }

  fun performSystemHome(context: Context): Boolean {
    RoamiesAccessibilityService.current()?.let { return it.performSystemHome() }
    if (!isEnabledInSystemSettings(context)) return false
    val reply =
      runCatching {
        context.contentResolver.call(
          bridgeUri(context),
          RoamiesA11yBridgeProvider.METHOD_HOME,
          null,
          null,
        )
      }.getOrNull()
    return reply?.getBoolean(RoamiesA11yBridgeProvider.KEY_OK, false) == true
  }
}
