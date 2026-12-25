package dev.msui.mobile.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.IndexEntry
import dev.msui.mobile.ui.theme.LocalMsuiTokens
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Clean-room Niagara-inspired vertical A–Z wave scrubber.
 *
 * Performance & battery discipline:
 * - Zero background tickers or relayout passes while scrubbing.
 * - Gaussian wave displacement runs solely on the GPU via `graphicsLayer { translationX }`.
 * - Fires `TEXT_HANDLE_MOVE` haptic strictly when the active letter index changes.
 * - Respects `reducedMotion` by disabling the wave shift.
 */
@Composable
fun AlphabetEdgeRail(
    entries: List<IndexEntry>,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val tokens = LocalMsuiTokens.current
    val view = LocalView.current
    val density = LocalDensity.current

    var heightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var activeIdx by remember { mutableIntStateOf(-1) }

    val waveProgress by animateFloatAsState(
        targetValue = if (isDragging && !tokens.reducedMotion) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wave_progress",
    )

    val maxShiftPx = with(density) { 44.dp.toPx() }
    val waveRadiusPx = with(density) { 58.dp.toPx() }
    val bubbleSizePx = with(density) { 52.dp.toPx() }

    fun indexForOffset(y: Float): Int {
        val ratio = (y / heightPx.coerceAtLeast(1)).coerceIn(0f, 0.999f)
        return (ratio * entries.size).toInt().coerceIn(0, entries.lastIndex)
    }

    fun selectAt(y: Float) {
        touchY = y.coerceIn(0f, heightPx.toFloat())
        val idx = indexForOffset(touchY)
        if (idx != activeIdx) {
            activeIdx = idx
            view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
            onSelectIndex(entries[idx].firstIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(38.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(38.dp)
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(entries) {
                    detectTapGestures(
                        onPress = { offset ->
                            isDragging = true
                            activeIdx = -1
                            selectAt(offset.y)
                            tryAwaitRelease()
                            isDragging = false
                            activeIdx = -1
                        },
                    )
                }
                .pointerInput(entries) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            activeIdx = -1
                            selectAt(offset.y)
                        },
                        onDragEnd = {
                            isDragging = false
                            activeIdx = -1
                        },
                        onDragCancel = {
                            isDragging = false
                            activeIdx = -1
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            selectAt(change.position.y)
                        },
                    )
                }
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            entries.forEachIndexed { idx, entry ->
                val isSelected = isDragging && idx == activeIdx
                val itemY = if (entries.size > 1) {
                    (idx.toFloat() / (entries.size - 1)) * heightPx
                } else {
                    heightPx / 2f
                }
                val dist = touchY - itemY
                val gauss = exp(-(dist * dist) / (2f * waveRadiusPx * waveRadiusPx))
                val shiftX = -maxShiftPx * gauss * waveProgress

                Text(
                    text = entry.letter,
                    color = if (isSelected) tokens.accent else tokens.textSecondary,
                    fontSize = if (isSelected) 13.sp else 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = shiftX
                            val scale = 1f + (0.35f * gauss * waveProgress)
                            scaleX = scale
                            scaleY = scale
                        }
                        .semantics {
                            contentDescription = "Jump to ${entry.letter}"
                        },
                )
            }
        }

        if (isDragging && activeIdx in entries.indices) {
            val bubbleY = (touchY - bubbleSizePx / 2f).coerceIn(0f, (heightPx - bubbleSizePx).coerceAtLeast(0f))
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (-with(density) { 84.dp.toPx() }).roundToInt(),
                            y = bubbleY.roundToInt(),
                        )
                    }
                    .size(52.dp)
                    .alpha(0.95f)
                    .background(tokens.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = entries[activeIdx].letter,
                    color = tokens.accent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
