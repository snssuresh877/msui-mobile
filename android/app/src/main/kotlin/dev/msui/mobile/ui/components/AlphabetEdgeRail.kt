package dev.msui.mobile.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.IndexEntry
import dev.msui.mobile.ui.theme.LocalMsuiTokens

/**
 * Minimal vertical edge index inspired by Niagara's fast thumb scrubber.
 */
@Composable
fun AlphabetEdgeRail(
    entries: List<IndexEntry>,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val tokens = LocalMsuiTokens.current
    var heightPx by remember { mutableIntStateOf(1) }

    fun indexForOffset(y: Float): Int {
        val ratio = (y / heightPx.coerceAtLeast(1)).coerceIn(0f, 0.999f)
        return (ratio * entries.size).toInt().coerceIn(0, entries.lastIndex)
    }

    Column(
        modifier = modifier
            .width(34.dp)
            .fillMaxHeight()
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(entries) {
                detectTapGestures { offset ->
                    onSelectIndex(entries[indexForOffset(offset.y)].firstIndex)
                }
            }
            .pointerInput(entries) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    onSelectIndex(entries[indexForOffset(change.position.y)].firstIndex)
                }
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        entries.forEach { entry ->
            Text(
                text = entry.letter,
                color = tokens.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.semantics {
                    contentDescription = "Jump to ${entry.letter}"
                },
            )
        }
    }
}
