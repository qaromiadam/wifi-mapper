package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom 24x24 viewport vector icon renderer.
 * Properly scales 24x24 vector coordinates to the Canvas's real pixel dimensions
 * so icons render crisply at any size and screen density (never tiny in top-left!).
 */
@Composable
fun CustomIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = Color.White,
    drawVector: DrawScope.(stroke: Stroke) -> Unit
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val stroke = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            drawVector(stroke)
        }
    }
}

@Composable
fun IconWifi(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        drawArc(
            color = tint, startAngle = 225f, sweepAngle = 90f, useCenter = false,
            style = stroke, topLeft = Offset(1.5f, 4f), size = Size(21f, 21f)
        )
        drawArc(
            color = tint, startAngle = 225f, sweepAngle = 90f, useCenter = false,
            style = stroke, topLeft = Offset(5.5f, 8f), size = Size(13f, 13f)
        )
        drawArc(
            color = tint, startAngle = 225f, sweepAngle = 90f, useCenter = false,
            style = stroke, topLeft = Offset(9f, 11.5f), size = Size(6f, 6f)
        )
        drawCircle(color = tint, radius = 1.6f, center = Offset(12f, 19f))
    }
}

@Composable
fun IconBox3d(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 2.5f)
            lineTo(20.5f, 7.2f)
            lineTo(12f, 12f)
            lineTo(3.5f, 7.2f)
            close()
            moveTo(3.5f, 7.2f)
            lineTo(3.5f, 16.8f)
            lineTo(12f, 21.5f)
            lineTo(20.5f, 16.8f)
            lineTo(20.5f, 7.2f)
            moveTo(12f, 12f)
            lineTo(12f, 21.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconSettings(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        drawCircle(color = tint, radius = 3.2f, center = Offset(12f, 12f), style = stroke)
        // Outer gear teeth (8 ticks around circle)
        drawCircle(color = tint, radius = 7.2f, center = Offset(12f, 12f), style = stroke)
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val x1 = 12f + (7.5f * kotlin.math.cos(angle)).toFloat()
            val y1 = 12f + (7.5f * kotlin.math.sin(angle)).toFloat()
            val x2 = 12f + (10.2f * kotlin.math.cos(angle)).toFloat()
            val y2 = 12f + (10.2f * kotlin.math.sin(angle)).toFloat()
            drawLine(color = tint, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 2f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun IconDownload(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 3.5f)
            lineTo(12f, 15.5f)
            moveTo(7.5f, 11f)
            lineTo(12f, 15.5f)
            lineTo(16.5f, 11f)
            moveTo(4f, 17f)
            lineTo(4f, 19.5f)
            lineTo(20f, 19.5f)
            lineTo(20f, 17f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconTrash(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(3.5f, 6.5f)
            lineTo(20.5f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9f, 3.8f)
            lineTo(15f, 3.8f)
            lineTo(15f, 6.5f)
            moveTo(5.8f, 6.5f)
            lineTo(6.8f, 20.2f)
            lineTo(17.2f, 20.2f)
            lineTo(18.2f, 6.5f)
            moveTo(10f, 10.5f)
            lineTo(10f, 16.5f)
            moveTo(14f, 10.5f)
            lineTo(14f, 16.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconChevron(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(9.5f, 6f)
            lineTo(15.5f, 12f)
            lineTo(9.5f, 18f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconChevronLeft(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(14.5f, 6f)
            lineTo(8.5f, 12f)
            lineTo(14.5f, 18f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconChevronDown(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(6f, 9.5f)
            lineTo(12f, 15.5f)
            lineTo(18f, 9.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconExport(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 15f)
            lineTo(12f, 3.5f)
            moveTo(7.5f, 8f)
            lineTo(12f, 3.5f)
            lineTo(16.5f, 8f)
            moveTo(4f, 16.5f)
            lineTo(4f, 20f)
            lineTo(20f, 20f)
            lineTo(20f, 16.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconArrowMarker(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 2.5f)
            lineTo(19.5f, 20.5f)
            lineTo(12f, 16f)
            lineTo(4.5f, 20.5f)
            close()
        }
        drawPath(path = path, color = tint)
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconHistory(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        drawArc(
            color = tint, startAngle = -140f, sweepAngle = 315f, useCenter = false,
            style = stroke, topLeft = Offset(3.5f, 3.5f), size = Size(17f, 17f)
        )
        val path = Path().apply {
            // Arrow head on arc
            moveTo(3.5f, 5.5f)
            lineTo(4.5f, 9.5f)
            lineTo(8.5f, 8.5f)
            // Clock hands
            moveTo(12f, 7.5f)
            lineTo(12f, 12.2f)
            lineTo(15.5f, 14.2f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconPlay(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(6.5f, 4.5f)
            lineTo(19.5f, 12f)
            lineTo(6.5f, 19.5f)
            close()
        }
        drawPath(path = path, color = tint)
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconStop(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) {
        drawRoundRect(
            color = tint,
            topLeft = Offset(5.5f, 5.5f),
            size = Size(13f, 13f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
    }
}

@Composable
fun IconRefresh(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        drawArc(
            color = tint, startAngle = 30f, sweepAngle = 290f, useCenter = false,
            style = stroke, topLeft = Offset(4f, 4f), size = Size(16f, 16f)
        )
        val path = Path().apply {
            moveTo(16.5f, 4f)
            lineTo(20f, 7.2f)
            lineTo(15.8f, 9f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconTargetOrigin(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        drawCircle(color = tint, radius = 6.5f, center = Offset(12f, 12f), style = stroke)
        drawCircle(color = tint, radius = 2f, center = Offset(12f, 12f))
        drawLine(tint, Offset(12f, 2.5f), Offset(12f, 5.5f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(12f, 18.5f), Offset(12f, 21.5f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(2.5f, 12f), Offset(5.5f, 12f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(18.5f, 12f), Offset(21.5f, 12f), strokeWidth = 2f, cap = StrokeCap.Round)
    }
}

@Composable
fun IconWarning(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 3.5f)
            lineTo(21f, 19.5f)
            lineTo(3f, 19.5f)
            close()
            moveTo(12f, 9.5f)
            lineTo(12f, 13.8f)
        }
        drawPath(path = path, color = tint, style = stroke)
        drawCircle(color = tint, radius = 1.1f, center = Offset(12f, 16.8f))
    }
}

@Composable
fun IconClose(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconUpload(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(12f, 16f)
            lineTo(12f, 4f)
            moveTo(7.5f, 8.5f)
            lineTo(12f, 4f)
            lineTo(16.5f, 8.5f)
            moveTo(4f, 19.5f)
            lineTo(20f, 19.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun IconPdfDocument(modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = Color.White) {
    CustomIcon(modifier = modifier, size = size, tint = tint) { stroke ->
        val path = Path().apply {
            moveTo(6f, 3f)
            lineTo(14f, 3f)
            lineTo(19f, 8f)
            lineTo(19f, 21f)
            lineTo(6f, 21f)
            close()
            moveTo(14f, 3f)
            lineTo(14f, 8f)
            lineTo(19f, 8f)
            moveTo(9f, 13f)
            lineTo(15.5f, 13f)
            moveTo(9f, 16.5f)
            lineTo(14f, 16.5f)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

