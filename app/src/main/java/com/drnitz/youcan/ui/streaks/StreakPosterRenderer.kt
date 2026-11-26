package com.drnitz.youcan.ui.streaks

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StreakInsightsSnapshot
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class StreakPosterStyle(val label: String) {
    FLAME_HERO("Flame"),
    MATRIX_30D("30d Grid"),
    WEEKLY_MOMENTUM("Momentum")
}

enum class StreakPosterFormat(val label: String, val widthPx: Int, val heightPx: Int) {
    POST_4_5("4:5 Post", 1080, 1350),
    STORY_9_16("9:16 Story", 1080, 1920)
}

data class StreakPosterConfig(
    val style: StreakPosterStyle = StreakPosterStyle.FLAME_HERO,
    val format: StreakPosterFormat = StreakPosterFormat.STORY_9_16,
    val darkSurface: Boolean = false,
    val hideMinutes: Boolean = false,
    val showWeekUnit: Boolean = false
)

/**
 * Generates crisp 1080px-wide social share PNG posters using native Android Canvas
 * and saves them into cacheDir/shared_cards for zero-permission FileProvider sharing.
 */
object StreakPosterRenderer {

    suspend fun renderAndSavePosterUri(
        context: Context,
        streakData: StreakData,
        insights: StreakInsightsSnapshot,
        config: StreakPosterConfig
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderPosterBitmap(streakData, insights, config)
            val dir = File(context.cacheDir, "shared_cards").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "youcan_streak_card.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            bitmap.recycle()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    private fun renderPosterBitmap(
        streakData: StreakData,
        insights: StreakInsightsSnapshot,
        config: StreakPosterConfig
    ): Bitmap {
        val w = config.format.widthPx.toFloat()
        val h = config.format.heightPx.toFloat()
        val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgTop = if (config.darkSurface) 0xFF0E1318.toInt() else 0xFFFBF9F6.toInt()
        val bgBottom = if (config.darkSurface) 0xFF161F28.toInt() else 0xFFF2EDE6.toInt()
        val cardBg = if (config.darkSurface) 0xFF1C2630.toInt() else 0xFFFFFFFF.toInt()
        val badgeBg = if (config.darkSurface) 0xFF2D2719.toInt() else 0xFFFEF6DC.toInt()
        val textPrimary = if (config.darkSurface) 0xFFF8FAFC.toInt() else 0xFF151922.toInt()
        val textMuted = if (config.darkSurface) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
        val borderStroke = if (config.darkSurface) 0x26FFFFFF else 0x1A0F172A
        val accentStart = 0xFFFF9A3C.toInt()
        val accentEnd = 0xFFFF6E30.toInt()
        val goldColor = 0xFFE09F1F.toInt()
        val positiveColor = 0xFF16A34A.toInt()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h, bgTop, bgBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Inner framed poster surface
        val pad = 72f
        val innerRect = RectF(pad, pad, w - pad, h - pad)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.darkSurface) 0xFF131A22.toInt() else 0xFFFFFFFF.toInt()
        }
        canvas.drawRoundRect(innerRect, 64f, 64f, framePaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = borderStroke
        }
        canvas.drawRoundRect(innerRect, 64f, 64f, borderPaint)

        val centerX = w / 2f
        val isStory = config.format == StreakPosterFormat.STORY_9_16
        var cursorY = if (isStory) 240f else 175f

        when (config.style) {
            StreakPosterStyle.FLAME_HERO -> {
                // 1. Halo + Flame Vector
                drawFlamePosterEmblem(canvas, centerX, cursorY, 92f, if (config.darkSurface) 0xFF131A22.toInt() else 0xFFFFFFFF.toInt(), accentStart, accentEnd, borderStroke)
                cursorY += 235f

                // 2. Oversized Streak Count & Label
                val countValue = if (config.showWeekUnit) insights.currentWeekStreakCount else streakData.currentStreak
                val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textPrimary
                    textSize = 152f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("$countValue", centerX, cursorY, heroPaint)
                cursorY += 68f

                val unitTitle = if (config.showWeekUnit) "Week Focus Streak" else "Day Focus Streak"
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textPrimary
                    textSize = 48f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(unitTitle, centerX, cursorY, titlePaint)
                cursorY += 46f

                val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 30f
                    textAlign = Paint.Align.CENTER
                }
                val subtitleStr = if (config.hideMinutes) {
                    "Consistent daily discipline"
                } else {
                    "Today: ${streakData.todayMinutes}m • Goal: ${streakData.dailyGoalMinutes}m"
                }
                canvas.drawText(subtitleStr, centerX, cursorY, subtitlePaint)
                cursorY += 96f

                // 3. M-S Weekly Circles
                drawWeekCirclesRow(canvas, insights, centerX, cursorY, w - 260f, textPrimary, textMuted, accentStart, accentEnd)
                cursorY += 140f

                // 4. Stats Box
                val statsBox = RectF(132f, cursorY, w - 132f, cursorY + 210f)
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (config.darkSurface) cardBg else 0xFFF8FAFC.toInt()
                }
                canvas.drawRoundRect(statsBox, 36f, 36f, boxPaint)
                canvas.drawRoundRect(statsBox, 36f, 36f, borderPaint)

                val cols = listOf(
                    "Active" to "${insights.activeDays30d}d",
                    "Sessions" to "${insights.totalSessionsCount}",
                    "Best" to "${streakData.longestStreak}d",
                    "Focus" to if (config.hideMinutes) "Hidden" else formatStreakDuration(insights.totalMinutesAllTime)
                )
                val colWidth = statsBox.width() / 4f
                val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 26f
                    textAlign = Paint.Align.CENTER
                }
                val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textPrimary
                    textSize = 42f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                cols.forEachIndexed { idx, (lbl, valStr) ->
                    val cx = statsBox.left + colWidth * (idx + 0.5f)
                    canvas.drawText(lbl, cx, statsBox.top + 74f, statLabelPaint)
                    canvas.drawText(valStr, cx, statsBox.top + 146f, statValPaint)
                }
                cursorY += 250f

                // 5. Earned Badge Banner
                if (isStory || h >= 1320f) {
                    val medalBox = RectF(132f, cursorY, w - 132f, cursorY + 150f)
                    val medalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg }
                    canvas.drawRoundRect(medalBox, 36f, 36f, medalPaint)
                    val bLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = textMuted
                        textSize = 26f
                    }
                    val bTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = textPrimary
                        textSize = 40f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText("Milestone Badge", medalBox.left + 40f, medalBox.top + 56f, bLabelPaint)
                    canvas.drawText(insights.currentBadge.title, medalBox.left + 40f, medalBox.top + 110f, bTitlePaint)

                    val coinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor }
                    canvas.drawCircle(medalBox.right - 84f, medalBox.centerY(), 46f, coinPaint)
                    val innerCoinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF6C23E.toInt() }
                    canvas.drawCircle(medalBox.right - 84f, medalBox.centerY(), 34f, innerCoinPaint)
                }
            }

            StreakPosterStyle.MATRIX_30D -> {
                val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 30f
                    letterSpacing = 0.14f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("30-DAY CONSISTENCY MATRIX", centerX, cursorY, headingPaint)
                cursorY += 120f

                val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textPrimary
                    textSize = 112f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("${streakData.currentStreak}d Streak", centerX, cursorY, heroPaint)
                cursorY += 56f

                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 32f
                    textAlign = Paint.Align.CENTER
                }
                val summaryLine = if (config.hideMinutes) {
                    "Best Run: ${streakData.longestStreak} days • ${insights.activeDays30d}/30 active days"
                } else {
                    "Best: ${streakData.longestStreak}d • Focus Total: ${formatStreakDuration(insights.totalMinutesAllTime)}"
                }
                canvas.drawText(summaryLine, centerX, cursorY, subPaint)
                cursorY += 90f

                // 6x5 Heatmap Grid
                val cols = 6
                val gap = 22f
                val cellSize = 108f
                val totalW = cols * cellSize + (cols - 1) * gap
                val startX = centerX - totalW / 2f
                val emptyCell = if (config.darkSurface) 0xFF23303E.toInt() else 0xFFE2E8F0.toInt()
                val frozenCell = 0xFF38BDF8.toInt()
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)

                val days = streakData.past30Days
                for (i in 0 until 30) {
                    val col = i % cols
                    val row = i / cols
                    val item = days.getOrNull(i)
                    cellPaint.color = when {
                        item == null || item.totalMinutes == 0 -> emptyCell
                        item.isFrozen -> frozenCell
                        item.totalMinutes < 30 -> 0x66FF7A33
                        item.totalMinutes < 60 -> 0xAAFF7A33.toInt()
                        else -> accentEnd
                    }
                    val left = startX + col * (cellSize + gap)
                    val top = cursorY + row * (cellSize + gap)
                    canvas.drawRoundRect(RectF(left, top, left + cellSize, top + cellSize), 24f, 24f, cellPaint)
                }
            }

            StreakPosterStyle.WEEKLY_MOMENTUM -> {
                val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 30f
                    letterSpacing = 0.14f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("WEEKLY FOCUS MOMENTUM", centerX, cursorY, headingPaint)
                cursorY += 120f

                val heroText = if (config.hideMinutes) {
                    "${insights.currentWeekDays.count { it.isGoalMet }}/7 Goal Days"
                } else {
                    "${insights.thisWeekTotalMinutes}m Focused"
                }
                val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentEnd
                    textSize = 98f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(heroText, centerX, cursorY, heroPaint)
                cursorY += 56f

                val delta = insights.weekOverWeekDeltaPercent
                val deltaText = when {
                    delta != null && delta >= 0 -> "▲ +$delta% from last week"
                    delta != null -> "▼ $delta% from last week"
                    else -> "${streakData.currentStreak} day current streak"
                }
                val deltaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (delta != null && delta < 0) textMuted else positiveColor
                    textSize = 34f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(deltaText, centerX, cursorY, deltaPaint)
                cursorY += 100f

                // Draw dual-line chart cleanly on Canvas
                val chartRect = RectF(150f, cursorY, w - 150f, cursorY + 420f)
                val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderStroke
                    strokeWidth = 2f
                }
                listOf(0f, 0.5f, 1f).forEach { lvl ->
                    val gy = chartRect.bottom - chartRect.height() * lvl
                    canvas.drawLine(chartRect.left, gy, chartRect.right, gy, gridP)
                }

                val maxM = maxOf(
                    insights.currentWeekMinutes.maxOrNull() ?: 0,
                    insights.previousWeekMinutes.maxOrNull() ?: 0,
                    30
                ).toFloat()
                val stepX = chartRect.width() / 6f

                val prevPath = Path()
                val curPath = Path()
                for (i in 0..6) {
                    val x = chartRect.left + i * stepX
                    val yPrev = chartRect.bottom - ((insights.previousWeekMinutes.getOrElse(i) { 0 } / maxM) * chartRect.height())
                    val yCur = chartRect.bottom - ((insights.currentWeekMinutes.getOrElse(i) { 0 } / maxM) * chartRect.height())
                    if (i == 0) {
                        prevPath.moveTo(x, yPrev)
                        curPath.moveTo(x, yCur)
                    } else {
                        prevPath.lineTo(x, yPrev)
                        curPath.lineTo(x, yCur)
                    }
                }
                val prevPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = textMuted
                    alpha = 110
                }
                val curPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 10f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    shader = LinearGradient(chartRect.left, 0f, chartRect.right, 0f, accentStart, accentEnd, Shader.TileMode.CLAMP)
                }
                canvas.drawPath(prevPath, prevPaint)
                canvas.drawPath(curPath, curPaint)

                val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
                val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 28f
                    textAlign = Paint.Align.CENTER
                }
                dayLetters.forEachIndexed { idx, l ->
                    canvas.drawText(l, chartRect.left + idx * stepX, chartRect.bottom + 48f, dayPaint)
                }
            }
        }

        // Brand Signature Footer
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 28f
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("YOUCAN FOCUS", centerX, innerRect.bottom - 52f, brandPaint)

        return bitmap
    }

    private fun drawFlamePosterEmblem(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        surfaceColor: Int,
        flameTop: Int,
        flameBottom: Int,
        haloStroke: Int
    ) {
        val haloBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceColor }
        val haloBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = haloStroke
        }
        canvas.drawCircle(cx, cy, radius, haloBg)
        canvas.drawCircle(cx, cy, radius, haloBorder)

        val size = radius * 1.4f
        val left = cx - size / 2f
        val top = cy - size / 2f
        val topY = top + size * 0.10f
        val bottomY = top + size * 0.88f
        val sideX = size * 0.34f

        val outer = Path().apply {
            moveTo(cx + size * 0.05f, topY)
            cubicTo(cx + size * 0.24f, topY + size * 0.18f, cx + sideX, cy - size * 0.02f, cx + sideX * 0.92f, bottomY - size * 0.12f)
            cubicTo(cx + size * 0.25f, bottomY + size * 0.03f, cx - size * 0.25f, bottomY + size * 0.03f, cx - sideX * 0.92f, bottomY - size * 0.12f)
            cubicTo(cx - sideX, cy - size * 0.02f, cx - size * 0.18f, cy - size * 0.12f, cx - size * 0.07f, topY + size * 0.18f)
            quadTo(cx - size * 0.01f, topY + size * 0.07f, cx + size * 0.05f, topY)
            close()
        }
        val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, topY, cx, bottomY, flameTop, flameBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(outer, flamePaint)

        val inner = Path().apply {
            val inTop = cy - size * 0.04f
            val inBot = bottomY - size * 0.10f
            moveTo(cx, inTop)
            cubicTo(cx + size * 0.13f, inTop + size * 0.12f, cx + size * 0.14f, inBot, cx, inBot)
            cubicTo(cx - size * 0.14f, inBot, cx - size * 0.13f, inTop + size * 0.12f, cx, inTop)
            close()
        }
        canvas.drawPath(inner, haloBg)
    }

    private fun drawWeekCirclesRow(
        canvas: Canvas,
        insights: StreakInsightsSnapshot,
        centerX: Float,
        y: Float,
        totalWidth: Float,
        textPrimary: Int,
        textMuted: Int,
        accentStart: Int,
        accentEnd: Int
    ) {
        val days = insights.currentWeekDays
        if (days.isEmpty()) return
        val step = totalWidth / 6f
        val startX = centerX - totalWidth / 2f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        days.forEachIndexed { idx, day ->
            val x = startX + idx * step
            canvas.drawText(day.dayInitial, x, y - 48f, labelPaint)
            when {
                day.isGoalMet -> {
                    val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(x - 32f, y - 32f, x + 32f, y + 32f, accentStart, accentEnd, Shader.TileMode.CLAMP)
                    }
                    canvas.drawCircle(x, y, 34f, fillP)
                    canvas.drawLine(x - 12f, y + 2f, x - 3f, y + 11f, checkPaint)
                    canvas.drawLine(x - 3f, y + 11f, x + 13f, y - 8f, checkPaint)
                }
                day.isFrozen -> {
                    val freezeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }
                    canvas.drawCircle(x, y, 34f, freezeP)
                }
                else -> {
                    canvas.drawText("${day.dayOfMonth}", x, y + 12f, numPaint)
                }
            }
        }
    }
}
