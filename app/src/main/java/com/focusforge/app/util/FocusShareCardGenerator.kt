package com.focusforge.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.focusforge.app.R
import com.focusforge.app.data.model.Session
import com.focusforge.app.data.model.SessionType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ShareTimeframe(val label: String, val heroTitle: String, val reportTitle: String) {
    TODAY("Today", "TODAY'S FOCUS TIME", "Daily Focus Report"),
    WEEK_7("7 Days", "7-DAY FOCUS TIME", "Weekly Focus Report")
}

data class ShareCardOptions(
    val timeframe: ShareTimeframe = ShareTimeframe.TODAY,
    val showName: Boolean = true,
    val showSections: Boolean = true,
    val showStreaks: Boolean = true,
    val showTimeBlocks: Boolean = true,
    val showTasks: Boolean = true,
    val showActivities: Boolean = true,
    val showWeeklyTotal: Boolean = true,
    val showRating: Boolean = true
)

/**
 * Generates a high-resolution (1080x1350) social-ready FocusForge report card
 * with optional user background photo, logo, user's name, timeframe stats, and selected journeys.
 */
object FocusShareCardGenerator {

    private const val APP_DEEP_LINK = "koorvaal://open"
    private const val APP_INSTALL_URL = "https://github.com/vijaytn-in008/KoorVaal/releases"

    fun decodePhotoFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val targetW = 1080
                    val sample = (info.size.width / targetW).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            raw
        } catch (_: Exception) {
            null
        }
    }

    fun generateBitmap(
        context: Context,
        userName: String,
        heroTotalMinutes: Int,
        heroDeepMinutes: Int,
        heroShallowMinutes: Int,
        weekTotalMinutes: Int,
        weekDeepMinutes: Int,
        selectedSessions: List<Session>,
        options: ShareCardOptions = ShareCardOptions(),
        backgroundPhoto: Bitmap? = null,
        currentStreakDays: Int = 0,
        longestStreakDays: Int = 0,
        completedBlocksCount: Int = 0,
        completedTaskTitles: List<String> = emptyList(),
        activeActivityNames: List<String> = emptyList(),
        transparentBackground: Boolean = false
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val deepWorkRatio = if (heroTotalMinutes > 0) heroDeepMinutes.toFloat() / heroTotalMinutes.toFloat() else 0f

        // 1. Background: Transparent Video Scrim OR User's Photo OR Sanctuary Gradient
        if (transparentBackground) {
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(
                        Color.argb(120, 11, 19, 36),
                        Color.argb(95, 15, 23, 42),
                        Color.argb(145, 11, 19, 36)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        } else if (backgroundPhoto != null) {
            val scale = maxOf(
                width.toFloat() / backgroundPhoto.width.toFloat(),
                height.toFloat() / backgroundPhoto.height.toFloat()
            )
            val scaledW = backgroundPhoto.width * scale
            val scaledH = backgroundPhoto.height * scale
            val left = (width - scaledW) / 2f
            val top = (height - scaledH) / 2f
            val destRect = RectF(left, top, left + scaledW, top + scaledH)
            canvas.drawBitmap(backgroundPhoto, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            // Dark translucent scrim so glass cards remain crisp & readable
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(
                        Color.argb(175, 11, 19, 36),
                        Color.argb(150, 15, 23, 42),
                        Color.argb(200, 11, 19, 36)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.parseColor("#0B1324"),
                        Color.parseColor("#0F2420"),
                        Color.parseColor("#0F172A")
                    ),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.RadialGradient(
                    width * 0.8f, 140f, 480f,
                    intArrayOf(Color.argb(65, 16, 185, 129), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(width * 0.8f, 140f, 480f, glowPaint)
        }

        val pad = 72f

        // 2. Brand Header with App Logo
        val logoSize = 84
        val logoRect = RectF(pad, 72f, pad + logoSize, 72f + logoSize)
        val clipPath = Path().apply { addOval(logoRect, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.let { bg ->
            bg.setBounds(logoRect.left.toInt(), logoRect.top.toInt(), logoRect.right.toInt(), logoRect.bottom.toInt())
            bg.draw(canvas)
        }
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.let { fg ->
            val inset = -14
            fg.setBounds(
                logoRect.left.toInt() + inset,
                logoRect.top.toInt() + inset,
                logoRect.right.toInt() - inset,
                logoRect.bottom.toInt() - inset
            )
            fg.draw(canvas)
        }
        canvas.restore()

        val logoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#34D399")
        }
        canvas.drawOval(logoRect, logoBorder)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            textSize = 30f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("KOORVAAL", pad + logoSize + 24f, 108f, brandPaint)

        val dateStr = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(Date())
        val subBrandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(dateStr, pad + logoSize + 24f, 144f, subBrandPaint)

        // 3. User Name Headline
        val displayUser = if (options.showName) userName.trim() else ""
        val titleText = if (displayUser.isNotEmpty()) "$displayUser's ${options.timeframe.reportTitle}" else options.timeframe.reportTitle
        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(titleText, pad, 248f, headlinePaint)

        // 4. Hero Glass Card (Focus Time + Deep/Shallow Split)
        val heroRect = RectF(pad, 292f, width - pad, 650f)
        drawGlassCard(canvas, heroRect, Color.parseColor("#10B981"))

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6EE7B7")
            textSize = 26f
            letterSpacing = 0.12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(options.timeframe.heroTitle, heroRect.left + 44f, heroRect.top + 66f, labelPaint)

        val heroTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 112f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(TimeUtils.formatMinutesToDuration(heroTotalMinutes), heroRect.left + 44f, heroRect.top + 190f, heroTimePaint)

        // Progress Track
        val barLeft = heroRect.left + 44f
        val barRight = heroRect.right - 44f
        val barTop = heroRect.top + 236f
        val barBottom = barTop + 20f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 255, 255, 255) }
        canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barBottom), 10f, 10f, trackPaint)

        val clampedRatio = deepWorkRatio.coerceIn(0f, 1f)
        if (heroTotalMinutes > 0) {
            val splitX = barLeft + (barRight - barLeft) * clampedRatio
            if (clampedRatio > 0f) {
                val deepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#34D399") }
                canvas.drawRoundRect(RectF(barLeft, barTop, splitX, barBottom), 10f, 10f, deepPaint)
            }
            if (clampedRatio < 1f) {
                val shallowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
                canvas.drawRoundRect(RectF(splitX, barTop, barRight, barBottom), 10f, 10f, shallowPaint)
            }
        }

        val deepLegendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7F3D0")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val shallowLegendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCD34D")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "Deep: ${TimeUtils.formatMinutesToDuration(heroDeepMinutes)} (${(clampedRatio * 100).toInt()}%)",
            barLeft,
            barBottom + 54f,
            deepLegendPaint
        )
        canvas.drawText(
            "Shallow: ${TimeUtils.formatMinutesToDuration(heroShallowMinutes)}",
            barRight,
            barBottom + 54f,
            shallowLegendPaint
        )

        // 5. Two-Column Stats Row
        val gap = 28f
        val colWidth = (width - pad * 2 - gap) / 2f
        val leftStatRect = RectF(pad, 686f, pad + colWidth, 886f)
        val rightStatRect = RectF(pad + colWidth + gap, 686f, width - pad, 886f)

        drawGlassCard(canvas, leftStatRect, Color.parseColor("#34D399"))
        drawGlassCard(canvas, rightStatRect, Color.parseColor("#F59E0B"))

        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 24f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 26f
        }

        val avgRating = when {
            !options.showRating -> "Completed blocks"
            selectedSessions.isNotEmpty() -> String.format(Locale.getDefault(), "%.1f ★ avg focus", selectedSessions.map { it.focusRating }.average())
            else -> "Ready to forge"
        }
        if (options.showTimeBlocks && completedBlocksCount > 0 && !options.showSections) {
            canvas.drawText("TIME BLOCKS", leftStatRect.left + 36f, leftStatRect.top + 56f, statLabelPaint)
            canvas.drawText("$completedBlocksCount", leftStatRect.left + 36f, leftStatRect.top + 122f, statValPaint)
            canvas.drawText("completed (${options.timeframe.label.lowercase()})", leftStatRect.left + 36f, leftStatRect.top + 168f, statSubPaint)
        } else {
            canvas.drawText("SHARED SESSIONS", leftStatRect.left + 36f, leftStatRect.top + 56f, statLabelPaint)
            canvas.drawText("${selectedSessions.size}", leftStatRect.left + 36f, leftStatRect.top + 122f, statValPaint)
            val subText = if (options.showTimeBlocks && completedBlocksCount > 0) {
                "$completedBlocksCount block(s) done"
            } else {
                avgRating
            }
            canvas.drawText(subText, leftStatRect.left + 36f, leftStatRect.top + 168f, statSubPaint)
        }

        if (options.showStreaks) {
            val tierLabel = when {
                currentStreakDays >= 100 -> "CENTURY CROWN"
                currentStreakDays >= 30 -> "VERDANT MASTERY"
                currentStreakDays >= 7 -> "TWIN BLAZE"
                currentStreakDays >= 1 -> "EMERALD SPARK"
                else -> "DEEP STREAK"
            }
            canvas.drawText(tierLabel, rightStatRect.left + 36f, rightStatRect.top + 56f, statLabelPaint)
            // Draw glowing emerald flame vector on the right of the stat card
            val flameCx = rightStatRect.right - 72f
            val flameTop = rightStatRect.top + 48f
            val flameBot = rightStatRect.top + 148f
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.RadialGradient(
                    flameCx, (flameTop + flameBot) / 2f, 58f,
                    intArrayOf(Color.parseColor("#6610B981"), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(flameCx, (flameTop + flameBot) / 2f, 58f, glowPaint)
            val flamePath = android.graphics.Path().apply {
                moveTo(flameCx, flameTop)
                cubicTo(flameCx + 36f, flameTop + 32f, flameCx + 40f, flameTop + 72f, flameCx, flameBot)
                cubicTo(flameCx - 40f, flameTop + 72f, flameCx - 36f, flameTop + 32f, flameCx, flameTop)
                close()
            }
            val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    flameCx, flameTop, flameCx, flameBot,
                    Color.parseColor("#6EE7B7"), Color.parseColor("#047857"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(flamePath, flamePaint)
            val corePath = android.graphics.Path().apply {
                moveTo(flameCx, flameTop + 36f)
                cubicTo(flameCx + 16f, flameTop + 54f, flameCx + 16f, flameTop + 80f, flameCx, flameBot - 8f)
                cubicTo(flameCx - 16f, flameTop + 80f, flameCx - 16f, flameTop + 54f, flameCx, flameTop + 36f)
                close()
            }
            canvas.drawPath(corePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFDF5") })
            canvas.drawText("${currentStreakDays}d", rightStatRect.left + 36f, rightStatRect.top + 122f, statValPaint)
            canvas.drawText("Best: ${longestStreakDays}d • Deep & Activity", rightStatRect.left + 36f, rightStatRect.top + 168f, statSubPaint)
        } else if (options.showWeeklyTotal) {
            canvas.drawText("7-DAY FOCUS", rightStatRect.left + 36f, rightStatRect.top + 56f, statLabelPaint)
            canvas.drawText(TimeUtils.formatMinutesToDuration(weekTotalMinutes), rightStatRect.left + 36f, rightStatRect.top + 122f, statValPaint)
            canvas.drawText("${TimeUtils.formatMinutesToDuration(weekDeepMinutes)} deep", rightStatRect.left + 36f, rightStatRect.top + 168f, statSubPaint)
        } else {
            canvas.drawText("DEEP WORK RATIO", rightStatRect.left + 36f, rightStatRect.top + 56f, statLabelPaint)
            canvas.drawText("${(clampedRatio * 100).toInt()}%", rightStatRect.left + 36f, rightStatRect.top + 122f, statValPaint)
            canvas.drawText("in ${options.timeframe.label.lowercase()}", rightStatRect.left + 36f, rightStatRect.top + 168f, statSubPaint)
        }

        // 6. Session / Tasks / Activities Highlights Card
        val listRect = RectF(pad, 922f, width - pad, 1220f)
        drawGlassCard(canvas, listRect, Color.parseColor("#64748B"))
        canvas.drawText("HIGHLIGHTS", listRect.left + 36f, listRect.top + 54f, statLabelPaint)

        val highlightRows = buildList<Triple<String, String, Int>> {
            if (options.showSections || options.showTimeBlocks) {
                val grouped = selectedSessions.groupBy { it.subject }
                grouped.entries.forEach { (subject, list) ->
                    val mins = list.sumOf { it.durationMin }
                    val isDeep = list.any { it.type == SessionType.DEEP }
                    val color = if (isDeep) Color.parseColor("#34D399") else Color.parseColor("#F59E0B")
                    add(Triple(subject, TimeUtils.formatMinutesToDuration(mins), color))
                }
            }
            if (options.showTasks && completedTaskTitles.isNotEmpty()) {
                completedTaskTitles.forEach { taskTitle ->
                    add(Triple("✓ $taskTitle", "Task", Color.parseColor("#60A5FA")))
                }
            }
            if (options.showActivities && activeActivityNames.isNotEmpty()) {
                activeActivityNames.forEach { actName ->
                    add(Triple("★ $actName", "Activity", Color.parseColor("#A78BFA")))
                }
            }
        }

        if (highlightRows.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 30f
            }
            val msg = if (!options.showSections && !options.showTasks && !options.showActivities) {
                "${selectedSessions.size} session(s) • $completedBlocksCount block(s) completed"
            } else {
                "Select sessions, tasks or activities to highlight."
            }
            canvas.drawText(msg, listRect.left + 36f, listRect.top + 140f, emptyPaint)
        } else {
            val maxVisibleRows = 7
            val visibleRows = if (highlightRows.size > maxVisibleRows) {
                highlightRows.take(maxVisibleRows - 1) + Triple(
                    "+${highlightRows.size - (maxVisibleRows - 1)} more item(s) completed",
                    "${highlightRows.size} total",
                    Color.parseColor("#34D399")
                )
            } else {
                highlightRows
            }
            val rowNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (visibleRows.size > 4) 22f else 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rowDurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                textSize = if (visibleRows.size > 4) 21f else 25f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val rowStep = if (visibleRows.size > 4) 32f else 48f
            visibleRows.forEachIndexed { idx, (label, rightVal, dotColor) ->
                val y = listRect.top + 88f + idx * rowStep
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
                canvas.drawCircle(listRect.left + 44f, y - 8f, 6f, dotPaint)

                val trimmed = if (label.length > 36) label.take(35) + "…" else label
                canvas.drawText(trimmed, listRect.left + 66f, y, rowNamePaint)
                canvas.drawText(rightVal, listRect.right - 36f, y, rowDurPaint)
            }
        }

        // 7. Capabilities Strip + Footer with App Link
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6EE7B7")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("🛡 App & DNS Shield   •   ⏱ Focus Timer   •   📅 Smart Blocks & Streaks", width / 2f, 1254f, capPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Open KoorVaal: $APP_DEEP_LINK • github.com/vijaytn-in008/KoorVaal", width / 2f, 1296f, footerPaint)

        return bitmap
    }

    private fun drawGlassCard(canvas: Canvas, rect: RectF, accentColor: Int) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(48, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    Color.argb(26, 255, 255, 255),
                    Color.argb(32, 15, 23, 42)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 32f, 32f, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(120, 255, 255, 255),
                    Color.argb(150, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    Color.argb(40, 255, 255, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 32f, 32f, borderPaint)
    }

    fun shareBitmap(context: Context, bitmap: Bitmap, summaryText: String? = null) {
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(sharedDir, "focusforge_daily_report.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val caption = buildString {
            if (!summaryText.isNullOrBlank()) {
                appendLine(summaryText)
            } else {
                appendLine("Forged my focus today with KoorVaal!")
            }
            appendLine("Open in KoorVaal: $APP_DEEP_LINK")
            append("Get KoorVaal: $APP_INSTALL_URL")
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Focus Report"))
    }

    fun shareVideoClip(context: Context, videoFile: File, summaryText: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", videoFile)
        val caption = buildString {
            if (summaryText.isNotBlank()) {
                appendLine(summaryText)
            }
            appendLine("Open in KoorVaal: $APP_DEEP_LINK")
            append("Get KoorVaal: $APP_INSTALL_URL")
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Focus Clip"))
    }
}
