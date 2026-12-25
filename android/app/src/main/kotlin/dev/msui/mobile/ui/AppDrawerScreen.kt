package dev.msui.mobile.ui

import android.view.HapticFeedbackConstants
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.ui.theme.LocalMsuiTokens

private sealed interface DrawerRow {
    val key: String
    data class Header(val letter: String, val startAppIndex: Int) : DrawerRow {
        override val key: String = "header_$letter"
    }
    data class AppItem(val app: AppEntry, val matchedIndices: List<Int> = emptyList()) : DrawerRow {
        override val key: String = app.instanceKey
    }
}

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
    val view = LocalView.current
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val isSearching = state.searchQuery.isNotBlank()
    val rowSwipeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val hasPersistentRail = !isSearching && appsCfg.showAlphabetRail && appsCfg.sort == SortMode.ALPHABETICAL
    val iconColorFilter = remember(appsCfg.monochromeIcons) {
        if (appsCfg.monochromeIcons) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else {
            null
        }
    }

    LaunchedEffect(state.autoFocusSearch, appsCfg.autoOpenKeyboard) {
        if (state.autoFocusSearch || appsCfg.autoOpenKeyboard) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    // Build flat row list + exact appIndex -> LazyColumn rowIndex map so the persistent
    // A–Z wave rail lands directly on each section header when headers are shown.
    val (rows, appIndexToListRow) = remember(
        isSearching,
        state.searchResults,
        state.drawerApps,
        state.drawerSections,
        appsCfg.showSectionHeaders,
        appsCfg.sort,
    ) {
        val out = ArrayList<DrawerRow>()
        val indexMap = HashMap<Int, Int>()
        if (isSearching) {
            state.searchResults.forEachIndexed { idx, res ->
                indexMap[idx] = out.size
                out.add(DrawerRow.AppItem(res.app, res.matchedIndices))
            }
        } else if (appsCfg.sort == SortMode.ALPHABETICAL && appsCfg.showSectionHeaders && state.drawerSections.isNotEmpty()) {
            state.drawerSections.forEach { section ->
                val headerRowIdx = out.size
                out.add(DrawerRow.Header(section.letter, section.startIndex))
                section.apps.forEachIndexed { offset, app ->
                    indexMap[section.startIndex + offset] = if (offset == 0) headerRowIdx else out.size
                    out.add(DrawerRow.AppItem(app))
                }
            }
        } else {
            state.drawerApps.forEachIndexed { idx, app ->
                indexMap[idx] = out.size
                out.add(DrawerRow.AppItem(app))
            }
        }
        out to indexMap
    }

    LaunchedEffect(state.drawerScrollTarget, rows.size) {
        val targetAppIndex = state.drawerScrollTarget ?: return@LaunchedEffect
        if (rows.isNotEmpty() && !isSearching) {
            val rowPos = appIndexToListRow[targetAppIndex] ?: targetAppIndex
            listState.scrollToItem(rowPos.coerceIn(0, rows.lastIndex))
            onConsumeScrollTarget()
        }
    }

    val favSet = remember(state.persisted.favourites) { state.persisted.favourites.toSet() }
    val hiddenSet = state.persisted.hiddenPackages
    val totalCount = if (isSearching) state.searchResults.size else state.drawerApps.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(top = 12.dp),
    ) {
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
                            val first = state.searchResults.firstOrNull()?.app
                            if (first != null) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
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
                text = when {
                    isSearching && totalCount == 1 -> "1 match"
                    isSearching -> "$totalCount matches"
                    else -> "$totalCount apps · $sortLabel"
                },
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

        if (!isSearching && appsCfg.showRecentApps && state.recentApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RECENT",
                    color = tokens.textSecondary,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                )
                state.recentApps.take(4).forEach { recent ->
                    Text(
                        text = recent.label,
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                onLaunchApp(recent)
                            },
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

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 24.dp, end = if (hasPersistentRail) 46.dp else 24.dp),
        ) {
            if (rows.isEmpty() && !isSearching) {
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
                    items = rows,
                    key = { it.key },
                ) { row ->
                    when (row) {
                        is DrawerRow.Header -> {
                            Text(
                                text = row.letter,
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                            )
                        }
                        is DrawerRow.AppItem -> {
                            val app = row.app
                            val isFav = app.packageName in favSet
                            val isHidden = app.packageName in hiddenSet
                            var rowOffset by remember(app.instanceKey) { mutableFloatStateOf(0f) }

                            val labelText = remember(app.label, row.matchedIndices, tokens.accent, tokens.textPrimary, tokens.textSecondary, isHidden) {
                                buildHighlightedLabel(
                                    label = app.label,
                                    matchedIndices = row.matchedIndices,
                                    baseColor = if (isHidden) tokens.textSecondary else tokens.textPrimary,
                                    highlightColor = tokens.accent,
                                )
                            }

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
                                                    rowOffset = (rowOffset + dragAmount)
                                                        .coerceIn(0f, rowSwipeThresholdPx * 1.4f)
                                                }
                                            },
                                        )
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                            onLaunchApp(app)
                                        },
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
                                            colorFilter = iconColorFilter,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                }
                                Text(
                                    text = labelText,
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
    }
}

private fun buildHighlightedLabel(
    label: String,
    matchedIndices: List<Int>,
    baseColor: Color,
    highlightColor: Color,
): AnnotatedString {
    if (matchedIndices.isEmpty()) {
        return buildAnnotatedString {
            append(label)
            addStyle(SpanStyle(color = baseColor), 0, label.length)
        }
    }
    val matchSet = matchedIndices.toHashSet()
    return buildAnnotatedString {
        append(label)
        addStyle(SpanStyle(color = baseColor), 0, label.length)
        for (idx in matchSet) {
            if (idx in label.indices) {
                addStyle(
                    SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold),
                    idx,
                    idx + 1,
                )
            }
        }
    }
}
