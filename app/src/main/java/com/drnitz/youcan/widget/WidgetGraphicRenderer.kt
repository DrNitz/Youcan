package com.drnitz.youcan.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Generates crisp, compact, anti-aliased bitmaps for Jetpack Glance widgets
 * (semi-circular gauges, 7-day pill bar charts, vertical meters, timeline tick axes,
 * stacked breakdown pills, and circular app icon clusters) while keeping every bitmap
 * small in memory (< 150 KB) to respect Android's RemoteViews Binder limit.
 */
object WidgetGraphicRenderer {

    data class StackedSegment(
        val weight: Float,
        val color: Color
    )

    data class TimelineBlock(
        val startHourFloat: Float,
        val durationHours: Float,
        val color: Color,
        val isActive: Boolean = false
    )

    data class AppClusterEntry(
        val packageName: String,
        val appName: String,
        val isDistracting: Boolean
    )

    /**
     * Semi-circular arc progress gauge inspired by Bento KPI dials.
     */
    fun renderSemiCircularGauge(
        progress: Float,
        accentColor: Color,
        trackColor: Color,
        centerTopText: String,
        centerSubText: String,
        textPrimaryColor: Color,
        textMutedColor: Color,
        widthPx: Int = 260,
        heightPx: Int = 152
    ): Bitmap {
        val safeW = widthPx.coerceIn(140, 360)
        val safeH = heightPx.coerceIn(90, 220)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = progress.coerceIn(0f, 1f)

        val strokeW = safeW * 0.085f
        val pad = strokeW * 0.85f
        val arcDiameter = (safeW - pad * 2f).coerceAtMost((safeH - pad) * 1.85f)
        val left = (safeW - arcDiameter) / 2f
        val top = pad
        val rect = RectF(left, top, left + arcDiameter, top + arcDiameter)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            color = trackColor.toArgb()
        }
        canvas.drawArc(rect, 180f, 180f, false, trackPaint)

        // End/anchor ticks cleanly inside the track caps
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = textMutedColor.copy(alpha = 0.55f).toArgb()
        }
        val radius = arcDiameter / 2f
        val cx = rect.centerX()
        val cy = rect.centerY()
        canvas.drawCircle(cx - radius, cy, strokeW * 0.16f, dotPaint)
        canvas.drawCircle(cx + radius, cy, strokeW * 0.16f, dotPaint)

        if (p > 0.01f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                color = accentColor.toArgb()
            }
            canvas.drawArc(rect, 180f, 180f * p, false, fillPaint)

            // Crisp indicator knob at the progress tip
            val angleRad = Math.toRadians((180.0 + 180.0 * p))
            val tipX = (cx + radius * Math.cos(angleRad)).toFloat()
            val tipY = (cy + radius * Math.sin(angleRad)).toFloat()
            val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.White.toArgb()
            }
            canvas.drawCircle(tipX, tipY, strokeW * 0.24f, knobPaint)
        }

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimaryColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeW * 0.165f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        canvas.drawText(centerTopText, cx, cy - safeH * 0.06f, valuePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMutedColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeW * 0.072f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(centerSubText, cx, cy + safeH * 0.13f, subPaint)

        return bmp
    }

    /**
     * Retro tear-off desk calendar card with colored month header band and binder punches.
     */
    fun renderRetroCalendarCard(
        headerText: String,
        bigValueText: String,
        unitText: String,
        headerColor: Color,
        headerTextColor: Color,
        bodyColor: Color,
        borderColor: Color,
        bodyTextColor: Color,
        mutedTextColor: Color,
        widthPx: Int = 160,
        heightPx: Int = 168
    ): Bitmap {
        val safeW = widthPx.coerceIn(110, 220)
        val safeH = heightPx.coerceIn(110, 240)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val corner = safeW * 0.16f

        val outerRect = RectF(2f, 2f, safeW - 2f, safeH - 2f)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bodyColor.toArgb() }
        canvas.drawRoundRect(outerRect, corner, corner, bodyPaint)

        val clipPath = Path().apply {
            addRoundRect(outerRect, corner, corner, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val headerH = safeH * 0.30f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerColor.toArgb() }
        canvas.drawRect(0f, 0f, safeW.toFloat(), headerH, headerPaint)

        // Two subtle desk-calendar ring punches in the header
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerTextColor.copy(alpha = 0.28f).toArgb()
        }
        canvas.drawCircle(safeW * 0.24f, headerH * 0.28f, safeW * 0.032f, holePaint)
        canvas.drawCircle(safeW * 0.76f, headerH * 0.28f, safeW * 0.032f, holePaint)

        val headerPaintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerTextColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeW * 0.13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(headerText.uppercase(), safeW / 2f, headerH * 0.76f, headerPaintText)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyTextColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = if (bigValueText.length >= 4) safeW * 0.27f else safeW * 0.36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        canvas.drawText(bigValueText, safeW / 2f, safeH * 0.70f, valuePaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeW * 0.105f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(unitText.uppercase(), safeW / 2f, safeH * 0.87f, unitPaint)

        canvas.restore()

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = borderColor.toArgb()
        }
        canvas.drawRoundRect(outerRect, corner, corner, strokePaint)
        return bmp
    }

    /**
     * Mechanical split-flap flip calendar tile with center seam and side hinges.
     */
    fun renderFlipCalendarCard(
        bigValueText: String,
        unitText: String,
        topHalfColor: Color,
        bottomHalfColor: Color,
        hingeColor: Color,
        accentColor: Color,
        textColor: Color,
        mutedTextColor: Color,
        widthPx: Int = 160,
        heightPx: Int = 168
    ): Bitmap {
        val safeW = widthPx.coerceIn(110, 220)
        val safeH = heightPx.coerceIn(110, 240)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val corner = safeW * 0.16f
        val midY = safeH * 0.50f
        val gap = safeH * 0.025f

        val outerRect = RectF(2f, 2f, safeW - 2f, safeH - 2f)
        val clipPath = Path().apply {
            addRoundRect(outerRect, corner, corner, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = topHalfColor.toArgb() }
        val botPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bottomHalfColor.toArgb() }
        canvas.drawRect(0f, 0f, safeW.toFloat(), midY - gap / 2f, topPaint)
        canvas.drawRect(0f, midY + gap / 2f, safeW.toFloat(), safeH.toFloat(), botPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor.toArgb() }
        canvas.drawCircle(safeW * 0.84f, safeH * 0.15f, safeW * 0.036f, dotPaint)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = if (bigValueText.length >= 4) safeW * 0.28f else safeW * 0.39f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        canvas.drawText(bigValueText, safeW / 2f, midY + safeH * 0.14f, valuePaint)

        val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hingeColor.toArgb()
            strokeWidth = 3f
        }
        canvas.drawLine(0f, midY, safeW.toFloat(), midY, seamPaint)

        val hingeW = safeW * 0.06f
        val hingeH = safeH * 0.11f
        val hingePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hingeColor.toArgb() }
        canvas.drawRoundRect(RectF(0f, midY - hingeH / 2f, hingeW, midY + hingeH / 2f), 4f, 4f, hingePaint)
        canvas.drawRoundRect(RectF(safeW - hingeW, midY - hingeH / 2f, safeW.toFloat(), midY + hingeH / 2f), 4f, 4f, hingePaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeW * 0.11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(unitText.uppercase(), safeW / 2f, safeH * 0.88f, unitPaint)

        canvas.restore()
        return bmp
    }

    /**
     * Concentric circular radial progress rings with bold centered countdown metric.
     */
    fun renderConcentricRingsGauge(
        outerProgress: Float,
        innerProgress: Float,
        centerTopText: String,
        centerSubText: String,
        outerColor: Color,
        innerColor: Color,
        trackColor: Color,
        textPrimaryColor: Color,
        textMutedColor: Color,
        sizePx: Int = 180
    ): Bitmap {
        val safeS = sizePx.coerceIn(110, 240)
        val bmp = Bitmap.createBitmap(safeS, safeS, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safeS / 2f
        val cy = safeS / 2f

        val outerStroke = safeS * 0.088f
        val innerStroke = safeS * 0.072f
        val gap = safeS * 0.048f

        val outerR = (safeS / 2f) - outerStroke * 0.7f
        val innerR = outerR - outerStroke * 0.5f - gap - innerStroke * 0.5f

        val outerRect = RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val innerRect = RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = trackColor.toArgb()
        }
        trackPaint.strokeWidth = outerStroke
        canvas.drawArc(outerRect, 0f, 360f, false, trackPaint)
        trackPaint.strokeWidth = innerStroke
        canvas.drawArc(innerRect, 0f, 360f, false, trackPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val pOut = outerProgress.coerceIn(0.05f, 1f)
        fillPaint.color = outerColor.toArgb()
        fillPaint.strokeWidth = outerStroke
        canvas.drawArc(outerRect, -90f, 360f * pOut, false, fillPaint)

        val pIn = innerProgress.coerceIn(0.08f, 1f)
        fillPaint.color = innerColor.toArgb()
        fillPaint.strokeWidth = innerStroke
        canvas.drawArc(innerRect, -90f, 360f * pIn, false, fillPaint)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimaryColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = if (centerTopText.length >= 4) safeS * 0.175f else safeS * 0.22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }
        canvas.drawText(centerTopText, cx, cy + safeS * 0.04f, valuePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMutedColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeS * 0.085f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(centerSubText.uppercase(), cx, cy + safeS * 0.17f, subPaint)

        return bmp
    }

    /**
     * 7-day vertical pill bar chart (Mon..Sun) with active day pill highlighted.
     */
    fun renderWeeklyPillBars(
        dayRatios: List<Float>,
        dayLetters: List<String>,
        activeDayIndex: Int,
        accentColor: Color,
        barTrackColor: Color,
        activeDayTextColor: Color,
        inactiveDayTextColor: Color,
        widthPx: Int = 280,
        heightPx: Int = 132
    ): Bitmap {
        val safeW = widthPx.coerceIn(160, 380)
        val safeH = heightPx.coerceIn(84, 180)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val count = 7
        val slotW = safeW.toFloat() / count
        val barW = slotW * 0.42f
        val barCorner = barW / 2f
        val labelZoneH = safeH * 0.24f
        val barTop = safeH * 0.04f
        val barBottom = safeH - labelZoneH - safeH * 0.06f
        val barH = (barBottom - barTop).coerceAtLeast(24f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barTrackColor.toArgb() }
        val activeBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor.toArgb() }
        val pastBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.White.copy(alpha = 0.55f).toArgb() }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor.toArgb() }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = safeH * 0.145f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        for (i in 0 until count) {
            val centerX = slotW * (i + 0.5f)
            val left = centerX - barW / 2f
            val right = centerX + barW / 2f
            val trackRect = RectF(left, barTop, right, barBottom)
            canvas.drawRoundRect(trackRect, barCorner, barCorner, trackPaint)

            val ratio = dayRatios.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            if (ratio > 0.03f) {
                val fillH = (barH * ratio).coerceAtLeast(barW)
                val fillRect = RectF(left, barBottom - fillH, right, barBottom)
                canvas.drawRoundRect(
                    fillRect,
                    barCorner,
                    barCorner,
                    if (i == activeDayIndex) activeBarPaint else pastBarPaint
                )
            }

            val letter = dayLetters.getOrElse(i) { "" }
            val textY = safeH - safeH * 0.06f
            if (i == activeDayIndex) {
                val pillSize = safeH * 0.20f
                val pillRect = RectF(
                    centerX - pillSize * 0.52f,
                    textY - pillSize * 0.80f,
                    centerX + pillSize * 0.52f,
                    textY + pillSize * 0.20f
                )
                canvas.drawRoundRect(pillRect, pillSize * 0.28f, pillSize * 0.28f, pillBgPaint)
                labelPaint.color = activeDayTextColor.toArgb()
            } else {
                labelPaint.color = inactiveDayTextColor.toArgb()
            }
            canvas.drawText(letter, centerX, textY, labelPaint)
        }
        return bmp
    }

    /**
     * Multi-segment horizontal capsule bar inspired by today's breakdown tiles.
     */
    fun renderStackedSegmentBar(
        segments: List<StackedSegment>,
        trackColor: Color,
        widthPx: Int = 280,
        heightPx: Int = 28
    ): Bitmap {
        val safeW = widthPx.coerceIn(140, 380)
        val safeH = heightPx.coerceIn(16, 42)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())
        val corner = safeH * 0.35f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor.toArgb() }
        canvas.drawRoundRect(rect, corner, corner, trackPaint)

        val totalWeight = segments.sumOf { it.weight.coerceAtLeast(0f).toDouble() }.toFloat()
        if (totalWeight <= 0f) return bmp

        val clipPath = Path().apply {
            addRoundRect(rect, corner, corner, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val gapPx = 3f
        var cursorX = 0f
        val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (seg in segments) {
            val fraction = (seg.weight.coerceAtLeast(0f) / totalWeight)
            if (fraction <= 0.01f) continue
            val segW = safeW * fraction
            segPaint.color = seg.color.toArgb()
            canvas.drawRect(cursorX, 0f, (cursorX + segW - gapPx).coerceAtLeast(cursorX + 4f), safeH.toFloat(), segPaint)
            cursorX += segW
        }
        canvas.restore()
        return bmp
    }

    /**
     * Horizontal schedule time-axis ruler with 4 hour labels and colored block markers.
     */
    fun renderScheduleAxis(
        startHour: Int,
        blocks: List<TimelineBlock>,
        axisLineColor: Color,
        labelColor: Color,
        widthPx: Int = 260,
        heightPx: Int = 60
    ): Bitmap {
        val safeW = widthPx.coerceIn(160, 360)
        val safeH = heightPx.coerceIn(44, 84)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val hoursWindow = 3f
        val padX = safeW * 0.06f
        val spanW = safeW - padX * 2f
        val midY = safeH * 0.42f

        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisLineColor.toArgb()
            strokeWidth = 2f
        }
        canvas.drawLine(padX, midY, safeW - padX, midY, axisPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisLineColor.toArgb()
            strokeWidth = 2f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = safeH * 0.24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
        }

        // Major & minor ticks + H labels across [startHour .. startHour + 3]
        for (step in 0..6) {
            val frac = step / 6f
            val x = padX + spanW * frac
            val isMajor = step % 2 == 0
            val halfTick = if (isMajor) safeH * 0.16f else safeH * 0.09f
            canvas.drawLine(x, midY - halfTick, x, midY + halfTick, tickPaint)
            if (isMajor) {
                val hLabel = ((startHour + step / 2) % 24).let { "${it}H" }
                canvas.drawText(hLabel, x, safeH * 0.90f, textPaint)
            }
        }

        // Render event bars cleanly above/around the axis
        val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (block in blocks) {
            val relStart = ((block.startHourFloat - startHour) / hoursWindow).coerceIn(0f, 1f)
            val relEnd = ((block.startHourFloat + block.durationHours - startHour) / hoursWindow).coerceIn(0f, 1f)
            if (relEnd <= 0f || relStart >= 1f) continue
            val bx1 = padX + spanW * relStart
            val bx2 = (padX + spanW * relEnd).coerceAtLeast(bx1 + 10f)
            blockPaint.color = block.color.toArgb()
            val yOffset = if (block.isActive) midY - safeH * 0.24f else midY - safeH * 0.08f
            val rect = RectF(bx1, yOffset, bx2, yOffset + safeH * 0.14f)
            canvas.drawRoundRect(rect, 5f, 5f, blockPaint)
        }
        return bmp
    }

    /**
     * Clustered circular app icon badges safely scaled and cropped into a single lightweight Bitmap.
     */
    fun renderAppClusterBitmap(
        context: Context,
        apps: List<AppClusterEntry>,
        fallbackBgColor: Color,
        borderColor: Color,
        widthPx: Int = 220,
        heightPx: Int = 92
    ): Bitmap {
        val safeW = widthPx.coerceIn(140, 300)
        val safeH = heightPx.coerceIn(64, 120)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val items = apps.take(4)
        if (items.isEmpty()) return bmp

        val pm = context.packageManager
        val circleSize = (safeH * 0.72f).toInt().coerceIn(36, 72)
        val spacing = (circleSize * 0.78f)
        val totalSpan = circleSize + spacing * (items.size - 1)
        val startX = (safeW - totalSpan) / 2f
        val topY = (safeH - circleSize) / 2f

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = borderColor.toArgb()
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fallbackBgColor.toArgb()
        }
        val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.White.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = circleSize * 0.42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        items.forEachIndexed { index, entry ->
            val left = startX + spacing * index
            val cx = left + circleSize / 2f
            val cy = topY + circleSize / 2f
            val r = circleSize / 2f

            val drawable = runCatching { pm.getApplicationIcon(entry.packageName) }.getOrNull()
            if (drawable != null) {
                val iconBmp = drawableToCircularBitmap(drawable, circleSize)
                canvas.drawBitmap(iconBmp, left, topY, null)
                iconBmp.recycle()
            } else {
                bgPaint.color = if (entry.isDistracting) Color(0xFFFF4567).toArgb() else fallbackBgColor.toArgb()
                canvas.drawCircle(cx, cy, r, bgPaint)
                val letter = entry.appName.firstOrNull()?.uppercase() ?: "A"
                canvas.drawText(letter, cx, cy + circleSize * 0.14f, letterPaint)
            }
            borderPaint.color = if (entry.isDistracting) Color(0xFFFF4567).toArgb() else borderColor.toArgb()
            canvas.drawCircle(cx, cy, r - 1.5f, borderPaint)
        }
        return bmp
    }

    /**
     * Smooth geometric double-quote mark emblem for Retro Paper quote widgets.
     */
    fun renderQuoteMarkBitmap(
        accentColor: Color,
        sizePx: Int = 64
    ): Bitmap {
        val safeS = sizePx.coerceIn(40, 96)
        val bmp = Bitmap.createBitmap(safeS, safeS, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor.toArgb()
            style = Paint.Style.FILL
        }

        val r = safeS * 0.16f
        val cy = safeS * 0.62f
        val leftCx = safeS * 0.30f
        val rightCx = safeS * 0.68f

        // Two comma-shaped vector quote heads
        for (cx in listOf(leftCx, rightCx)) {
            canvas.drawCircle(cx, cy, r, paint)
            val tail = Path().apply {
                moveTo(cx - r * 0.85f, cy - r * 0.1f)
                quadTo(cx - r * 0.7f, cy - r * 1.9f, cx + r * 0.7f, cy - r * 2.1f)
                lineTo(cx + r * 0.85f, cy - r * 1.45f)
                quadTo(cx + r * 0.05f, cy - r * 1.25f, cx + r * 0.45f, cy - r * 0.1f)
                close()
            }
            canvas.drawPath(tail, paint)
        }
        return bmp
    }

    private fun drawableToCircularBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val raw = if (drawable is BitmapDrawable && drawable.bitmap != null) {
            Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        } else {
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(c)
            out
        }
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawOval(rect, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(raw, null, rect, paint)
        if (raw !== output) {
            raw.recycle()
        }
        return output
    }
}
