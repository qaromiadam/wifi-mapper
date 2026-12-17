package com.example.engine

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class SignalPoint3D(
    val x: Float,
    val y: Float,
    val rssi: Int,
    val score: Float
)

data class Camera3DState(
    val yawDeg: Float = 38f,      // Horizontal orbit angle
    val pitchDeg: Float = 45f,    // Default ~45 degree perspective tilt so bumps are clearly visible
    val zoom: Float = 1.0f,
    val panX: Float = 0f,
    val panY: Float = 0f
)

data class HeightMapGrid(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val cols: Int,
    val rows: Int,
    val cellSize: Float,
    val heights: Array<FloatArray>,   // Normalized score 0..1 (faded to 0 away from samples)
    val weights: Array<FloatArray>    // Coverage confidence 0..1 for fading unwalked floor smoothly
)

data class ProjectedQuad(
    val x0: Float, val y0: Float,
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    val x3: Float, val y3: Float,
    val depth: Float,
    val colorArgb: Int,
    val coverage: Float,
    val heightScore: Float
)

data class ProjectedPoint(
    val sx: Float,
    val sy: Float,
    val depth: Float
)

object HeightMapBuilder {
    const val SIGMA = 0.8f
    const val RADIUS = 2.0f
    const val MAX_BUMP_HEIGHT = 2.4f // World units (meters equivalent visual elevation)
    const val DEFAULT_CELL_SIZE = 0.25f

    /**
     * Normalized RSSI mapping:
     * normalized = clamp((rssi + 90) / 40, 0, 1)
     * -50 dBm or better -> 1.0, -90 dBm or worse -> 0.0
     */
    fun normalizeRssi(rssi: Int): Float = ((rssi + 90f) / 40f).coerceIn(0f, 1f)

    /**
     * Height = normalized * maxBumpHeight
     */
    fun rssiToHeight(rssi: Int, maxBumpHeight: Float = MAX_BUMP_HEIGHT): Float =
        normalizeRssi(rssi) * maxBumpHeight

    /**
     * Continuous 5-stop gradient interpolation:
     * 1.00: Emerald Green (#10b981)
     * 0.75: Light / Lime Green (#84cc16)
     * 0.50: Amber / Orange (#f59e0b)
     * 0.25: Red (#dc2626)
     * 0.00: Dark Red (#991b1b)
     */
    fun scoreToColorArgb(score: Float, shadeFactor: Float = 1.0f, alpha: Int = 255): Int {
        val t = score.coerceIn(0f, 1f)
        val stops = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1.0f)
        val colors = intArrayOf(
            0xFF991B1B.toInt(), // 0.00 Dark Red (Weakest)
            0xFFDC2626.toInt(), // 0.25 Red (Weak)
            0xFFF59E0B.toInt(), // 0.50 Amber / Orange (Medium)
            0xFF84CC16.toInt(), // 0.75 Light / Lime Green (Good / Strong)
            0xFF10B981.toInt()  // 1.00 Emerald Green (Strongest)
        )

        var idx = 0
        while (idx < stops.size - 2 && t > stops[idx + 1]) {
            idx++
        }
        val localT = ((t - stops[idx]) / (stops[idx + 1] - stops[idx])).coerceIn(0f, 1f)
        val c0 = colors[idx]
        val c1 = colors[idx + 1]

        val r = (AndroidColor.red(c0) + (AndroidColor.red(c1) - AndroidColor.red(c0)) * localT) * shadeFactor
        val g = (AndroidColor.green(c0) + (AndroidColor.green(c1) - AndroidColor.green(c0)) * localT) * shadeFactor
        val b = (AndroidColor.blue(c0) + (AndroidColor.blue(c1) - AndroidColor.blue(c0)) * localT) * shadeFactor

        return AndroidColor.argb(
            alpha.coerceIn(0, 255),
            r.toInt().coerceIn(0, 255),
            g.toInt().coerceIn(0, 255),
            b.toInt().coerceIn(0, 255)
        )
    }

    fun scoreToComposeColor(score: Float): Color = Color(scoreToColorArgb(score))

    fun argbToHex(argb: Int): String {
        return String.format("#%02x%02x%02x", AndroidColor.red(argb), AndroidColor.green(argb), AndroidColor.blue(argb))
    }

    /**
     * Gaussian distance-weighted interpolation at point (px, py):
     * h(p) = Sum(h_i * w_i) / Sum(w_i), w_i = exp(-d^2 / (2 * sigma^2)) within radius.
     * Fades height smoothly to flat ground (0) as distance from nearest sample grows.
     */
    fun evaluatePoint(px: Float, py: Float, samples: List<SignalPoint3D>): Pair<Float, Float> {
        if (samples.isEmpty()) return 0f to 0f

        val twoSigmaSq = 2f * SIGMA * SIGMA
        val radiusSq = RADIUS * RADIUS
        var weightedSum = 0f
        var weightTotal = 0f
        var maxWeight = 0f

        for (s in samples) {
            val dx = px - s.x
            val dy = py - s.y
            val d2 = dx * dx + dy * dy
            if (d2 <= radiusSq * 2.25f) { // Soft tail up to 1.5 * radius
                val w = exp((-d2 / twoSigmaSq).toDouble()).toFloat()
                if (w > 1e-4f) {
                    weightedSum += s.score * w
                    weightTotal += w
                    if (w > maxWeight) maxWeight = w
                }
            }
        }

        if (weightTotal <= 1e-5f) return 0f to 0f
        val interpolatedScore = weightedSum / weightTotal
        // Smoothly fade height to flat as distance from nearest sample grows
        val fade = maxWeight.coerceIn(0f, 1f)
        return (interpolatedScore * fade) to fade
    }

    /**
     * Builds an automatically expanding height-map grid covering all walked samples plus padding.
     */
    fun buildGrid(samples: List<SignalPoint3D>, maxCellsPerAxis: Int = 38): HeightMapGrid {
        val pad = 2.2f
        val rawMinX: Float
        val rawMaxX: Float
        val rawMinY: Float
        val rawMaxY: Float

        if (samples.isEmpty()) {
            rawMinX = -3f
            rawMaxX = 3f
            rawMinY = -3f
            rawMaxY = 3f
        } else {
            val minSx = samples.minOf { it.x }
            val maxSx = samples.maxOf { it.x }
            val minSy = samples.minOf { it.y }
            val maxSy = samples.maxOf { it.y }
            val cx = (minSx + maxSx) * 0.5f
            val cy = (minSy + maxSy) * 0.5f
            val halfSpan = max(max(maxSx - minSx, maxSy - minSy) * 0.5f + pad, 3.0f)
            rawMinX = cx - halfSpan
            rawMaxX = cx + halfSpan
            rawMinY = cy - halfSpan
            rawMaxY = cy + halfSpan
        }

        val spanX = rawMaxX - rawMinX
        val spanY = rawMaxY - rawMinY
        val adaptiveCell = max(DEFAULT_CELL_SIZE, max(spanX, spanY) / maxCellsPerAxis)

        val cols = max(12, (spanX / adaptiveCell).toInt().coerceAtMost(maxCellsPerAxis))
        val rows = max(12, (spanY / adaptiveCell).toInt().coerceAtMost(maxCellsPerAxis))

        val heights = Array(rows + 1) { FloatArray(cols + 1) }
        val weights = Array(rows + 1) { FloatArray(cols + 1) }

        for (r in 0..rows) {
            val wy = rawMinY + (r.toFloat() / rows) * spanY
            for (c in 0..cols) {
                val wx = rawMinX + (c.toFloat() / cols) * spanX
                val (h, w) = evaluatePoint(wx, wy, samples)
                heights[r][c] = h
                weights[r][c] = w
            }
        }

        return HeightMapGrid(
            minX = rawMinX,
            maxX = rawMaxX,
            minY = rawMinY,
            maxY = rawMaxY,
            cols = cols,
            rows = rows,
            cellSize = adaptiveCell,
            heights = heights,
            weights = weights
        )
    }

    /**
     * Projects a 3D world point (wx, wy, wz) onto a 2D viewport using true perspective projection.
     */
    fun project3D(
        wx: Float,
        wy: Float,
        wz: Float,
        centerX: Float,
        centerY: Float,
        worldScale: Float,
        viewportW: Float,
        viewportH: Float,
        camera: Camera3DState
    ): ProjectedPoint {
        val nx = (wx - centerX) / worldScale
        val ny = (wy - centerY) / worldScale
        val nz = wz / worldScale

        val yawRad = camera.yawDeg * (PI / 180.0)
        val pitchRad = camera.pitchDeg.coerceIn(12f, 82f) * (PI / 180.0)

        val cosYaw = cos(yawRad).toFloat()
        val sinYaw = sin(yawRad).toFloat()
        val cosPitch = cos(pitchRad).toFloat()
        val sinPitch = sin(pitchRad).toFloat()

        // Rotate around vertical Z axis (yaw)
        val rx = nx * cosYaw - ny * sinYaw
        val ry = nx * sinYaw + ny * cosYaw

        // Tilt by pitch (camera looking down at ~45 degrees)
        val camY = ry * sinPitch - nz * cosPitch
        val camZ = ry * cosPitch + nz * sinPitch

        // Perspective foreshortening
        val cameraDistance = 3.2f
        val depth = (cameraDistance - camZ).coerceAtLeast(0.45f)
        val fovScale = min(viewportW, viewportH) * 0.72f * camera.zoom
        val perspective = fovScale / depth

        val sx = viewportW * 0.5f + camera.panX + rx * perspective
        val sy = viewportH * 0.54f + camera.panY + camY * perspective

        return ProjectedPoint(sx, sy, depth)
    }

    /**
     * Generates back-to-front painter-sorted 3D shaded quads for the terrain surface.
     * Shared across Compose Canvas, Android Bitmap exports (PNG/JPG/PDF/Thumb), and SVG vector polygons.
     */
    fun buildProjectedQuads(
        grid: HeightMapGrid,
        viewportW: Float,
        viewportH: Float,
        camera: Camera3DState,
        elevationMultiplier: Float = 1.0f,
        isDarkSurface: Boolean = true
    ): List<ProjectedQuad> {
        val cx = (grid.minX + grid.maxX) * 0.5f
        val cy = (grid.minY + grid.maxY) * 0.5f
        val worldScale = max(grid.maxX - grid.minX, grid.maxY - grid.minY) * 0.55f

        val spanX = grid.maxX - grid.minX
        val spanY = grid.maxY - grid.minY

        // Pre-project all vertices
        val projected = Array(grid.rows + 1) { r ->
            val wy = grid.minY + (r.toFloat() / grid.rows) * spanY
            Array(grid.cols + 1) { c ->
                val wx = grid.minX + (c.toFloat() / grid.cols) * spanX
                val wz = grid.heights[r][c] * MAX_BUMP_HEIGHT * elevationMultiplier
                project3D(wx, wy, wz, cx, cy, worldScale, viewportW, viewportH, camera)
            }
        }

        // Light vector for realistic 3D shading
        val lx = 0.45f
        val ly = -0.35f
        val lz = 0.82f

        val quads = ArrayList<ProjectedQuad>(grid.rows * grid.cols)

        for (r in 0 until grid.rows) {
            for (c in 0 until grid.cols) {
                val h00 = grid.heights[r][c]
                val h10 = grid.heights[r][c + 1]
                val h11 = grid.heights[r + 1][c + 1]
                val h01 = grid.heights[r + 1][c]

                val w00 = grid.weights[r][c]
                val w10 = grid.weights[r][c + 1]
                val w11 = grid.weights[r + 1][c + 1]
                val w01 = grid.weights[r + 1][c]

                val avgScore = (h00 + h10 + h11 + h01) * 0.25f
                val avgCoverage = (w00 + w10 + w11 + w01) * 0.25f

                val p0 = projected[r][c]
                val p1 = projected[r][c + 1]
                val p2 = projected[r + 1][c + 1]
                val p3 = projected[r + 1][c]

                val avgDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f

                // Compute surface normal for 3D bump lighting
                val dzdx = ((h10 - h00) + (h11 - h01)) * 0.5f * MAX_BUMP_HEIGHT * elevationMultiplier
                val dzdy = ((h01 - h00) + (h11 - h10)) * 0.5f * MAX_BUMP_HEIGHT * elevationMultiplier
                val stepW = spanX / grid.cols
                val nx = -dzdx / stepW
                val ny = -dzdy / stepW
                val nz = 1f
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                val dot = ((nx / nLen) * lx + (ny / nLen) * ly + (nz / nLen) * lz).coerceIn(0f, 1f)
                val shade = 0.62f + 0.44f * dot

                val colorArgb = if (avgCoverage > 0.04f) {
                    val boostedScore = (avgScore / avgCoverage.coerceAtLeast(0.25f)).coerceIn(0f, 1f)
                    val blendedScore = avgScore * 0.65f + boostedScore * 0.35f
                    val alpha = (70 + (avgCoverage * 185).toInt()).coerceIn(65, 255)
                    scoreToColorArgb(blendedScore, shade, alpha)
                } else {
                    if (isDarkSurface) AndroidColor.argb(42, 30, 41, 59)
                    else AndroidColor.argb(48, 203, 213, 225)
                }

                quads.add(
                    ProjectedQuad(
                        x0 = p0.sx, y0 = p0.sy,
                        x1 = p1.sx, y1 = p1.sy,
                        x2 = p2.sx, y2 = p2.sy,
                        x3 = p3.sx, y3 = p3.sy,
                        depth = avgDepth,
                        colorArgb = colorArgb,
                        coverage = avgCoverage,
                        heightScore = avgScore
                    )
                )
            }
        }

        // Painter's algorithm: farthest depth drawn first, nearest drawn last
        quads.sortByDescending { it.depth }
        return quads
    }
}
