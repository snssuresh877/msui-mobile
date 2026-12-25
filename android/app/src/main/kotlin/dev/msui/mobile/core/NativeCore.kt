package dev.msui.mobile.core

/**
 * Small, documented JNI boundary to the Rust core library (`libmsui_mobile_jni.so`).
 *
 * Every method name and signature matches an exported `Java_dev_msui_mobile_core_NativeCore_*`
 * symbol in `crates/msui-mobile-jni/src/lib.rs`.
 */
object NativeCore {
    init {
        System.loadLibrary("msui_mobile_jni")
    }

    @JvmStatic external fun version(): String

    @JvmStatic external fun normalizeText(input: String): String

    @JvmStatic external fun searchApps(
        appsJson: String,
        query: String,
        favouritesJson: String,
        hiddenJson: String,
        overridesJson: String,
        includeHidden: Boolean,
        maxResults: Int,
    ): String

    @JvmStatic external fun filterAndSortApps(
        appsJson: String,
        optionsJson: String,
    ): String

    @JvmStatic external fun buildAlphabeticalIndex(appsJson: String): String

    @JvmStatic external fun groupByInitial(appsJson: String): String

    @JvmStatic external fun resolveFavourites(
        appsJson: String,
        favouritesJson: String,
        hiddenJson: String,
        overridesJson: String,
    ): String

    @JvmStatic external fun moveFavourite(
        favouritesJson: String,
        fromIndex: Int,
        toIndex: Int,
    ): String

    @JvmStatic external fun validateConfig(configJson: String): String

    @JvmStatic external fun mergeConfigPatch(
        baseJson: String,
        patchJson: String,
    ): String

    @JvmStatic external fun defaultConfigJson(): String

    @JvmStatic external fun aggregateUsage(
        recordsJson: String,
        dailyGoalMinutes: Int,
        reminderIntervalMinutes: Int,
        maxTopApps: Int,
    ): String

    @JvmStatic external fun evaluateFocusState(
        focusEnabled: Boolean,
        hideDistracting: Boolean,
        manualSessionJson: String,
        schedulesJson: String,
        nowMs: Long,
        dayOfWeek: Int,
        minuteOfDay: Int,
    ): String

    @JvmStatic external fun formatGreeting(
        hour: Int,
        userName: String,
    ): String

    @JvmStatic external fun recordRecentSearch(
        historyJson: String,
        query: String,
        maxItems: Int,
    ): String

    @JvmStatic external fun evaluateMath(expression: String): String
}
