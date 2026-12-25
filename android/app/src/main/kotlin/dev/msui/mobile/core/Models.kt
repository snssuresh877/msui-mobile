package dev.msui.mobile.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppEntry(
    @SerialName("package_name") val packageName: String,
    @SerialName("activity_name") val activityName: String = "",
    val label: String,
    @SerialName("last_used_ms") val lastUsedMs: Long = 0L,
    @SerialName("launch_count") val launchCount: Int = 0,
    val enabled: Boolean = true,
    @SerialName("user_serial") val userSerial: Long = 0L,
) {
    val instanceKey: String
        get() {
            val base = if (activityName.isEmpty()) packageName else "$packageName/$activityName"
            return if (userSerial == 0L) base else "$base@$userSerial"
        }
}

@Serializable
enum class SortMode {
    @SerialName("alphabetical") ALPHABETICAL,
    @SerialName("recent") RECENT,
    @SerialName("most_used") MOST_USED,
}

@Serializable
data class AppFilterOptions(
    @SerialName("hidden_packages") val hiddenPackages: Set<String> = emptySet(),
    @SerialName("focus_hidden_packages") val focusHiddenPackages: Set<String> = emptySet(),
    @SerialName("label_overrides") val labelOverrides: Map<String, String> = emptyMap(),
    @SerialName("include_hidden") val includeHidden: Boolean = false,
    @SerialName("include_disabled") val includeDisabled: Boolean = false,
    val sort: SortMode = SortMode.ALPHABETICAL,
)

@Serializable
data class SearchResult(
    val app: AppEntry,
    val score: Long,
    @SerialName("matched_indices") val matchedIndices: List<Int> = emptyList(),
    @SerialName("is_favourite") val isFavourite: Boolean = false,
)

@Serializable
data class IndexEntry(
    val letter: String,
    @SerialName("first_index") val firstIndex: Int,
    val count: Int,
)

@Serializable
data class AppSection(
    val letter: String,
    @SerialName("start_index") val startIndex: Int,
    val apps: List<AppEntry> = emptyList(),
)

@Serializable
enum class ThemeMode {
    @SerialName("amoled") AMOLED,
    @SerialName("dark_grey") DARK_GREY,
    @SerialName("minimal_light") MINIMAL_LIGHT,
}

@Serializable
data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.AMOLED,
    val background: String = "#000000",
    val text: String = "#FFFFFF",
    @SerialName("secondary_text") val secondaryText: String = "#8E8E93",
    val accent: String = "#A78BFA",
    @SerialName("high_contrast") val highContrast: Boolean = false,
)

@Serializable
data class TypographyConfig(
    @SerialName("font_family") val fontFamily: String = "sans",
    @SerialName("base_text_sp") val baseTextSp: Float = 16f,
    @SerialName("favourite_text_sp") val favouriteTextSp: Float = 24f,
    @SerialName("line_spacing") val lineSpacing: Float = 1.25f,
    @SerialName("app_spacing_dp") val appSpacingDp: Float = 14f,
)

@Serializable
enum class HomeLayout {
    @SerialName("text_only") TEXT_ONLY,
    @SerialName("compact") COMPACT,
    @SerialName("centered") CENTERED,
}

@Serializable
data class HomeConfig(
    val layout: HomeLayout = HomeLayout.TEXT_ONLY,
    @SerialName("show_clock") val showClock: Boolean = true,
    @SerialName("show_date") val showDate: Boolean = true,
    @SerialName("show_greeting") val showGreeting: Boolean = true,
    @SerialName("show_search_button") val showSearchButton: Boolean = true,
    @SerialName("show_drawer_hint") val showDrawerHint: Boolean = true,
    @SerialName("use_24_hour_clock") val use24HourClock: Boolean = true,
    @SerialName("max_favourites") val maxFavourites: Int = 12,
    @SerialName("thumb_zone_align") val thumbZoneAlign: Boolean = true,
    @SerialName("show_notification_previews") val showNotificationPreviews: Boolean = true,
    @SerialName("oled_burnin_shift") val oledBurninShift: Boolean = true,
)

@Serializable
enum class IconShape {
    @SerialName("original") ORIGINAL,
    @SerialName("circle") CIRCLE,
    @SerialName("rounded") ROUNDED,
    @SerialName("squircle") SQUIRCLE,
}

@Serializable
data class AppsConfig(
    @SerialName("show_icons") val showIcons: Boolean = false,
    @SerialName("icon_shape") val iconShape: IconShape = IconShape.ORIGINAL,
    @SerialName("icon_pack_package") val iconPackPackage: String = "",
    @SerialName("monochrome_icons") val monochromeIcons: Boolean = false,
    val sort: SortMode = SortMode.ALPHABETICAL,
    @SerialName("show_recent_apps") val showRecentApps: Boolean = true,
    @SerialName("show_recent_searches") val showRecentSearches: Boolean = true,
    @SerialName("show_alphabet_rail") val showAlphabetRail: Boolean = true,
    @SerialName("show_section_headers") val showSectionHeaders: Boolean = true,
    @SerialName("show_favourite_indicator") val showFavouriteIndicator: Boolean = true,
    @SerialName("auto_open_keyboard") val autoOpenKeyboard: Boolean = false,
    @SerialName("auto_launch_single_match") val autoLaunchSingleMatch: Boolean = false,
)

@Serializable
enum class GestureAction {
    @SerialName("none") NONE,
    @SerialName("open_drawer") OPEN_DRAWER,
    @SerialName("open_search") OPEN_SEARCH,
    @SerialName("expand_notifications") EXPAND_NOTIFICATIONS,
    @SerialName("open_wellbeing") OPEN_WELLBEING,
    @SerialName("open_settings") OPEN_SETTINGS,
    @SerialName("lock_screen") LOCK_SCREEN,
}

@Serializable
data class GesturesConfig(
    @SerialName("swipe_up") val swipeUp: GestureAction = GestureAction.OPEN_DRAWER,
    @SerialName("swipe_down") val swipeDown: GestureAction = GestureAction.EXPAND_NOTIFICATIONS,
    @SerialName("swipe_left") val swipeLeft: GestureAction = GestureAction.OPEN_WELLBEING,
    @SerialName("swipe_right") val swipeRight: GestureAction = GestureAction.OPEN_SEARCH,
    @SerialName("double_tap") val doubleTap: GestureAction = GestureAction.LOCK_SCREEN,
)

@Serializable
data class FocusSchedule(
    val name: String,
    val enabled: Boolean = true,
    @SerialName("start_minute_of_day") val startMinuteOfDay: Int,
    @SerialName("end_minute_of_day") val endMinuteOfDay: Int,
    @SerialName("days_mask") val daysMask: Int,
)

@Serializable
data class FocusConfig(
    val enabled: Boolean = false,
    @SerialName("daily_goal_minutes") val dailyGoalMinutes: Int = 120,
    @SerialName("reminder_interval_minutes") val reminderIntervalMinutes: Int = 30,
    @SerialName("hide_distracting_apps") val hideDistractingApps: Boolean = true,
    @SerialName("distracting_packages") val distractingPackages: List<String> = emptyList(),
    val schedules: List<FocusSchedule> = emptyList(),
)

@Serializable
data class LauncherConfig(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    val theme: ThemeConfig = ThemeConfig(),
    val typography: TypographyConfig = TypographyConfig(),
    val home: HomeConfig = HomeConfig(),
    val apps: AppsConfig = AppsConfig(),
    val gestures: GesturesConfig = GesturesConfig(),
    val focus: FocusConfig = FocusConfig(),
    @SerialName("user_name") val userName: String = "",
    @SerialName("reduced_motion") val reducedMotion: Boolean = false,
)

@Serializable
data class ConfigValidationResult(
    val valid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    @SerialName("normalized_json") val normalizedJson: String? = null,
)

@Serializable
data class UsageRecord(
    @SerialName("package_name") val packageName: String,
    val label: String = "",
    @SerialName("total_foreground_ms") val totalForegroundMs: Long,
    @SerialName("launch_count") val launchCount: Int = 0,
)

@Serializable
data class AppUsageRow(
    @SerialName("package_name") val packageName: String,
    val label: String,
    @SerialName("total_foreground_ms") val totalForegroundMs: Long,
    @SerialName("launch_count") val launchCount: Int,
    @SerialName("share_percent") val sharePercent: Int,
)

@Serializable
data class DailyUsageGoal(
    @SerialName("goal_minutes") val goalMinutes: Int,
    @SerialName("used_minutes") val usedMinutes: Int,
    @SerialName("remaining_minutes") val remainingMinutes: Int,
    val exceeded: Boolean,
    @SerialName("progress_percent") val progressPercent: Int,
)

@Serializable
data class UsageSummary(
    @SerialName("total_foreground_ms") val totalForegroundMs: Long = 0L,
    @SerialName("total_minutes") val totalMinutes: Int = 0,
    @SerialName("top_apps") val topApps: List<AppUsageRow> = emptyList(),
    val goal: DailyUsageGoal? = null,
    @SerialName("reminder_due") val reminderDue: Boolean = false,
)

@Serializable
data class FocusSession(
    val active: Boolean = false,
    @SerialName("started_at_ms") val startedAtMs: Long = 0L,
    @SerialName("ends_at_ms") val endsAtMs: Long = 0L,
    val label: String = "",
)

@Serializable
data class FocusEvaluation(
    @SerialName("in_focus") val inFocus: Boolean = false,
    val reason: String = "",
    @SerialName("remaining_seconds") val remainingSeconds: Long = 0L,
    @SerialName("should_hide_distracting") val shouldHideDistracting: Boolean = false,
)

@Serializable
data class AppFolder(
    val id: String,
    val name: String,
    val packages: List<String> = emptyList(),
)

@Serializable
data class LauncherBackupSnapshot(
    @SerialName("backup_version") val backupVersion: Int = 1,
    val config: LauncherConfig = LauncherConfig(),
    val favourites: List<String> = emptyList(),
    @SerialName("hidden_packages") val hiddenPackages: Set<String> = emptySet(),
    @SerialName("label_overrides") val labelOverrides: Map<String, String> = emptyMap(),
    @SerialName("recent_searches") val recentSearches: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
)
