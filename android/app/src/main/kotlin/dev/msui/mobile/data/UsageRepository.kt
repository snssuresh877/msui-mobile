package dev.msui.mobile.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.NativeCore
import dev.msui.mobile.core.UsageRecord
import dev.msui.mobile.core.UsageSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar

/**
 * On-demand Digital Wellbeing reader using [UsageStatsManager].
 *
 * Strictly zero background polling and zero remote transmission: stats are
 * queried only when the user opens the Wellbeing screen while permission is granted.
 */
class UsageRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadDailySummary(
        knownApps: List<AppEntry>,
        dailyGoalMinutes: Int,
        reminderIntervalMinutes: Int,
    ): UsageSummary = withContext(Dispatchers.IO) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        loadSummarySince(
            startTimeMs = cal.timeInMillis,
            endTimeMs = System.currentTimeMillis(),
            intervalType = UsageStatsManager.INTERVAL_DAILY,
            knownApps = knownApps,
            dailyGoalMinutes = dailyGoalMinutes,
            reminderIntervalMinutes = reminderIntervalMinutes,
        )
    }

    suspend fun loadWeeklySummary(
        knownApps: List<AppEntry>,
    ): UsageSummary = withContext(Dispatchers.IO) {
        val end = System.currentTimeMillis()
        val start = end - (7L * 24L * 60L * 60L * 1000L)
        loadSummarySince(
            startTimeMs = start,
            endTimeMs = end,
            intervalType = UsageStatsManager.INTERVAL_WEEKLY,
            knownApps = knownApps,
            dailyGoalMinutes = 0,
            reminderIntervalMinutes = 0,
        )
    }

    private fun loadSummarySince(
        startTimeMs: Long,
        endTimeMs: Long,
        intervalType: Int,
        knownApps: List<AppEntry>,
        dailyGoalMinutes: Int,
        reminderIntervalMinutes: Int,
    ): UsageSummary {
        if (!hasUsageAccess()) return UsageSummary()

        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val stats = manager.queryUsageStats(intervalType, startTimeMs, endTimeMs).orEmpty()
        val labelsByPkg = knownApps.associateBy({ it.packageName }, { it.label })

        val records = stats
            .filter { it.totalTimeInForeground > 0L && it.packageName != context.packageName }
            .map {
                UsageRecord(
                    packageName = it.packageName,
                    label = labelsByPkg[it.packageName].orEmpty(),
                    totalForegroundMs = it.totalTimeInForeground,
                    launchCount = 0,
                )
            }

        val rawSummary = NativeCore.aggregateUsage(
            recordsJson = json.encodeToString(records),
            dailyGoalMinutes = dailyGoalMinutes,
            reminderIntervalMinutes = reminderIntervalMinutes,
            maxTopApps = 12,
        )
        return runCatching { json.decodeFromString<UsageSummary>(rawSummary) }
            .getOrDefault(UsageSummary())
    }
}
