package com.foldcomic.reader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MenuDotsIcon(tint: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = this.size.minDimension * 0.1f
        val left = this.size.width * 0.2f
        val right = this.size.width * 0.8f
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(left, this.size.height * y),
                end = Offset(right, this.size.height * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun BookmarkPinIcon(filled: Boolean, tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.15f)
            lineTo(w * 0.75f, h * 0.15f)
            lineTo(w * 0.75f, h * 0.85f)
            lineTo(w * 0.5f, h * 0.67f)
            lineTo(w * 0.25f, h * 0.85f)
            close()
        }
        if (filled) {
            drawPath(path = path, color = tint)
        } else {
            drawPath(
                path = path,
                color = tint,
                style = Stroke(width = w * 0.09f, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun LockSmallIcon(tint: Color, size: Dp = 16.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.1f
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.14f),
            size = Size(w * 0.4f, h * 0.38f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.22f, h * 0.44f),
            size = Size(w * 0.56f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
            style = Stroke(width = stroke),
        )
    }
}

@Composable
fun PlayTriangleIcon(tint: Color, size: Dp = 28.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.5f)
            lineTo(w * 0.28f, h * 0.82f)
            close()
        }
        drawPath(path = path, color = tint)
    }
}

/**
 * Subtle tactile paper-grain + dark gallery vignette backdrop without bitmap overhead.
 */
@Composable
fun PaperTextureOverlay(
    modifier: Modifier = Modifier,
    alpha: Float = 0.04f,
) {
    Canvas(modifier = modifier) {
        val step = 18f
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = (row % 2) * (step * 0.5f)
            while (x < size.width) {
                val hash = ((x.toInt() * 73856093) xor (y.toInt() * 19349663)) and 0xFF
                if (hash > 190) {
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = 1.1f,
                        center = Offset(x, y),
                    )
                } else if (hash < 45) {
                    drawCircle(
                        color = Color.Black.copy(alpha = alpha * 1.4f),
                        radius = 1.1f,
                        center = Offset(x, y),
                    )
                }
                x += step
            }
            y += step
            row++
        }
    }
}
