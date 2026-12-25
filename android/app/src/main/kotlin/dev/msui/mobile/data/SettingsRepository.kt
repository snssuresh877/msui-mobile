package dev.msui.mobile.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.msui.mobile.core.AppFolder
import dev.msui.mobile.core.ConfigValidationResult
import dev.msui.mobile.core.FocusSession
import dev.msui.mobile.core.LauncherBackupSnapshot
import dev.msui.mobile.core.LauncherConfig
import dev.msui.mobile.core.NativeCore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.msuiDataStore: DataStore<Preferences> by preferencesDataStore(name = "msui_settings")

data class LauncherPersistedState(
    val config: LauncherConfig = LauncherConfig(),
    val favourites: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val labelOverrides: Map<String, String> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
    val lastUsedMs: Map<String, Long> = emptyMap(),
    val folders: List<AppFolder> = emptyList(),
    val manualFocusSession: FocusSession? = null,
)

/**
 * Local-only DataStore persistence for MSUI Mobile.
 * All imported configuration JSON is validated by Rust before writing.
 */
class SettingsRepository(private val context: Context) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        val CONFIG_JSON = stringPreferencesKey("config_json")
        val FAVOURITES = stringPreferencesKey("favourites_json")
        val HIDDEN = stringPreferencesKey("hidden_json")
        val OVERRIDES = stringPreferencesKey("overrides_json")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")
        val LAUNCH_COUNTS = stringPreferencesKey("launch_counts_json")
        val LAST_USED = stringPreferencesKey("last_used_json")
        val FOLDERS = stringPreferencesKey("folders_json")
        val FOCUS_SESSION = stringPreferencesKey("focus_session_json")
    }

    val state: Flow<LauncherPersistedState> = context.msuiDataStore.data.map { prefs ->
        val config = prefs[Keys.CONFIG_JSON]
            ?.let { runCatching { json.decodeFromString<LauncherConfig>(it) }.getOrNull() }
            ?: LauncherConfig()
        val favourites = prefs[Keys.FAVOURITES]
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            ?: emptyList()
        val hidden = prefs[Keys.HIDDEN]
            ?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull() }
            ?: emptySet()
        val overrides = prefs[Keys.OVERRIDES]
            ?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }
            ?: emptyMap()
        val recentSearches = prefs[Keys.RECENT_SEARCHES]
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            ?: emptyList()
        val launchCounts = prefs[Keys.LAUNCH_COUNTS]
            ?.let { runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull() }
            ?: emptyMap()
        val lastUsed = prefs[Keys.LAST_USED]
            ?.let { runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull() }
            ?: emptyMap()
        val folders = prefs[Keys.FOLDERS]
            ?.let { runCatching { json.decodeFromString<List<AppFolder>>(it) }.getOrNull() }
            ?: emptyList()
        val focusSession = prefs[Keys.FOCUS_SESSION]
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<FocusSession>(it) }.getOrNull() }

        LauncherPersistedState(
            config = config,
            favourites = favourites,
            hiddenPackages = hidden,
            labelOverrides = overrides,
            recentSearches = recentSearches,
            launchCounts = launchCounts,
            lastUsedMs = lastUsed,
            folders = folders,
            manualFocusSession = focusSession,
        )
    }

    suspend fun saveConfig(config: LauncherConfig) {
        val raw = json.encodeToString(config)
        context.msuiDataStore.edit { it[Keys.CONFIG_JSON] = raw }
    }

    fun validateConfigJson(rawJson: String): ConfigValidationResult {
        val resultJson = NativeCore.validateConfig(rawJson)
        return runCatching { json.decodeFromString<ConfigValidationResult>(resultJson) }
            .getOrElse {
                ConfigValidationResult(
                    valid = false,
                    errors = listOf("Failed to parse validator response: ${it.message}"),
                )
            }
    }

    suspend fun importValidatedConfig(normalizedJson: String) {
        val parsed = json.decodeFromString<LauncherConfig>(normalizedJson)
        saveConfig(parsed)
    }

    suspend fun exportConfigJson(): String {
        val current = state.first().config
        return json.encodeToString(current)
    }

    suspend fun exportFullBackupJson(): String {
        val current = state.first()
        val snapshot = LauncherBackupSnapshot(
            backupVersion = 1,
            config = current.config,
            favourites = current.favourites,
            hiddenPackages = current.hiddenPackages,
            labelOverrides = current.labelOverrides,
            recentSearches = current.recentSearches,
            folders = current.folders,
        )
        return json.encodeToString(snapshot)
    }

    suspend fun restoreFullBackup(snapshot: LauncherBackupSnapshot) {
        saveConfig(snapshot.config)
        saveFavourites(snapshot.favourites)
        saveHiddenPackages(snapshot.hiddenPackages)
        saveLabelOverrides(snapshot.labelOverrides)
        saveRecentSearches(snapshot.recentSearches)
        saveFolders(snapshot.folders)
    }

    suspend fun saveFolders(folders: List<AppFolder>) {
        context.msuiDataStore.edit { it[Keys.FOLDERS] = json.encodeToString(folders) }
    }

    fun writeTextToUri(uri: Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun readTextFromUri(uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
    }

    suspend fun resetConfigToDefaults() {
        val defaultsJson = NativeCore.defaultConfigJson()
        val parsed = runCatching { json.decodeFromString<LauncherConfig>(defaultsJson) }
            .getOrDefault(LauncherConfig())
        saveConfig(parsed)
    }

    suspend fun saveFavourites(favourites: List<String>) {
        context.msuiDataStore.edit { it[Keys.FAVOURITES] = json.encodeToString(favourites) }
    }

    suspend fun saveHiddenPackages(hidden: Set<String>) {
        context.msuiDataStore.edit { it[Keys.HIDDEN] = json.encodeToString(hidden) }
    }

    suspend fun saveLabelOverrides(overrides: Map<String, String>) {
        context.msuiDataStore.edit { it[Keys.OVERRIDES] = json.encodeToString(overrides) }
    }

    suspend fun saveRecentSearches(searches: List<String>) {
        context.msuiDataStore.edit { it[Keys.RECENT_SEARCHES] = json.encodeToString(searches) }
    }

    suspend fun recordAppLaunch(packageName: String, timestampMs: Long) {
        context.msuiDataStore.edit { prefs ->
            val counts = prefs[Keys.LAUNCH_COUNTS]
                ?.let { runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            val times = prefs[Keys.LAST_USED]
                ?.let { runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()

            counts[packageName] = (counts[packageName] ?: 0) + 1
            times[packageName] = timestampMs

            prefs[Keys.LAUNCH_COUNTS] = json.encodeToString(counts)
            prefs[Keys.LAST_USED] = json.encodeToString(times)
        }
    }

    suspend fun saveFocusSession(session: FocusSession?) {
        context.msuiDataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.FOCUS_SESSION)
            } else {
                prefs[Keys.FOCUS_SESSION] = json.encodeToString(session)
            }
        }
    }
}
