package dev.msui.mobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.GestureAction
import dev.msui.mobile.core.HomeLayout
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.system.DetectedGesture
import dev.msui.mobile.system.GestureEngine
import dev.msui.mobile.ui.components.AlphabetEdgeRail
import dev.msui.mobile.ui.theme.LocalMsuiTokens

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: LauncherUiState,
    getIconBitmap: (AppEntry) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenAppActions: (AppEntry) -> Unit,
    onOpenDrawerAtIndex: (Int) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWellbeing: () -> Unit,
    onGestureAction: (GestureAction) -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val config = state.persisted.config
    val home = config.home
    val appsCfg = config.apps
    val gestures = config.gestures
    val thresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
    val rowSwipeThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val showHomeRail = appsCfg.showAlphabetRail && appsCfg.sort == SortMode.ALPHABETICAL && state.alphabetIndex.isNotEmpty()
    val alignment = if (home.layout == HomeLayout.CENTERED) {
        Alignment.CenterHorizontally
    } else {
        Alignment.Start
    }
    val topPadding = if (home.layout == HomeLayout.COMPACT) 24.dp else 44.dp

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                .padding(start = 28.dp, end = if (showHomeRail) 46.dp else 28.dp)
                .padding(top = topPadding, bottom = 20.dp),
            horizontalAlignment = alignment,
        ) {
            if (home.showClock) {
                Text(
                    text = state.clockText,
                    color = tokens.textPrimary,
                    fontSize = if (home.layout == HomeLayout.COMPACT) 40.sp else 54.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1).sp,
                    modifier = Modifier.semantics { contentDescription = "Current time ${state.clockText}" },
                )
            }

            if (home.showDate) {
                Text(
                    text = state.dateText,
                    color = tokens.textSecondary,
                    fontSize = tokens.baseTextSize,
                    modifier = Modifier.padding(top = 2.dp),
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

            Spacer(Modifier.height(if (home.layout == HomeLayout.COMPACT) 28.dp else 44.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = alignment,
                verticalArrangement = Arrangement.spacedBy(tokens.appSpacing),
            ) {
                if (state.favouriteApps.isEmpty()) {
                    Text(
                        text = "No favourites yet.",
                        color = tokens.textSecondary,
                        fontSize = tokens.baseTextSize,
                    )
                    Text(
                        text = "Open Apps and swipe right or long-press to pin your essentials here.",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(role = Role.Button, onClick = onOpenDrawer),
                    )
                } else {
                    state.favouriteApps.forEach { app ->
                        var rowOffset by remember(app.instanceKey) { mutableFloatStateOf(0f) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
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
                                    contentDescription = "${app.label}. Tap to open, swipe right or long press for shortcuts and options."
                                }
                                .padding(vertical = 4.dp),
                        ) {
                            if (appsCfg.showIcons) {
                                val bmp = remember(app.instanceKey, appsCfg.iconPackPackage, appsCfg.iconShape) {
                                    getIconBitmap(app)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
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

        if (showHomeRail) {
            AlphabetEdgeRail(
                entries = state.alphabetIndex,
                onSelectIndex = { targetIndex -> onOpenDrawerAtIndex(targetIndex) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 80.dp, bottom = 72.dp),
            )
        }
    }
}
