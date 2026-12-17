package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.engine.Camera3DState
import com.example.engine.HeightMapBuilder
import com.example.engine.PositionPoint
import com.example.engine.SignalPoint3D
import com.example.ui.theme.LocalWifiColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Interactive 3D perspective Wi-Fi signal height-map viewport.
 * - Tilted ~45° perspective camera by default.
 * - 1-finger drag: orbit rotate (yaw & pitch).
 * - 2-finger gesture: pinch to zoom + two-finger drag to pan.
 * - Smooth Gaussian-interpolated 3D terrain mesh with continuous 5-stop gradient and Lambertian shading.
 * - Expanding 3D floor grid + animated origin pulse dot + animated bump elevation + animated path line + rotating custom vector ➤ arrow.
 */
@Composable
fun Wifi3DMapCanvas(
    samples: List<SignalPoint3D>,
    pathPoints: List<PositionPoint>,
    currentX: Float,
    currentY: Float,
    currentHeadingRad: Float,
    camera: Camera3DState,
    onCameraChange: (Camera3DState) -> Unit,
    showOverlays: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalWifiColors.current
    val currentCamera by rememberUpdatedState(camera)
    val latestOnCameraChange by rememberUpdatedState(onCameraChange)

    val grid = remember(samples) { HeightMapBuilder.buildGrid(samples, maxCellsPerAxis = 30) }

    // Animated bump/pillar elevation growth
    val animatedElevation by animateFloatAsState(
        targetValue = if (samples.isNotEmpty()) 1f else 0.05f,
        animationSpec = if (colors.animationsEnabled) spring(dampingRatio = 0.72f, stiffness = 200f) else tween(0),
        label = "bumpElevation"
    )

    // Animated path line progressive draw on entrance
    var pathTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pathPoints.size) {
        pathTarget = 1f
    }
    val pathReveal by animateFloatAsState(
        targetValue = pathTarget,
        animationSpec = if (colors.animationsEnabled) tween(550) else tween(0),
        label = "pathReveal"
    )

    // Animated ➤ arrow heading rotation
    val animatedHeading by animateFloatAsState(
        targetValue = currentHeadingRad,
        animationSpec = if (colors.animationsEnabled) tween(140) else tween(0),
        label = "arrowHeading"
    )

    // Subtle animated origin dot pulse (disabled when system remove-animations is on)
    val pulseRadius = if (colors.animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "originPulse")
        infinite.animateFloat(
            initialValue = 5f,
            targetValue = 11f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseR"
        ).value
    } else 7f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            // True two-finger pinch zoom + two-finger drag pan
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val cam = currentCamera
                                latestOnCameraChange(
                                    cam.copy(
                                        zoom = (cam.zoom * zoomChange).coerceIn(0.45f, 3.2f),
                                        panX = (cam.panX + panChange.x).coerceIn(-650f, 650f),
                                        panY = (cam.panY + panChange.y).coerceIn(-650f, 650f)
                                    )
                                )
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pressedCount == 1) {
                            // True single-finger drag to rotate 3D camera
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change != null) {
                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    val cam = currentCamera
                                    latestOnCameraChange(
                                        cam.copy(
                                            yawDeg = (cam.yawDeg + delta.x * 0.45f) % 360f,
                                            pitchDeg = (cam.pitchDeg + delta.y * 0.34f).coerceIn(14f, 82f)
                                        )
                                    )
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val cx = (grid.minX + grid.maxX) * 0.5f
        val cy = (grid.minY + grid.maxY) * 0.5f
        val worldScale = max(grid.maxX - grid.minX, grid.maxY - grid.minY) * 0.55f

        // 1. Expanding 3D floor grid plane at z = 0
        val floorLineColor = if (colors.isDark) Color(0xFF334155).copy(alpha = 0.58f) else Color(0xFF94A3B8).copy(alpha = 0.55f)
        val gridSteps = 10
        val spanX = grid.maxX - grid.minX
        val spanY = grid.maxY - grid.minY

        for (i in 0..gridSteps) {
            val t = i.toFloat() / gridSteps
            val gx = grid.minX + t * spanX
            val pStart = HeightMapBuilder.project3D(gx, grid.minY, 0f, cx, cy, worldScale, w, h, camera)
            val pEnd = HeightMapBuilder.project3D(gx, grid.maxY, 0f, cx, cy, worldScale, w, h, camera)
            drawLine(
                color = floorLineColor,
                start = Offset(pStart.sx, pStart.sy),
                end = Offset(pEnd.sx, pEnd.sy),
                strokeWidth = if (i == 0 || i == gridSteps) 2.2f else 1.2f
            )

            val gy = grid.minY + t * spanY
            val qStart = HeightMapBuilder.project3D(grid.minX, gy, 0f, cx, cy, worldScale, w, h, camera)
            val qEnd = HeightMapBuilder.project3D(grid.maxX, gy, 0f, cx, cy, worldScale, w, h, camera)
            drawLine(
                color = floorLineColor,
                start = Offset(qStart.sx, qStart.sy),
                end = Offset(qEnd.sx, qEnd.sy),
                strokeWidth = if (i == 0 || i == gridSteps) 2.2f else 1.2f
            )
        }

        // Animated Origin (0,0) beacon ring on the floor
        val originP = HeightMapBuilder.project3D(0f, 0f, 0.02f, cx, cy, worldScale, w, h, camera)
        drawCircle(
            color = colors.accentStart.copy(alpha = 0.28f),
            radius = pulseRadius,
            center = Offset(originP.sx, originP.sy)
        )
        drawCircle(
            color = colors.accentStart,
            radius = 5.5f,
            center = Offset(originP.sx, originP.sy),
            style = Stroke(width = 2.4f)
        )

        // 2. Smooth Gaussian-interpolated 3D terrain mesh quads (back-to-front painter's sort)
        val quads = HeightMapBuilder.buildProjectedQuads(
            grid = grid,
            viewportW = w,
            viewportH = h,
            camera = camera,
            elevationMultiplier = animatedElevation,
            isDarkSurface = colors.isDark
        )

        val wireframeColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        val path = Path()

        for (q in quads) {
            if (q.coverage <= 0.03f) continue
            path.reset()
            path.moveTo(q.x0, q.y0)
            path.lineTo(q.x1, q.y1)
            path.lineTo(q.x2, q.y2)
            path.lineTo(q.x3, q.y3)
            path.close()

            drawPath(path = path, color = Color(q.colorArgb))
            drawPath(path = path, color = wireframeColor, style = Stroke(width = 0.9f))
        }

        // 3. Screen-only overlays: Walked path line (thin white) + custom vector ➤ position arrow
        if (showOverlays) {
            if (pathPoints.size >= 2) {
                val visibleCount = max(2, (pathPoints.size * pathReveal).toInt().coerceAtMost(pathPoints.size))
                val walkPath = Path()
                for (idx in 0 until visibleCount) {
                    val pt = pathPoints[idx]
                    val (surfaceH, _) = HeightMapBuilder.evaluatePoint(pt.x, pt.y, samples)
                    val z = surfaceH * HeightMapBuilder.MAX_BUMP_HEIGHT * animatedElevation + 0.08f
                    val proj = HeightMapBuilder.project3D(pt.x, pt.y, z, cx, cy, worldScale, w, h, camera)
                    if (idx == 0) walkPath.moveTo(proj.sx, proj.sy) else walkPath.lineTo(proj.sx, proj.sy)
                }
                if (!colors.isDark) {
                    drawPath(
                        path = walkPath,
                        color = Color.Black.copy(alpha = 0.45f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                drawPath(
                    path = walkPath,
                    color = Color.White,
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Custom vector ➤ arrow marker at current position pointing along heading in 3D space
            val (currH, _) = HeightMapBuilder.evaluatePoint(currentX, currentY, samples)
            val arrowZ = currH * HeightMapBuilder.MAX_BUMP_HEIGHT * animatedElevation + 0.16f
            val arrowLen = 0.48f
            val arrowWing = 0.30f

            val sinH = sin(animatedHeading)
            val cosH = cos(animatedHeading)

            val tipX = currentX + arrowLen * sinH
            val tipY = currentY + arrowLen * cosH

            val backAngleR = animatedHeading + (145.0 * PI / 180.0).toFloat()
            val backAngleL = animatedHeading - (145.0 * PI / 180.0).toFloat()
            val rX = currentX + arrowWing * sin(backAngleR)
            val rY = currentY + arrowWing * cos(backAngleR)
            val lX = currentX + arrowWing * sin(backAngleL)
            val lY = currentY + arrowWing * cos(backAngleL)

            val notchX = currentX - arrowWing * 0.35f * sinH
            val notchY = currentY - arrowWing * 0.35f * cosH

            val pTip = HeightMapBuilder.project3D(tipX, tipY, arrowZ, cx, cy, worldScale, w, h, camera)
            val pRight = HeightMapBuilder.project3D(rX, rY, arrowZ, cx, cy, worldScale, w, h, camera)
            val pNotch = HeightMapBuilder.project3D(notchX, notchY, arrowZ, cx, cy, worldScale, w, h, camera)
            val pLeft = HeightMapBuilder.project3D(lX, lY, arrowZ, cx, cy, worldScale, w, h, camera)

            // Animated shadow & beacon below ➤ arrow
            val pBase = HeightMapBuilder.project3D(currentX, currentY, arrowZ - 0.12f, cx, cy, worldScale, w, h, camera)
            drawCircle(
                color = Color(0xFFFFB703).copy(alpha = 0.25f),
                radius = pulseRadius * 1.25f,
                center = Offset(pBase.sx, pBase.sy)
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.32f),
                radius = 9f,
                center = Offset(pBase.sx, pBase.sy)
            )

            val arrowShape = Path().apply {
                moveTo(pTip.sx, pTip.sy)
                lineTo(pRight.sx, pRight.sy)
                lineTo(pNotch.sx, pNotch.sy)
                lineTo(pLeft.sx, pLeft.sy)
                close()
            }
            drawPath(path = arrowShape, color = Color(0xFFFFB703))
            drawPath(
                path = arrowShape,
                color = if (colors.isDark) Color.White else Color(0xFF0F172A),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
