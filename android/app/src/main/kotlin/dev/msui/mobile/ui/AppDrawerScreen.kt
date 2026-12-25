package dev.msui.mobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.ui.components.AlphabetEdgeRail
import dev.msui.mobile.ui.theme.LocalMsuiTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    state: LauncherUiState,
    getIconBitmap: (AppEntry) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onSearchWeb: (String) -> Unit,
    onConsumeScrollTarget: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenAppActions: (AppEntry) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val appsCfg = state.persisted.config.apps
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val isSearching = state.searchQuery.isNotBlank()
    val rowSwipeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }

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

    LaunchedEffect(state.drawerScrollTarget, displayedApps.size) {
        val target = state.drawerScrollTarget ?: return@LaunchedEffect
        if (displayedApps.isNotEmpty() && !isSearching) {
            listState.scrollToItem(target.coerceIn(0, displayedApps.lastIndex))
            onConsumeScrollTarget()
        }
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
                        text = "Search apps or math…",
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
                            val first = displayedApps.firstOrNull()
                            if (first != null) {
                                onLaunchApp(first)
                            } else if (state.mathResult.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(state.mathResult))
                                onNotify("Copied ${state.mathResult}")
                            } else if (isSearching) {
                                onSearchWeb(state.searchQuery)
                            }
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

        // Inline math result from Rust core
        if (state.mathResult.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        clipboard.setText(AnnotatedString(state.mathResult))
                        onNotify("Copied ${state.mathResult}")
                    }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "= ${state.mathResult}",
                    color = tokens.accent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light,
                )
                Text(
                    text = "tap to copy",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                )
            }
            HorizontalDivider(color = tokens.divider)
        }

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
                        modifier = Modifier.combinedClickable(
                            onClick = { onLaunchApp(recent) },
                            onLongClick = { onOpenAppActions(recent) },
                        ),
                    )
                }
            }
            HorizontalDivider(
                color = tokens.divider,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }

        // App list + Gaussian wave edge scrubber
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = if (!isSearching && appsCfg.showAlphabetRail) 46.dp else 24.dp),
            ) {
                if (displayedApps.isEmpty() && !isSearching) {
                    item {
                        Text(
                            text = "No launchable apps discovered.",
                            color = tokens.textSecondary,
                            fontSize = tokens.baseTextSize,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(
                        items = displayedApps,
                        key = { it.instanceKey },
                    ) { app ->
                        val isFav = app.packageName in favSet
                        val isHidden = app.packageName in hiddenSet
                        var rowOffset by remember(app.instanceKey) { mutableFloatStateOf(0f) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationX = if (tokens.reducedMotion) 0f else rowOffset
                                }
                                .pointerInput(app.instanceKey, rowSwipeThresholdPx) {
                                    detectHorizontalDragGestures(
                                        onDragCancel = { rowOffset = 0f },
                                        onDragEnd = {
                                            if (rowOffset >= rowSwipeThresholdPx) {
                                                onOpenAppActions(app)
                                            }
                                            rowOffset = 0f
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            if (dragAmount > 0f || rowOffset > 0f) {
                                                change.consume()
                                                rowOffset = (rowOffset + dragAmount).coerceIn(0f, rowSwipeThresholdPx * 1.4f)
                                            }
                                        },
                                    )
                                }
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onOpenAppActions(app) },
                                )
                                .semantics {
                                    contentDescription = buildString {
                                        append(app.label)
                                        if (isFav) append(", favourite")
                                        if (isHidden) append(", hidden")
                                        if (app.userSerial != 0L) append(", secondary profile")
                                    }
                                }
                                .padding(vertical = (tokens.appSpacing.value * 0.72f).dp),
                        ) {
                            if (appsCfg.showIcons) {
                                val bmp = remember(app.instanceKey, appsCfg.iconPackPackage, appsCfg.iconShape) {
                                    getIconBitmap(app)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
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
                }

                if (isSearching && state.mathResult.isEmpty()) {
                    item(key = "web_search_fallback") {
                        HorizontalDivider(
                            color = tokens.divider,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            text = "Search web for \"${state.searchQuery.trim()}\"",
                            color = tokens.accent,
                            fontSize = tokens.baseTextSize,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onSearchWeb(state.searchQuery) }
                                .padding(vertical = 16.dp),
                        )
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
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
