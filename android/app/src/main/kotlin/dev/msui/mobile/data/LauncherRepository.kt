package dev.msui.mobile.data

import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.AppFilterOptions
import dev.msui.mobile.core.AppSection
import dev.msui.mobile.core.IndexEntry
import dev.msui.mobile.core.NativeCore
import dev.msui.mobile.core.SearchResult
import dev.msui.mobile.core.SortMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Coordinates [AppRepository], [SettingsRepository], and the pure-Rust [NativeCore]
 * engine for filtering, indexing, search ranking, and favourite ordering.
 */
class LauncherRepository(
    val appRepository: AppRepository,
    val settingsRepository: SettingsRepository,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun filterAndSort(
        apps: List<AppEntry>,
        hiddenPackages: Set<String>,
        focusHiddenPackages: Set<String>,
        labelOverrides: Map<String, String>,
        includeHidden: Boolean,
        sort: SortMode,
    ): List<AppEntry> {
        val options = AppFilterOptions(
            hiddenPackages = hiddenPackages,
            focusHiddenPackages = focusHiddenPackages,
            labelOverrides = labelOverrides,
            includeHidden = includeHidden,
            includeDisabled = false,
            sort = sort,
        )
        val resultJson = NativeCore.filterAndSortApps(
            appsJson = json.encodeToString(apps),
            optionsJson = json.encodeToString(options),
        )
        return runCatching { json.decodeFromString<List<AppEntry>>(resultJson) }
            .getOrDefault(emptyList())
    }

    fun buildAlphabeticalIndex(sortedApps: List<AppEntry>): List<IndexEntry> {
        val resultJson = NativeCore.buildAlphabeticalIndex(json.encodeToString(sortedApps))
        return runCatching { json.decodeFromString<List<IndexEntry>>(resultJson) }
            .getOrDefault(emptyList())
    }

    fun groupByInitial(sortedApps: List<AppEntry>): List<AppSection> {
        val resultJson = NativeCore.groupByInitial(json.encodeToString(sortedApps))
        return runCatching { json.decodeFromString<List<AppSection>>(resultJson) }
            .getOrDefault(emptyList())
    }

    fun resolveFavourites(
        apps: List<AppEntry>,
        favourites: List<String>,
        hiddenPackages: Set<String>,
        labelOverrides: Map<String, String>,
    ): List<AppEntry> {
        val resultJson = NativeCore.resolveFavourites(
            appsJson = json.encodeToString(apps),
            favouritesJson = json.encodeToString(favourites),
            hiddenJson = json.encodeToString(hiddenPackages),
            overridesJson = json.encodeToString(labelOverrides),
        )
        return runCatching { json.decodeFromString<List<AppEntry>>(resultJson) }
            .getOrDefault(emptyList())
    }

    fun search(
        apps: List<AppEntry>,
        query: String,
        favourites: List<String>,
        hiddenPackages: Set<String>,
        labelOverrides: Map<String, String>,
        includeHidden: Boolean,
        maxResults: Int = 50,
    ): List<SearchResult> {
        val resultJson = NativeCore.searchApps(
            appsJson = json.encodeToString(apps),
            query = query,
            favouritesJson = json.encodeToString(favourites.toSet()),
            hiddenJson = json.encodeToString(hiddenPackages),
            overridesJson = json.encodeToString(labelOverrides),
            includeHidden = includeHidden,
            maxResults = maxResults,
        )
        return runCatching { json.decodeFromString<List<SearchResult>>(resultJson) }
            .getOrDefault(emptyList())
    }

    fun moveFavourite(favourites: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        val updatedJson = NativeCore.moveFavourite(
            favouritesJson = json.encodeToString(favourites),
            fromIndex = fromIndex,
            toIndex = toIndex,
        )
        return runCatching { json.decodeFromString<List<String>>(updatedJson) }
            .getOrDefault(favourites)
    }

    fun recordRecentSearch(history: List<String>, query: String, maxItems: Int = 6): List<String> {
        val updatedJson = NativeCore.recordRecentSearch(
            historyJson = json.encodeToString(history),
            query = query,
            maxItems = maxItems,
        )
        return runCatching { json.decodeFromString<List<String>>(updatedJson) }
            .getOrDefault(history)
    }
}
