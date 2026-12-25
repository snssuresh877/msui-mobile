package dev.msui.mobile.wellbeing

import dev.msui.mobile.core.FocusConfig
import dev.msui.mobile.core.FocusEvaluation
import dev.msui.mobile.core.FocusSession
import dev.msui.mobile.core.NativeCore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar

/**
 * Evaluates focus sessions and recurring schedules on demand using Rust core logic.
 * Zero background services or alarm polling are used.
 */
object WellbeingController {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun evaluateNow(
        config: FocusConfig,
        manualSession: FocusSession?,
        nowMs: Long = System.currentTimeMillis(),
    ): FocusEvaluation {
        if (!config.enabled) return FocusEvaluation()

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        // Map Calendar.MONDAY (2)..SUNDAY (1) -> 0..6
        val dayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val manualJson = manualSession?.let { json.encodeToString(it) }.orEmpty()
        val schedulesJson = json.encodeToString(config.schedules)

        val raw = NativeCore.evaluateFocusState(
            focusEnabled = config.enabled,
            hideDistracting = config.hideDistractingApps,
            manualSessionJson = manualJson,
            schedulesJson = schedulesJson,
            nowMs = nowMs,
            dayOfWeek = dayOfWeek,
            minuteOfDay = minuteOfDay,
        )
        return runCatching { json.decodeFromString<FocusEvaluation>(raw) }
            .getOrDefault(FocusEvaluation())
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
