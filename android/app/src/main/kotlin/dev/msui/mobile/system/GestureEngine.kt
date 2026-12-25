package dev.msui.mobile.system

import dev.msui.mobile.core.GestureAction
import kotlin.math.abs

enum class DetectedGesture {
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
}

/**
 * Resolves touch drag deltas cleanly while preventing accidental diagonal conflicts.
 */
object GestureEngine {
    const val DEFAULT_THRESHOLD_PX = 110f
    private const val DOMINANCE_RATIO = 1.35f

    fun classifyDrag(
        totalDragX: Float,
        totalDragY: Float,
        thresholdPx: Float = DEFAULT_THRESHOLD_PX,
    ): DetectedGesture? {
        val absX = abs(totalDragX)
        val absY = abs(totalDragY)
        if (absX < thresholdPx && absY < thresholdPx) return null

        return when {
            absY > absX * DOMINANCE_RATIO -> {
                if (totalDragY < 0f) DetectedGesture.SWIPE_UP else DetectedGesture.SWIPE_DOWN
            }
            absX > absY * DOMINANCE_RATIO -> {
                if (totalDragX < 0f) DetectedGesture.SWIPE_LEFT else DetectedGesture.SWIPE_RIGHT
            }
            else -> null
        }
    }

    fun humanLabel(action: GestureAction): String = when (action) {
        GestureAction.NONE -> "None"
        GestureAction.OPEN_DRAWER -> "Open App Drawer"
        GestureAction.OPEN_SEARCH -> "Open Search"
        GestureAction.EXPAND_NOTIFICATIONS -> "Expand Notifications"
        GestureAction.OPEN_WELLBEING -> "Open Wellbeing"
        GestureAction.OPEN_SETTINGS -> "Open Settings"
        GestureAction.LOCK_SCREEN -> "Lock Screen"
    }
}
