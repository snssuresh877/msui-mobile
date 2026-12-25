package dev.msui.mobile.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.GestureAction
import dev.msui.mobile.core.HomeLayout
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.system.DetectedGesture
import dev.msui.mobile.system.GestureEngine
import dev.msui.mobile.system.MediaSessionTracker
import dev.msui.mobile.system.SystemActions
import dev.msui.mobile.ui.theme.LocalMsuiTokens

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: LauncherUiState,
    getIconBitmap: (AppEntry) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenAppActions: (AppEntry) -> Unit,
    onToggleFolder: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWellbeing: () -> Unit,
    onGestureAction: (GestureAction) -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val context = LocalContext.current
    val view = LocalView.current
    val config = state.persisted.config
    val home = config.home
    val appsCfg = config.apps
    val gestures = config.gestures
    val thresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
    val rowSwipeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val hasPersistentRail = appsCfg.showAlphabetRail &&
        appsCfg.sort == SortMode.ALPHABETICAL &&
        state.alphabetIndex.isNotEmpty()
    val alignment = if (home.layout == HomeLayout.CENTERED) {
        Alignment.CenterHorizontally
    } else {
        Alignment.Start
    }
    val topPadding = if (home.layout == HomeLayout.COMPACT) 24.dp else 44.dp
    val iconColorFilter = remember(appsCfg.monochromeIcons) {
        if (appsCfg.monochromeIcons) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else {
            null
        }
    }

    val favScrollState = rememberScrollState()
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var unconsumedY by remember { mutableFloatStateOf(0f) }

    val nestedGestureConnection = remember(gestures, thresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    unconsumedY += available.y
                    if (unconsumedY <= -thresholdPx) {
                        unconsumedY = 0f
                        onGestureAction(gestures.swipeUp)
                    } else if (unconsumedY >= thresholdPx) {
                        unconsumedY = 0f
                        onGestureAction(gestures.swipeDown)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: androidx.compose.ui.unit.Velocity,
                available: androidx.compose.ui.unit.Velocity,
            ): androidx.compose.ui.unit.Velocity {
                unconsumedY = 0f
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .nestedScroll(nestedGestureConnection)
            .pointerInput(gestures.doubleTap) {
                detectTapGestures(
                    onDoubleTap = { onGestureAction(gestures.doubleTap) },
                )
            }
            .pointerInput(gestures, thresholdPx) {
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragEnd = {
                        val gesture = GestureEngine.classifyDrag(dragX, dragY, thresholdPx)
                        dragX = 0f
                        dragY = 0f
                        when (gesture) {
                            DetectedGesture.SWIPE_UP -> onGestureAction(gestures.swipeUp)
                            DetectedGesture.SWIPE_DOWN -> onGestureAction(gestures.swipeDown)
                            DetectedGesture.SWIPE_LEFT -> onGestureAction(gestures.swipeLeft)
                            DetectedGesture.SWIPE_RIGHT -> onGestureAction(gestures.swipeRight)
                            null -> Unit
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    },
                )
            }
            .padding(start = 28.dp, end = if (hasPersistentRail) 46.dp else 28.dp)
            .padding(top = topPadding, bottom = 20.dp),
        horizontalAlignment = alignment,
    ) {
        Column(
            modifier = Modifier.offset(
                x = state.clockOffsetXDp.dp,
                y = state.clockOffsetYDp.dp,
            ),
            horizontalAlignment = alignment,
        ) {
            if (home.showClock) {
                Text(
                    text = state.clockText,
                    color = tokens.textPrimary,
                    fontSize = if (home.layout == HomeLayout.COMPACT) 40.sp else 54.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1).sp,
                    modifier = Modifier
                        .clickable(role = Role.Button) { SystemActions.openClock(context) }
                        .semantics { contentDescription = "Current time ${state.clockText}. Tap to open Clock." },
                )
            }

            if (home.showDate) {
                Text(
                    text = state.dateText,
                    color = tokens.textSecondary,
                    fontSize = tokens.baseTextSize,
                    modifier = Modifier
                        .clickable(role = Role.Button) { SystemActions.openCalendar(context) }
                        .semantics { contentDescription = "${state.dateText}. Tap to open Calendar." }
                        .padding(top = 2.dp),
                )
            }

            if (home.showGreeting && state.greetingText.isNotBlank()) {
                Text(
                    text = state.greetingText,
                    color = tokens.textSecondary,
                    fontSize = (tokens.baseTextSize.value - 2f).coerceAtLeast(12f).sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (state.focusEvaluation.inFocus) {
                Text(
                    text = "Focus · ${state.focusEvaluation.reason}",
                    color = tokens.accent,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .clickable(role = Role.Button, onClick = onOpenWellbeing),
                )
            }

            state.media?.let { media ->
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "♪ ${media.title}",
                            color = tokens.textPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (media.artist.isNotEmpty()) {
                            Text(
                                text = media.artist,
                                color = tokens.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = "‹",
                        color = tokens.textSecondary,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clickable(role = Role.Button) { MediaSessionTracker.skipPrevious() }
                            .semantics { contentDescription = "Previous track" }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                    Text(
                        text = if (media.isPlaying) "||" else "▶",
                        color = tokens.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(role = Role.Button) { MediaSessionTracker.togglePlayPause() }
                            .semantics { contentDescription = if (media.isPlaying) "Pause" else "Play" }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Text(
                        text = "›",
                        color = tokens.textSecondary,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clickable(role = Role.Button) { MediaSessionTracker.skipNext() }
                            .semantics { contentDescription = "Next track" }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }

        if (home.thumbZoneAlign) {
            Spacer(Modifier.weight(0.65f))
        } else {
            Spacer(Modifier.height(if (home.layout == HomeLayout.COMPACT) 28.dp else 44.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(favScrollState),
            horizontalAlignment = alignment,
            verticalArrangement = Arrangement.spacedBy(tokens.appSpacing),
        ) {
            if (state.favouriteApps.isEmpty() && state.persisted.folders.isEmpty()) {
                Text(
                    text = "No favourites yet.",
                    color = tokens.textSecondary,
                    fontSize = tokens.baseTextSize,
                )
                Text(
                    text = "Swipe up or tap here to pin your essential apps.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onOpenDrawer),
                )
                Text(
                    text = "Open apps",
                    color = tokens.accent,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenDrawer)
                        .padding(vertical = 8.dp),
                )
            } else {
                // Inline expandable folders (keep Home calm & compact)
                state.persisted.folders.forEach { folder ->
                    val expanded = state.expandedFolderId == folder.id
                    val appsByPkg = remember(state.allApps, state.persisted.labelOverrides) {
                        state.allApps.associateBy { it.packageName }
                    }
                    val folderApps = folder.packages.mapNotNull { pkg ->
                        val base = appsByPkg[pkg] ?: return@mapNotNull null
                        val ov = state.persisted.labelOverrides[pkg]?.trim()
                        if (!ov.isNullOrEmpty()) base.copy(label = ov) else base
                    }
                    Column(horizontalAlignment = alignment) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(role = Role.Button) { onToggleFolder(folder.id) }
                                .semantics {
                                    contentDescription = "Folder ${folder.name}, ${folderApps.size} apps. Tap to ${if (expanded) "collapse" else "expand"}."
                                }
                                .padding(vertical = 4.dp),
                        ) {
                            Text(
                                text = if (expanded) "▾ " else "▸ ",
                                color = tokens.accent,
                                fontSize = (tokens.favouriteTextSize.value - 4f).coerceAtLeast(14f).sp,
                            )
                            Text(
                                text = folder.name,
                                color = tokens.textPrimary,
                                fontSize = tokens.favouriteTextSize,
                                fontWeight = FontWeight.Normal,
                            )
                            if (!expanded && folderApps.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = folderApps.size.toString(),
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        if (expanded) {
                            Column(
                                horizontalAlignment = alignment,
                                verticalArrangement = Arrangement.spacedBy((tokens.appSpacing.value * 0.65f).dp),
                                modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 6.dp),
                            ) {
                                if (folderApps.isEmpty()) {
                                    Text(
                                        text = "Empty folder — add apps via swipe right or long-press.",
                                        color = tokens.textSecondary,
                                        fontSize = 12.sp,
                                    )
                                } else {
                                    folderApps.forEach { app ->
                                        Text(
                                            text = app.label,
                                            color = tokens.textPrimary,
                                            fontSize = tokens.baseTextSize,
                                            modifier = Modifier
                                                .combinedClickable(
                                                    onClick = {
                                                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                                        onLaunchApp(app)
                                                    },
                                                    onLongClick = { onOpenAppActions(app) },
                                                )
                                                .padding(vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                state.favouriteApps.forEach { app ->
                    val notif = if (home.showNotificationPreviews && state.isNotificationAccessEnabled) {
                        state.notifications[app.packageName]
                    } else {
                        null
                    }
                    var rowOffset by remember(app.instanceKey) { mutableFloatStateOf(0f) }

                    Column(
                        horizontalAlignment = alignment,
                        modifier = Modifier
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
                                    if (notif != null) append(", ${notif.count} notification(s)")
                                    append(". Tap to open, swipe right or long press for shortcuts.")
                                }
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (appsCfg.showIcons) {
                                val bmp = remember(app.instanceKey, appsCfg.iconPackPackage, appsCfg.iconShape) {
                                    getIconBitmap(app)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        colorFilter = iconColorFilter,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                            }
                            Text(
                                text = app.label,
                                color = tokens.textPrimary,
                                fontSize = tokens.favouriteTextSize,
                                fontWeight = FontWeight.Normal,
                                lineHeight = tokens.favouriteTextSize * tokens.lineHeightMultiplier,
                            )
                            if (notif != null) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(tokens.accent, CircleShape),
                                )
                                if (notif.count > 1) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = notif.count.toString(),
                                        color = tokens.accent,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }

                        if (notif != null) {
                            val preview = buildString {
                                if (notif.latestTitle.isNotEmpty()) append(notif.latestTitle)
                                if (notif.latestText.isNotEmpty()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(notif.latestText)
                                }
                            }
                            if (preview.isNotEmpty()) {
                                Text(
                                    text = preview,
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (home.showDrawerHint) {
                Text(
                    text = "apps",
                    color = tokens.textSecondary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenDrawer)
                        .semantics { contentDescription = "Open application drawer" }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                )
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (home.showSearchButton) {
                    Text(
                        text = "search",
                        color = tokens.textSecondary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenSearch)
                            .semantics { contentDescription = "Search applications" }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                    )
                }
                if (config.focus.enabled) {
                    Text(
                        text = "focus",
                        color = if (state.focusEvaluation.inFocus) tokens.accent else tokens.textSecondary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenWellbeing)
                            .semantics { contentDescription = "Open digital wellbeing" }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                    )
                }
                Text(
                    text = "settings",
                    color = tokens.textSecondary,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .semantics { contentDescription = "Open settings" }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                )
            }
        }
    }
}
