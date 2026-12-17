package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.WifiSampleEntity
import com.example.data.WifiSessionEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

class ExportManager(private val context: Context) {

    private fun getFormattedFileName(ssid: String, ext: String): String {
        val sanitizedSsid = ssid.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "WiFi" }
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "WiFiMap_${sanitizedSsid}_$timestamp.$ext"
    }

    private fun saveToAppAndDownloads(
        fileName: String,
        subDir: String = "WiFiMapper",
        writeAction: (OutputStream) -> Unit
    ): File? {
        var internalFile: File? = null
        try {
            val dir = File(context.filesDir, subDir)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { writeAction(it) }
            internalFile = outFile
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Also export to public Downloads/WiFiMapper/ via MediaStore on API 29+ (or legacy dir on API 26-28)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, getMimeType(fileName))
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subDir")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { writeAction(it) }
                }
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsDir, subDir)
                if (!targetDir.exists()) targetDir.mkdirs()
                val legacyFile = File(targetDir, fileName)
                FileOutputStream(legacyFile).use { writeAction(it) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return internalFile
    }

    private fun getMimeType(fileName: String): String = when {
        fileName.endsWith(".png", true) -> "image/png"
        fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
        fileName.endsWith(".svg", true) -> "image/svg+xml"
        fileName.endsWith(".pdf", true) -> "application/pdf"
        fileName.endsWith(".csv", true) -> "text/csv"
        else -> "application/octet-stream"
    }

    fun exportPng(session: WifiSessionEntity, samples: List<WifiSampleEntity>): File? {
        val fileName = getFormattedFileName(session.ssid, "png")
        val bitmap = renderClean3DMapBitmap(samples, width = 1400, height = 1050)
        return saveToAppAndDownloads(fileName) { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    fun exportJpg(session: WifiSessionEntity, samples: List<WifiSampleEntity>): File? {
        val fileName = getFormattedFileName(session.ssid, "jpg")
        val bitmap = renderClean3DMapBitmap(samples, width = 1400, height = 1050)
        return saveToAppAndDownloads(fileName) { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
    }

    /**
     * True vector SVG file projecting the 3D floor grid and shaded 3D height-map bumps
     * as filled polygons (NO embedded bitmap, NO walked path line, NO ➤ position arrow).
     */
    fun exportSvg(session: WifiSessionEntity, samples: List<WifiSampleEntity>): File? {
        val fileName = getFormattedFileName(session.ssid, "svg")
        val svgContent = generateClean3DSvg(samples, width = 1200f, height = 900f)
        return saveToAppAndDownloads(fileName) { out ->
            out.write(svgContent.toByteArray(Charsets.UTF_8))
        }
    }

    fun exportCsv(session: WifiSessionEntity, samples: List<WifiSampleEntity>): File? {
        val fileName = getFormattedFileName(session.ssid, "csv")
        val sb = StringBuilder().apply {
            append("x,y,ssid,bssid,rssi_dbm,score,time\n")
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            for (s in samples) {
                val safeSsid = s.ssid.replace(",", " ")
                append("${s.x},${s.y},$safeSsid,${s.bssid},${s.rssi},${"%.3f".format(Locale.US, s.score)},${isoFormat.format(Date(s.timestamp))}\n")
            }
        }
        return saveToAppAndDownloads(fileName) { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * 4-Page A4 Portrait PDF Report:
     * Page 1: High-res 3D perspective height-map (no path, no arrow), session name, date.
     * Page 2: Run summary stats.
     * Page 3: Continuous color gradient legend with dBm ranges.
     * Page 4: Sample data table (time, x, y, RSSI, score).
     */
    fun exportPdf(session: WifiSessionEntity, samples: List<WifiSampleEntity>): File? {
        val fileName = getFormattedFileName(session.ssid, "pdf")
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pageW = 595
        val pageH = 842

        // --- PAGE 1: 3D Map + Header ---
        val page1 = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val c1 = page1.canvas
        c1.drawColor(Color.parseColor("#060A14"))

        paint.color = Color.parseColor("#3A86FF")
        paint.textSize = 11f
        paint.isFakeBoldText = true
        c1.drawText("WI-FI MAPPER 3D REPORT", 40f, 48f, paint)

        paint.color = Color.WHITE
        paint.textSize = 22f
        c1.drawText(session.title, 40f, 78f, paint)

        paint.color = Color.parseColor("#94A3B8")
        paint.textSize = 12f
        paint.isFakeBoldText = false
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(session.startTime))
        c1.drawText("SSID: ${session.ssid}   |   Date: $dateStr", 40f, 102f, paint)

        val mapBitmap = renderClean3DMapBitmap(samples, width = 515, height = 560)
        c1.drawBitmap(mapBitmap, 40f, 130f, null)

        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        c1.drawText("Page 1 of 4 • 3D Signal Strength Topography (Clean Export)", 40f, 804f, paint)
        document.finishPage(page1)

        // --- PAGE 2: Run Summary ---
        val page2 = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 2).create())
        val c2 = page2.canvas
        c2.drawColor(Color.parseColor("#060A14"))

        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.isFakeBoldText = true
        c2.drawText("Run Summary", 40f, 72f, paint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        c2.drawRoundRect(40f, 100f, 555f, 520f, 18f, 18f, cardPaint)
        c2.drawRoundRect(40f, 100f, 555f, 520f, 18f, 18f, borderPaint)

        val durationSec = session.durationMs / 1000
        val rows = listOf(
            "Start Time" to SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(session.startTime)),
            "Duration" to "${durationSec / 60}m ${durationSec % 60}s",
            "Samples Recorded" to "${session.sampleCount}",
            "Estimated Path Length" to "%.2f meters".format(Locale.US, session.pathLength),
            "Network SSID" to session.ssid,
            "Access Point BSSID" to session.bssid,
            "Strongest Reading" to "${session.maxRssi} dBm",
            "Weakest Reading" to "${session.minRssi} dBm",
            "Average RSSI" to "%.1f dBm".format(Locale.US, session.avgRssi)
        )

        var y2 = 142f
        for ((label, value) in rows) {
            paint.color = Color.parseColor("#94A3B8")
            paint.textSize = 13f
            paint.isFakeBoldText = false
            c2.drawText(label, 64f, y2, paint)

            paint.color = Color.WHITE
            paint.isFakeBoldText = true
            c2.drawText(value, 280f, y2, paint)

            y2 += 42f
        }

        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        paint.isFakeBoldText = false
        c2.drawText("Page 2 of 4 • Session Metrics", 40f, 804f, paint)
        document.finishPage(page2)

        // --- PAGE 3: Color Gradient Legend ---
        val page3 = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 3).create())
        val c3 = page3.canvas
        c3.drawColor(Color.parseColor("#060A14"))

        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.isFakeBoldText = true
        c3.drawText("Signal Strength Color & Elevation Legend", 40f, 72f, paint)

        // Continuous gradient bar
        val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                40f, 120f, 40f, 420f,
                intArrayOf(
                    Color.parseColor("#10b981"),
                    Color.parseColor("#84cc16"),
                    Color.parseColor("#f59e0b"),
                    Color.parseColor("#dc2626"),
                    Color.parseColor("#991b1b")
                ),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c3.drawRoundRect(40f, 120f, 92f, 420f, 12f, 12f, gradPaint)

        val legendStops = listOf(
            Triple("Strongest (Score 1.00)", "-50 dBm or better", "Emerald green • Tallest peak elevation"),
            Triple("Good / Strong (Score 0.75)", "-60 dBm", "Light green • High elevation bump"),
            Triple("Medium (Score 0.50)", "-70 dBm", "Amber / orange • Mid-level elevation"),
            Triple("Weak (Score 0.25)", "-80 dBm", "Red • Low surface rise"),
            Triple("Weakest (Score 0.00)", "-90 dBm or worse", "Dark red • Flat ground level")
        )
        var y3 = 136f
        for ((title, dbm, heightDesc) in legendStops) {
            paint.color = Color.WHITE
            paint.textSize = 14f
            paint.isFakeBoldText = true
            c3.drawText(title, 114f, y3, paint)

            paint.color = Color.parseColor("#94A3B8")
            paint.textSize = 12f
            paint.isFakeBoldText = false
            c3.drawText("$dbm  •  $heightDesc", 114f, y3 + 18f, paint)
            y3 += 70f
        }

        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        c3.drawText("Page 3 of 4 • Continuous Color & Height Scale", 40f, 804f, paint)
        document.finishPage(page3)

        // --- PAGE 4: Sample Data Table ---
        val page4 = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 4).create())
        val c4 = page4.canvas
        c4.drawColor(Color.parseColor("#060A14"))

        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.isFakeBoldText = true
        c4.drawText("Sample Data Table", 40f, 72f, paint)

        paint.color = Color.parseColor("#3A86FF")
        paint.textSize = 11f
        var y4 = 112f
        c4.drawText("TIME", 40f, y4, paint)
        c4.drawText("X (m)", 150f, y4, paint)
        c4.drawText("Y (m)", 230f, y4, paint)
        c4.drawText("RSSI (dBm)", 310f, y4, paint)
        c4.drawText("SCORE", 430f, y4, paint)
        y4 += 12f
        c4.drawLine(40f, y4, 555f, y4, borderPaint)
        y4 += 20f

        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        paint.isFakeBoldText = false
        for (s in samples.take(30)) {
            paint.color = Color.WHITE
            c4.drawText(timeFmt.format(Date(s.timestamp)), 40f, y4, paint)
            c4.drawText("%.2f".format(Locale.US, s.x), 150f, y4, paint)
            c4.drawText("%.2f".format(Locale.US, s.y), 230f, y4, paint)
            paint.color = HeightMapBuilder.scoreToColorArgb(s.score)
            c4.drawText("${s.rssi} dBm", 310f, y4, paint)
            paint.color = Color.parseColor("#94A3B8")
            c4.drawText("%.2f".format(Locale.US, s.score), 430f, y4, paint)
            y4 += 21f
        }

        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        c4.drawText("Page 4 of 4 • Showing ${minOf(samples.size, 30)} of ${samples.size} samples", 40f, 804f, paint)
        document.finishPage(page4)

        val file = saveToAppAndDownloads(fileName) { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    fun renderThumbnail(sessionId: Long, samples: List<WifiSampleEntity>): String {
        val fileName = "thumb_${sessionId}_${System.currentTimeMillis()}.png"
        val bitmap = renderClean3DMapBitmap(samples, width = 280, height = 220)
        val dir = File(context.filesDir, "thumbnails")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 88, out)
        }
        return file.absolutePath
    }

    /**
     * Clean 3D perspective height-map bitmap renderer (NO walked path line, NO ➤ arrow).
     */
    fun renderClean3DMapBitmap(
        samples: List<WifiSampleEntity>,
        width: Int = 1200,
        height: Int = 900
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#060A14"))

        val points = samples.map { SignalPoint3D(it.x, it.y, it.rssi, it.score) }
        val grid = HeightMapBuilder.buildGrid(points, maxCellsPerAxis = 32)
        val camera = Camera3DState(yawDeg = 38f, pitchDeg = 45f, zoom = 1.05f)

        val cx = (grid.minX + grid.maxX) * 0.5f
        val cy = (grid.minY + grid.maxY) * 0.5f
        val worldScale = max(grid.maxX - grid.minX, grid.maxY - grid.minY) * 0.55f

        // Draw floor grid
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 51, 65, 85)
            strokeWidth = (width / 600f).coerceAtLeast(1f)
            style = Paint.Style.STROKE
        }
        val gridSteps = 10
        val spanX = grid.maxX - grid.minX
        val spanY = grid.maxY - grid.minY
        for (i in 0..gridSteps) {
            val t = i.toFloat() / gridSteps
            val gx = grid.minX + t * spanX
            val p0 = HeightMapBuilder.project3D(gx, grid.minY, 0f, cx, cy, worldScale, width.toFloat(), height.toFloat(), camera)
            val p1 = HeightMapBuilder.project3D(gx, grid.maxY, 0f, cx, cy, worldScale, width.toFloat(), height.toFloat(), camera)
            canvas.drawLine(p0.sx, p0.sy, p1.sx, p1.sy, floorPaint)

            val gy = grid.minY + t * spanY
            val q0 = HeightMapBuilder.project3D(grid.minX, gy, 0f, cx, cy, worldScale, width.toFloat(), height.toFloat(), camera)
            val q1 = HeightMapBuilder.project3D(grid.maxX, gy, 0f, cx, cy, worldScale, width.toFloat(), height.toFloat(), camera)
            canvas.drawLine(q0.sx, q0.sy, q1.sx, q1.sy, floorPaint)
        }

        // Draw shaded 3D mesh quads (painter's sorted)
        val quads = HeightMapBuilder.buildProjectedQuads(
            grid = grid,
            viewportW = width.toFloat(),
            viewportH = height.toFloat(),
            camera = camera,
            elevationMultiplier = 1f,
            isDarkSurface = true
        )

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val wirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(38, 255, 255, 255)
            strokeWidth = (width / 900f).coerceAtLeast(0.75f)
        }
        val path = Path()

        for (q in quads) {
            if (q.coverage <= 0.03f) continue
            path.reset()
            path.moveTo(q.x0, q.y0)
            path.lineTo(q.x1, q.y1)
            path.lineTo(q.x2, q.y2)
            path.lineTo(q.x3, q.y3)
            path.close()
            fillPaint.color = q.colorArgb
            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, wirePaint)
        }

        return bitmap
    }

    /**
     * Generates a true vector SVG of the projected 3D floor grid and height-map polygons.
     */
    private fun generateClean3DSvg(
        samples: List<WifiSampleEntity>,
        width: Float = 1200f,
        height: Float = 900f
    ): String {
        val points = samples.map { SignalPoint3D(it.x, it.y, it.rssi, it.score) }
        val grid = HeightMapBuilder.buildGrid(points, maxCellsPerAxis = 28)
        val camera = Camera3DState(yawDeg = 38f, pitchDeg = 45f, zoom = 1.05f)

        val cx = (grid.minX + grid.maxX) * 0.5f
        val cy = (grid.minY + grid.maxY) * 0.5f
        val worldScale = max(grid.maxX - grid.minX, grid.maxY - grid.minY) * 0.55f

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"${width.toInt()}\" height=\"${height.toInt()}\" viewBox=\"0 0 ${width.toInt()} ${height.toInt()}\">\n")
        sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#060A14\"/>\n")

        // Vector floor grid
        sb.append("<g stroke=\"#334155\" stroke-opacity=\"0.5\" stroke-width=\"1.2\">\n")
        val gridSteps = 10
        val spanX = grid.maxX - grid.minX
        val spanY = grid.maxY - grid.minY
        for (i in 0..gridSteps) {
            val t = i.toFloat() / gridSteps
            val gx = grid.minX + t * spanX
            val p0 = HeightMapBuilder.project3D(gx, grid.minY, 0f, cx, cy, worldScale, width, height, camera)
            val p1 = HeightMapBuilder.project3D(gx, grid.maxY, 0f, cx, cy, worldScale, width, height, camera)
            sb.append(String.format(Locale.US, "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\"/>\n", p0.sx, p0.sy, p1.sx, p1.sy))

            val gy = grid.minY + t * spanY
            val q0 = HeightMapBuilder.project3D(grid.minX, gy, 0f, cx, cy, worldScale, width, height, camera)
            val q1 = HeightMapBuilder.project3D(grid.maxX, gy, 0f, cx, cy, worldScale, width, height, camera)
            sb.append(String.format(Locale.US, "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\"/>\n", q0.sx, q0.sy, q1.sx, q1.sy))
        }
        sb.append("</g>\n")

        // Vector filled 3D surface polygons
        val quads = HeightMapBuilder.buildProjectedQuads(grid, width, height, camera, 1f, true)
        sb.append("<g stroke=\"#ffffff\" stroke-opacity=\"0.14\" stroke-width=\"0.7\">\n")
        for (q in quads) {
            if (q.coverage <= 0.03f) continue
            val hex = HeightMapBuilder.argbToHex(q.colorArgb)
            val opacity = (Color.alpha(q.colorArgb) / 255f).coerceIn(0.2f, 1f)
            sb.append(
                String.format(
                    Locale.US,
                    "<polygon points=\"%.1f,%.1f %.1f,%.1f %.1f,%.1f %.1f,%.1f\" fill=\"%s\" fill-opacity=\"%.2f\"/>\n",
                    q.x0, q.y0, q.x1, q.y1, q.x2, q.y2, q.x3, q.y3, hex, opacity
                )
            )
        }
        sb.append("</g>\n</svg>\n")
        return sb.toString()
    }
}
