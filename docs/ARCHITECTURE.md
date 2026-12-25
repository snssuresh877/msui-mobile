# Architecture — MSUI Mobile

## Strict Responsibility Boundary

| Layer | Owns | Must Never Do |
|---|---|---|
| **Kotlin / Android** (`android/`) | Activity lifecycle, HOME role registration, `PackageManager` discovery & launching, `BroadcastReceiver` package events, `UsageStatsManager` reads, DataStore persistence, gestures, Compose AMOLED UI, TalkBack semantics, optional `force-lock` Device Admin | Duplicate ranking, fuzzy search, config validation, or focus scheduling math |
| **Rust Core** (`crates/msui-mobile-core`) | Text normalization, fuzzy/acronym search & ranking, sorting, alphabetical indexing, favourite ordering, JSON config parsing/validation/merging, usage aggregation, focus session & overnight schedule evaluation, greeting formatting | Call Android framework APIs, perform I/O, spawn background threads, or depend on JNI |
| **Rust JNI Bridge** (`crates/msui-mobile-jni`) | Thin `cdylib` (`libmsui_mobile_jni.so`) converting `JString` JSON payloads to/from `msui-mobile-core` using `jni 0.22.4` with `EnvUnowned::with_env` panic containment | Contain business logic or Android framework calls |

## JNI Contract (`dev.msui.mobile.core.NativeCore`)

Every `@JvmStatic external fun` maps 1:1 to `Java_dev_msui_mobile_core_NativeCore_<method>` in `crates/msui-mobile-jni/src/lib.rs`:

- `version() -> String`
- `normalizeText(input) -> String`
- `searchApps(appsJson, query, favouritesJson, hiddenJson, overridesJson, includeHidden, maxResults) -> String`
- `filterAndSortApps(appsJson, optionsJson) -> String`
- `buildAlphabeticalIndex(appsJson) -> String`
- `resolveFavourites(appsJson, favouritesJson, hiddenJson, overridesJson) -> String`
- `moveFavourite(favouritesJson, fromIndex, toIndex) -> String`
- `validateConfig(configJson) -> String`
- `mergeConfigPatch(baseJson, patchJson) -> String`
- `defaultConfigJson() -> String`
- `aggregateUsage(recordsJson, dailyGoalMinutes, reminderIntervalMinutes, maxTopApps) -> String`
- `evaluateFocusState(focusEnabled, hideDistracting, manualSessionJson, schedulesJson, nowMs, dayOfWeek, minuteOfDay) -> String`
- `formatGreeting(hour, userName) -> String`
- `recordRecentSearch(historyJson, query, maxItems) -> String`

ProGuard preserves `NativeCore` native methods and `kotlinx.serialization` serializers.

## Samsung One UI 8 / Android 16 Notes

1. **HOME role**: Declares `ACTION_MAIN` + `CATEGORY_HOME` + `CATEGORY_DEFAULT` with `launchMode="singleTask"`, `clearTaskOnLaunch="true"`, `stateNotNeeded="true"`, `excludeFromRecents="true"`, and `enableOnBackInvokedCallback="true"`.
2. **Notification shade gesture**: Uses `StatusBarManager.expandNotificationsPanel()` inside a safe `runCatching` block. If restricted on a specific One UI build, the launcher reports it honestly and lets the user rebind swipe-down.
3. **Double-tap lock**: Uses an opt-in `DeviceAdminReceiver` requesting only `<force-lock />`. No `AccessibilityService` is registered.
4. **Package visibility**: Declares `QUERY_ALL_PACKAGES` strictly because an Android Home launcher must discover installed launchable applications.
5. **Icons**: Off by default (`show_icons: false`). Drawables are loaded lazily and cached in memory only when enabled.

## Extensibility (Phase 6 Hooks)

`widgets/LauncherExtension.kt` defines minimal interfaces for `CustomSearchProvider`, `GestureModule`, and `HomeWidgetSlot` without coupling them into the default text-only home screen.
