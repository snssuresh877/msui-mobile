package dev.msui.mobile.ui

import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.ui.components.AlphabetEdgeRail
import dev.msui.mobile.ui.theme.LocalMsuiTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    state: LauncherUiState,
    getIcon: (AppEntry) -> Drawable?,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onBack: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val appsCfg = state.persisted.config.apps
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val isSearching = state.searchQuery.isNotBlank()

    LaunchedEffect(state.autoFocusSearch, appsCfg.autoOpenKeyboard) {
        if (state.autoFocusSearch || appsCfg.autoOpenKeyboard) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val displayedApps: List<AppEntry> = if (isSearching) {
        state.searchResults.map { it.app }
    } else {
        state.drawerApps
    }

    val favSet = remember(state.persisted.favourites) { state.persisted.favourites.toSet() }
    val hiddenSet = state.persisted.hiddenPackages

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(top = 12.dp),
    ) {
        // Minimal search header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "←",
                color = tokens.textSecondary,
                fontSize = 20.sp,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "Back to home" }
                    .padding(end = 14.dp, top = 4.dp, bottom = 4.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (state.searchQuery.isEmpty()) {
                    Text(
                        text = "Search apps…",
                        color = tokens.textSecondary,
                        fontSize = tokens.baseTextSize,
                    )
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(tokens.accent),
                    textStyle = TextStyle(
                        color = tokens.textPrimary,
                        fontSize = tokens.baseTextSize,
                        fontFamily = tokens.fontFamily,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            displayedApps.firstOrNull()?.let(onLaunchApp)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (isSearching) {
                Text(
                    text = "clear",
                    color = tokens.accent,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onClearSearch)
                        .semantics { contentDescription = "Clear search" }
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                )
            }
        }

        HorizontalDivider(color = tokens.divider)

        // Secondary controls strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sortLabel = when (appsCfg.sort) {
                SortMode.ALPHABETICAL -> "A–Z"
                SortMode.RECENT -> "Recent"
                SortMode.MOST_USED -> "Most used"
            }
            Text(
                text = if (isSearching) "${displayedApps.size} match(es)" else "${displayedApps.size} apps · $sortLabel",
                color = tokens.textSecondary,
                fontSize = 12.sp,
            )
            if (hiddenSet.isNotEmpty()) {
                Text(
                    text = if (state.showHiddenInDrawer) "hide hidden" else "show hidden (${hiddenSet.size})",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onToggleShowHidden)
                        .padding(vertical = 4.dp),
                )
            }
        }

        // Recent searches when idle
        if (!isSearching && appsCfg.showRecentSearches && state.persisted.recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.persisted.recentSearches.take(4).forEach { item ->
                    Text(
                        text = item,
                        color = tokens.accent,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onQueryChange(item) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "×",
                    color = tokens.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onClearRecentSearches)
                        .semantics { contentDescription = "Clear recent searches" },
                )
            }
        }

        // Recent apps shortcut row when idle
        if (!isSearching && appsCfg.showRecentApps && state.recentApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                state.recentApps.take(4).forEach { recent ->
                    Text(
                        text = recent.label,
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .combinedClickable(
                                onClick = { onLaunchApp(recent) },
                                onLongClick = { onLongPressApp(recent) },
                            ),
                    )
                }
            }
            HorizontalDivider(
                color = tokens.divider,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }

        // App list + alphabetical edge rail
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (displayedApps.isEmpty()) {
                Text(
                    text = if (isSearching) "No matching apps." else "No launchable apps discovered.",
                    color = tokens.textSecondary,
                    fontSize = tokens.baseTextSize,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 24.dp, end = if (!isSearching && appsCfg.showAlphabetRail) 42.dp else 24.dp),
                ) {
                    items(
                        items = displayedApps,
                        key = { it.instanceKey },
                    ) { app ->
                        val isFav = app.packageName in favSet
                        val isHidden = app.packageName in hiddenSet
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onLongPressApp(app) },
                                )
                                .semantics {
                                    contentDescription = buildString {
                                        append(app.label)
                                        if (isFav) append(", favourite")
                                        if (isHidden) append(", hidden")
                                    }
                                }
                                .padding(vertical = (tokens.appSpacing.value * 0.72f).dp),
                        ) {
                            if (appsCfg.showIcons) {
                                val bmp = remember(app.instanceKey) {
                                    getIcon(app)?.toBitmap(64, 64)?.asImageBitmap()
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                            }
                            Text(
                                text = app.label,
                                color = if (isHidden) tokens.textSecondary else tokens.textPrimary,
                                fontSize = tokens.baseTextSize,
                                modifier = Modifier.weight(1f),
                            )
                            if (isHidden) {
                                Text(
                                    text = "hidden",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                            if (appsCfg.showFavouriteIndicator && isFav) {
                                Text(
                                    text = "·",
                                    color = tokens.accent,
                                    fontSize = 20.sp,
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(32.dp)) }
                }
            }

            if (!isSearching && appsCfg.showAlphabetRail && appsCfg.sort == SortMode.ALPHABETICAL) {
                AlphabetEdgeRail(
                    entries = state.alphabetIndex,
                    onSelectIndex = { targetIndex ->
                        scope.launch {
                            listState.scrollToItem(targetIndex.coerceIn(0, (displayedApps.size - 1).coerceAtLeast(0)))
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}
