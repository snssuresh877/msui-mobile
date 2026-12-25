package dev.msui.mobile.system

import android.app.admin.DeviceAdminReceiver

/**
 * Optional Device Admin strictly requesting `force-lock` so users who enable it
 * can lock the screen on double-tap without any AccessibilityService workaround.
 */
class MsuiDeviceAdminReceiver : DeviceAdminReceiver()
