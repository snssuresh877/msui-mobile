package dev.msui.mobile.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.content.pm.ShortcutInfo
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.msui.mobile.MsuiApplication
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.AppFolder
import dev.msui.mobile.core.AppSection
import dev.msui.mobile.core.ConfigValidationResult
import dev.msui.mobile.core.FocusEvaluation
import dev.msui.mobile.core.FocusSession
import dev.msui.mobile.core.GestureAction
import dev.msui.mobile.core.IndexEntry
import dev.msui.mobile.core.LauncherBackupSnapshot
import dev.msui.mobile.core.LauncherConfig
import dev.msui.mobile.core.NativeCore
import dev.msui.mobile.core.SearchResult
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.core.ThemeMode
import dev.msui.mobile.core.UsageSummary
import dev.msui.mobile.data.IconPackInfo
import dev.msui.mobile.data.LauncherPersistedState
import dev.msui.mobile.system.MediaPlaybackSnapshot
import dev.msui.mobile.system.MediaSessionTracker
import dev.msui.mobile.system.MsuiNotificationListener
import dev.msui.mobile.system.PackageNotificationSummary
import dev.msui.mobile.system.SystemActions
import dev.msui.mobile.ui.theme.presetThemeConfig
import dev.msui.mobile.wellbeing.WellbeingController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class LauncherScreen {
    HOME,
    DRAWER,
    SETTINGS,
    WELLBEING,
}

data class LauncherUiState(
    val screen: LauncherScreen = LauncherScreen.HOME,
    val persisted: LauncherPersistedState = LauncherPersistedState(),
    val allApps: List<AppEntry> = emptyList(),
    val favouriteApps: List<AppEntry> = emptyList(),
    val drawerApps: List<AppEntry> = emptyList(),
    val drawerSections: List<AppSection> = emptyList(),
    val recentApps: List<AppEntry> = emptyList(),
    val alphabetIndex: List<IndexEntry> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    val mathResult: String = "",
    val drawerScrollTarget: Int? = null,
    val showHiddenInDrawer: Boolean = false,
    val autoFocusSearch: Boolean = false,
    val availableIconPacks: List<IconPackInfo> = emptyList(),
    val notifications: Map<String, PackageNotificationSummary> = emptyMap(),
    val media: MediaPlaybackSnapshot? = null,
    val expandedFolderId: String? = null,
    val isNotificationAccessEnabled: Boolean = false,
    val clockText: String = "",
    val dateText: String = "",
    val greetingText: String = "",
    val clockOffsetXDp: Float = 0f,
    val clockOffsetYDp: Float = 0f,
    val focusEvaluation: FocusEvaluation = FocusEvaluation(),
    val hasUsageAccess: Boolean = false,
    val dailyUsage: UsageSummary = UsageSummary(),
    val weeklyUsage: UsageSummary = UsageSummary(),
    val isScreenLockAdminActive: Boolean = false,
    val pendingConfigValidation: ConfigValidationResult? = null,
    val pendingBackupSnapshot: LauncherBackupSnapshot? = null,
    val statusMessage: String? = null,
    val rustCoreVersion: String = "",
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MsuiApplication
    private val appRepo = app.appRepository
    private val settingsRepo = app.settingsRepository
    private val usageRepo = app.usageRepository
    private val launcherRepo = app.launcherRepository

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        val coreVersion = runCatching { NativeCore.version() }.getOrDefault("unavailable")
        _uiState.update {
            it.copy(
                rustCoreVersion = coreVersion,
                hasUsageAccess = usageRepo.hasUsageAccess(),
                isScreenLockAdminActive = SystemActions.isScreenLockAdminActive(app),
                isNotificationAccessEnabled = SystemActions.isNotificationListenerEnabled(app),
            )
        }
        refreshClock()

        appRepo.onPackagesChanged = {
            refreshInstalledApps()
        }

        viewModelScope.launch {
            MsuiNotificationListener.notifications.collect { map ->
                _uiState.update { it.copy(notifications = map) }
            }
        }

        viewModelScope.launch {
            MediaSessionTracker.media.collect { snapshot ->
                _uiState.update { it.copy(media = snapshot) }
            }
        }

        viewModelScope.launch {
            settingsRepo.state.collect { persisted ->
                _uiState.update { current ->
                    current.copy(persisted = persisted)
                }
                if (_uiState.value.allApps.isEmpty()) {
                    refreshInstalledApps()
                } else {
                    recomputeDerivedLists()
                }
                refreshClock()
            }
        }
    }

    fun onStart() {
        appRepo.registerPackageReceiver()
        refreshClock()
        _uiState.update {
            it.copy(
                hasUsageAccess = usageRepo.hasUsageAccess(),
                isScreenLockAdminActive = SystemActions.isScreenLockAdminActive(app),
                isNotificationAccessEnabled = SystemActions.isNotificationListenerEnabled(app),
            )
        }
        recomputeDerivedLists()
    }

    fun onStop() {
        appRepo.unregisterPackageReceiver()
    }

    fun refreshClock(nowMs: Long = System.currentTimeMillis()) {
        val config = _uiState.value.persisted.config
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val timePattern = if (config.home.use24HourClock) "HH:mm" else "h:mm a"
        val datePattern = "EEEE, d MMMM"
        val clockStr = SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMs))
        val dateStr = SimpleDateFormat(datePattern, Locale.getDefault()).format(Date(nowMs))
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val greeting = runCatching { NativeCore.formatGreeting(hour, config.userName) }
            .getOrDefault("")
        val focusEval = WellbeingController.evaluateNow(
            config = config.focus,
            manualSession = _uiState.value.persisted.manualFocusSession,
            nowMs = nowMs,
        )

        // Subtle deterministic OLED burn-in drift (max ±2dp, zero extra timers)
        val shiftX = if (config.home.oledBurninShift) ((minute % 5) - 2).toFloat() else 0f
        val shiftY = if (config.home.oledBurninShift) (((minute / 5) % 5) - 2).toFloat() else 0f

        _uiState.update {
            it.copy(
                clockText = clockStr,
                dateText = dateStr,
                greetingText = greeting,
                clockOffsetXDp = shiftX,
                clockOffsetYDp = shiftY,
                focusEvaluation = focusEval,
            )
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val persisted = _uiState.value.persisted
            val discovered = appRepo.refreshCatalog(
                launchCounts = persisted.launchCounts,
                lastUsedTimestamps = persisted.lastUsedMs,
            )
            _uiState.update { it.copy(allApps = discovered) }
            recomputeDerivedLists()
        }
    }

    private fun recomputeDerivedLists() {
        viewModelScope.launch(Dispatchers.Default) {
            val state = _uiState.value
            val persisted = state.persisted
            val config = persisted.config
            val appsWithUsage = state.allApps.map { entry ->
                entry.copy(
                    launchCount = persisted.launchCounts[entry.packageName] ?: entry.launchCount,
                    lastUsedMs = persisted.lastUsedMs[entry.packageName] ?: entry.lastUsedMs,
                )
            }

            val focusHidden = if (state.focusEvaluation.shouldHideDistracting) {
                config.focus.distractingPackages.toSet()
            } else {
                emptySet()
            }

            val favs = launcherRepo.resolveFavourites(
                apps = appsWithUsage,
                favourites = persisted.favourites,
                hiddenPackages = persisted.hiddenPackages + focusHidden,
                labelOverrides = persisted.labelOverrides,
            ).take(config.home.maxFavourites)

            val drawer = launcherRepo.filterAndSort(
                apps = appsWithUsage,
                hiddenPackages = persisted.hiddenPackages,
                focusHiddenPackages = focusHidden,
                labelOverrides = persisted.labelOverrides,
                includeHidden = state.showHiddenInDrawer,
                sort = config.apps.sort,
            )

            val index = launcherRepo.buildAlphabeticalIndex(drawer)
            val sections = if (config.apps.sort == SortMode.ALPHABETICAL && config.apps.showSectionHeaders) {
                launcherRepo.groupByInitial(drawer)
            } else {
                emptyList()
            }

            val recent = appsWithUsage
                .filter { it.enabled && it.lastUsedMs > 0L && it.packageName !in persisted.hiddenPackages }
                .sortedByDescending { it.lastUsedMs }
                .take(4)
                .map { entry ->
                    val override = persisted.labelOverrides[entry.packageName]?.trim()
                    if (!override.isNullOrEmpty()) entry.copy(label = override) else entry
                }

            val query = state.searchQuery
            val searchResults = if (query.isNotBlank()) {
                launcherRepo.search(
                    apps = appsWithUsage,
                    query = query,
                    favourites = persisted.favourites,
                    hiddenPackages = persisted.hiddenPackages,
                    labelOverrides = persisted.labelOverrides,
                    includeHidden = state.showHiddenInDrawer,
                )
            } else {
                emptyList()
            }

            _uiState.update {
                it.copy(
                    favouriteApps = favs,
                    drawerApps = drawer,
                    drawerSections = sections,
                    alphabetIndex = index,
                    recentApps = recent,
                    searchResults = searchResults,
                )
            }

            if (
                config.apps.autoLaunchSingleMatch &&
                state.screen == LauncherScreen.DRAWER &&
                query.trim().length >= 2 &&
                state.mathResult.isEmpty() &&
                searchResults.size == 1
            ) {
                val solo = searchResults.first().app
                viewModelScope.launch(Dispatchers.Main) {
                    launchApp(solo)
                }
            }
        }
    }

    fun navigateTo(
        screen: LauncherScreen,
        focusSearch: Boolean = false,
        drawerScrollTarget: Int? = null,
    ) {
        _uiState.update {
            it.copy(
                screen = screen,
                autoFocusSearch = focusSearch,
                drawerScrollTarget = if (screen == LauncherScreen.DRAWER) drawerScrollTarget else null,
                searchQuery = if (screen == LauncherScreen.HOME) "" else it.searchQuery,
                mathResult = if (screen == LauncherScreen.HOME) "" else it.mathResult,
            )
        }
        if (screen == LauncherScreen.WELLBEING) {
            refreshUsageStats()
        }
        if (screen == LauncherScreen.SETTINGS) {
            refreshIconPacks()
        }
        if (screen == LauncherScreen.DRAWER && _uiState.value.searchQuery.isNotBlank()) {
            recomputeDerivedLists()
        }
    }

    /**
     * Used by the persistent root A–Z wave rail so dragging directly from Home
     * smoothly switches to the Drawer without interrupting the touch stream.
     */
    fun scrubToDrawerIndex(appIndex: Int) {
        _uiState.update { current ->
            if (current.screen != LauncherScreen.DRAWER) {
                current.copy(
                    screen = LauncherScreen.DRAWER,
                    autoFocusSearch = false,
                    searchQuery = "",
                    mathResult = "",
                    drawerScrollTarget = appIndex,
                )
            } else {
                current.copy(drawerScrollTarget = appIndex)
            }
        }
    }

    fun consumeDrawerScrollTarget() {
        _uiState.update { it.copy(drawerScrollTarget = null) }
    }

    fun refreshIconPacks() {
        viewModelScope.launch(Dispatchers.IO) {
            val packs = appRepo.discoverIconPacks()
            _uiState.update { it.copy(availableIconPacks = packs) }
        }
    }

    fun onBackPressed(): Boolean {
        return if (_uiState.value.screen != LauncherScreen.HOME) {
            navigateTo(LauncherScreen.HOME)
            true
        } else {
            false
        }
    }

    fun executeGesture(action: GestureAction, context: Context) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> navigateTo(LauncherScreen.DRAWER, focusSearch = false)
            GestureAction.OPEN_SEARCH -> navigateTo(LauncherScreen.DRAWER, focusSearch = true)
            GestureAction.OPEN_WELLBEING -> navigateTo(LauncherScreen.WELLBEING)
            GestureAction.OPEN_SETTINGS -> navigateTo(LauncherScreen.SETTINGS)
            GestureAction.EXPAND_NOTIFICATIONS -> {
                if (!SystemActions.expandNotificationShade(context)) {
                    showStatus("Notification shade gesture is restricted on this Android build.")
                }
            }
            GestureAction.LOCK_SCREEN -> {
                if (!SystemActions.lockScreenIfAuthorized(context)) {
                    showStatus("Enable screen-lock admin in Settings to use double-tap lock.")
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        val math = runCatching { NativeCore.evaluateMath(query) }.getOrDefault("")
        _uiState.update { it.copy(searchQuery = query, mathResult = math) }
        recomputeDerivedLists()
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "", searchResults = emptyList(), mathResult = "") }
    }

    fun searchWeb(query: String) {
        if (!appRepo.searchWeb(query)) {
            showStatus("No browser or search app available.")
        } else {
            submitSearchHistory(query)
        }
    }

    fun submitSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val updated = launcherRepo.recordRecentSearch(
                history = _uiState.value.persisted.recentSearches,
                query = trimmed,
            )
            settingsRepo.saveRecentSearches(updated)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { settingsRepo.saveRecentSearches(emptyList()) }
    }

    fun launchApp(entry: AppEntry) {
        val launched = appRepo.launchApp(entry)
        if (!launched) {
            showStatus("Unable to launch ${entry.label}.")
            return
        }
        val query = _uiState.value.searchQuery
        viewModelScope.launch {
            settingsRepo.recordAppLaunch(entry.packageName, System.currentTimeMillis())
            if (query.isNotBlank()) {
                val updated = launcherRepo.recordRecentSearch(
                    history = _uiState.value.persisted.recentSearches,
                    query = query,
                )
                settingsRepo.saveRecentSearches(updated)
            }
        }
        _uiState.update { it.copy(searchQuery = "", mathResult = "", screen = LauncherScreen.HOME) }
    }

    fun toggleFavourite(packageName: String) {
        viewModelScope.launch {
            val current = _uiState.value.persisted.favourites.toMutableList()
            if (packageName in current) {
                current.remove(packageName)
                showStatus("Removed from favourites")
            } else {
                current.add(packageName)
                showStatus("Added to favourites")
            }
            settingsRepo.saveFavourites(current)
        }
    }

    fun toggleFolderExpanded(folderId: String) {
        _uiState.update {
            it.copy(expandedFolderId = if (it.expandedFolderId == folderId) null else folderId)
        }
    }

    fun createFolder(name: String, initialPackage: String? = null) {
        val trimmed = name.trim().take(24)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val current = _uiState.value.persisted.folders.toMutableList()
            val id = "f_${System.currentTimeMillis()}"
            val packages = if (initialPackage != null) listOf(initialPackage) else emptyList()
            current.add(AppFolder(id = id, name = trimmed, packages = packages))
            settingsRepo.saveFolders(current)
            showStatus("Created folder \"$trimmed\"")
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.persisted.folders.filterNot { it.id == folderId }
            settingsRepo.saveFolders(updated)
            _uiState.update {
                if (it.expandedFolderId == folderId) it.copy(expandedFolderId = null) else it
            }
            showStatus("Folder removed")
        }
    }

    fun togglePackageInFolder(folderId: String, packageName: String) {
        viewModelScope.launch {
            val updated = _uiState.value.persisted.folders.map { folder ->
                if (folder.id != folderId) {
                    folder
                } else {
                    val list = folder.packages.toMutableList()
                    if (packageName in list) list.remove(packageName) else list.add(packageName)
                    folder.copy(packages = list)
                }
            }
            settingsRepo.saveFolders(updated)
        }
    }

    fun moveFavourite(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val updated = launcherRepo.moveFavourite(
                _uiState.value.persisted.favourites,
                fromIndex,
                toIndex,
            )
            settingsRepo.saveFavourites(updated)
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            val current = _uiState.value.persisted.hiddenPackages.toMutableSet()
            if (packageName in current) {
                current.remove(packageName)
                showStatus("App shown in MSUI drawer")
            } else {
                current.add(packageName)
                showStatus("Hidden from MSUI only (not Android)")
            }
            settingsRepo.saveHiddenPackages(current)
        }
    }

    fun toggleShowHiddenInDrawer() {
        _uiState.update { it.copy(showHiddenInDrawer = !it.showHiddenInDrawer) }
        recomputeDerivedLists()
    }

    fun renameApp(packageName: String, newLabel: String) {
        viewModelScope.launch {
            val current = _uiState.value.persisted.labelOverrides.toMutableMap()
            val trimmed = newLabel.trim()
            if (trimmed.isEmpty()) {
                current.remove(packageName)
                showStatus("Restored original label")
            } else {
                current[packageName] = trimmed
                showStatus("Renamed to $trimmed")
            }
            settingsRepo.saveLabelOverrides(current)
        }
    }

    fun getAppIconBitmap(entry: AppEntry): ImageBitmap? {
        val appsCfg = _uiState.value.persisted.config.apps
        return appRepo.getIconBitmap(
            entry = entry,
            iconPackPackage = appsCfg.iconPackPackage,
            shape = appsCfg.iconShape,
        )
    }

    fun getAppShortcuts(entry: AppEntry): List<ShortcutInfo> = appRepo.getAppShortcuts(entry)

    fun launchShortcut(entry: AppEntry, shortcut: ShortcutInfo) {
        if (!appRepo.launchShortcut(entry, shortcut)) {
            showStatus("Unable to open shortcut.")
        } else {
            _uiState.update { it.copy(searchQuery = "", mathResult = "", screen = LauncherScreen.HOME) }
        }
    }

    fun isUserInstalled(packageName: String): Boolean = appRepo.isUserInstalled(packageName)

    fun updateConfig(transform: (LauncherConfig) -> LauncherConfig) {
        viewModelScope.launch {
            val updated = transform(_uiState.value.persisted.config)
            settingsRepo.saveConfig(updated)
        }
    }

    fun applyThemePreset(mode: ThemeMode) {
        updateConfig { cfg ->
            cfg.copy(theme = presetThemeConfig(mode, cfg.theme.accent))
        }
    }

    /**
     * Validates either a full `LauncherBackupSnapshot` JSON (config + favourites + hidden +
     * renames) or a plain `LauncherConfig` JSON via Rust before presenting confirmation.
     */
    fun validateConfigImport(rawJson: String) {
        val fullBackup = runCatching {
            settingsRepo.json.decodeFromString<LauncherBackupSnapshot>(rawJson)
        }.getOrNull()?.takeIf { rawJson.contains("\"backup_version\"") }

        if (fullBackup != null) {
            val configJson = settingsRepo.json.encodeToString(LauncherConfig.serializer(), fullBackup.config)
            val result = settingsRepo.validateConfigJson(configJson)
            _uiState.update {
                it.copy(
                    pendingConfigValidation = result,
                    pendingBackupSnapshot = if (result.valid) fullBackup else null,
                )
            }
        } else {
            val result = settingsRepo.validateConfigJson(rawJson)
            _uiState.update {
                it.copy(
                    pendingConfigValidation = result,
                    pendingBackupSnapshot = null,
                )
            }
        }
    }

    fun confirmPendingConfigImport() {
        val backup = _uiState.value.pendingBackupSnapshot
        val normalized = _uiState.value.pendingConfigValidation
            ?.takeIf { it.valid }
            ?.normalizedJson
            ?: return
        viewModelScope.launch {
            if (backup != null) {
                val validatedConfig = settingsRepo.json.decodeFromString<LauncherConfig>(normalized)
                settingsRepo.restoreFullBackup(backup.copy(config = validatedConfig))
                _uiState.update {
                    it.copy(
                        pendingConfigValidation = null,
                        pendingBackupSnapshot = null,
                        statusMessage = "Full backup restored.",
                    )
                }
            } else {
                settingsRepo.importValidatedConfig(normalized)
                _uiState.update {
                    it.copy(
                        pendingConfigValidation = null,
                        pendingBackupSnapshot = null,
                        statusMessage = "Configuration imported.",
                    )
                }
            }
        }
    }

    fun dismissPendingConfigImport() {
        _uiState.update {
            it.copy(pendingConfigValidation = null, pendingBackupSnapshot = null)
        }
    }

    suspend fun exportConfigJson(): String = settingsRepo.exportConfigJson()

    fun saveBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val payload = settingsRepo.exportFullBackupJson()
            val ok = settingsRepo.writeTextToUri(uri, payload)
            showStatus(if (ok) "Backup saved." else "Failed to write backup file.")
        }
    }

    fun loadBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = settingsRepo.readTextFromUri(uri)
            if (text.isNullOrBlank()) {
                showStatus("Could not read selected file.")
            } else {
                validateConfigImport(text)
            }
        }
    }

    fun resetConfigToDefaults() {
        viewModelScope.launch {
            settingsRepo.resetConfigToDefaults()
            showStatus("Settings reset to defaults.")
        }
    }

    fun refreshUsageStats() {
        val hasAccess = usageRepo.hasUsageAccess()
        _uiState.update { it.copy(hasUsageAccess = hasAccess) }
        if (!hasAccess || !_uiState.value.persisted.config.focus.enabled) return

        viewModelScope.launch {
            val state = _uiState.value
            val daily = usageRepo.loadDailySummary(
                knownApps = state.allApps,
                dailyGoalMinutes = state.persisted.config.focus.dailyGoalMinutes,
                reminderIntervalMinutes = state.persisted.config.focus.reminderIntervalMinutes,
            )
            val weekly = usageRepo.loadWeeklySummary(state.allApps)
            _uiState.update { it.copy(dailyUsage = daily, weeklyUsage = weekly) }
        }
    }

    fun startFocusSession(durationMinutes: Int, label: String = "Focus session") {
        val now = System.currentTimeMillis()
        val session = FocusSession(
            active = true,
            startedAtMs = now,
            endsAtMs = now + (durationMinutes * 60_000L),
            label = label,
        )
        viewModelScope.launch {
            settingsRepo.saveFocusSession(session)
            showStatus("Focus started for ${durationMinutes}m")
        }
    }

    fun stopFocusSession() {
        viewModelScope.launch {
            settingsRepo.saveFocusSession(null)
            showStatus("Focus session ended")
        }
    }

    fun toggleDistractingPackage(packageName: String) {
        updateConfig { cfg ->
            val updated = cfg.focus.distractingPackages.toMutableList()
            if (packageName in updated) updated.remove(packageName) else updated.add(packageName)
            cfg.copy(focus = cfg.focus.copy(distractingPackages = updated))
        }
    }

    fun showStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
