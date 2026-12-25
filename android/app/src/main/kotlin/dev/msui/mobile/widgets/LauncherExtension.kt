package dev.msui.mobile.widgets

import dev.msui.mobile.core.GestureAction

/**
 * Modular extension points reserved for Phase 6 optional capabilities.
 * Keeping these interfaces decoupled guarantees widgets and extra providers
 * never bloat the minimal text-only home screen.
 */
interface CustomSearchProvider {
    val id: String
    val displayName: String
    suspend fun query(text: String): List<SearchSuggestion>
}

data class SearchSuggestion(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val onActivate: () -> Unit,
)

interface GestureModule {
    val id: String
    val label: String
    val action: GestureAction
    fun execute(): Boolean
}

interface HomeWidgetSlot {
    val slotId: String
    val enabled: Boolean
}
