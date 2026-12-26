package com.foldcomic.reader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Narrow left and right strips reserved for page turning. Interactive physics
 * pages cannot steal these swipes because the strips sit above the canvas.
 */
@Composable
fun PageTurnEdgeOverlay(
    isRtl: Boolean,
    onTurnBy: (Int) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val edgeWidth = PageTurnStrips.EDGE_WIDTH_DP.dp
    val thresholdPx = with(density) { PageTurnStrips.TURN_DRAG_THRESHOLD_DP.dp.toPx() }

    Row(modifier = modifier.fillMaxSize()) {
        PageTurnEdgeStrip(
            thresholdPx = thresholdPx,
            isRtl = isRtl,
            onTurnBy = onTurnBy,
            onTap = onTap,
            modifier = Modifier
                .width(edgeWidth)
                .fillMaxHeight(),
        )
        Spacer(modifier = Modifier.weight(1f))
        PageTurnEdgeStrip(
            thresholdPx = thresholdPx,
            isRtl = isRtl,
            onTurnBy = onTurnBy,
            onTap = onTap,
            modifier = Modifier
                .width(edgeWidth)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun PageTurnEdgeStrip(
    thresholdPx: Float,
    isRtl: Boolean,
    onTurnBy: (Int) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.pointerInput(isRtl, thresholdPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var totalX = 0f
                var totalY = 0f
                var dragged = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = change.positionChange()
                    totalX += delta.x
                    totalY += delta.y
                    if (!change.pressed) {
                        change.consume()
                        if (dragged && abs(totalX) >= abs(totalY)) {
                            val turn = PageTurnStrips.turnDelta(totalX, thresholdPx, isRtl)
                            if (turn != 0) {
                                onTurnBy(turn)
                            }
                        } else if (!dragged) {
                            onTap()
                        }
                        break
                    }
                    if (abs(totalX) > 8f && abs(totalX) > abs(totalY)) {
                        dragged = true
                        change.consume()
                    }
                }
            }
        },
    )
}
