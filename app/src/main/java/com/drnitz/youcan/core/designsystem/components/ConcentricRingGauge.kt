package com.drnitz.youcan.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Specification for a single track inside [ConcentricActivityRingsCanvas].
 */
data class ConcentricRingSpec(
    val progress: Float,
    val startColor: Color,
    val endColor: Color,
    val trackColor: Color,
    val highlighted: Boolean = false
)

/**
 * Specification for an angular slice inside [PrecisionSegmentedRingCanvas].
 */
data class SegmentedRadialRingSpec(
    val fraction: Float,
    val startColor: Color,
    val endColor: Color,
    val active: Boolean = false
)

/**
 * Multi-track concentric activity gauge built with pure Jetpack Compose Canvas primitives.
 * Each metric renders on its own equidistant circular track with seamless arc-aligned sweep
 * gradients, rounded caps, leading tip highlights, and an inner aperture hairline dial.
 */
@Composable
fun ConcentricActivityRingsCanvas(
    rings: List<ConcentricRingSpec>,
    outlineColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 8.dp,
    ringGap: Dp = 5.dp,
    startAngleDeg: Float = -90f,
    tickCount: Int = 24,
    showInnerAperture: Boolean = true,
    sweepScale: Float = 1f
) {
    Canvas(modifier = modifier) {
        if (rings.isEmpty()) return@Canvas

        val strokePx = strokeWidth.toPx()
        val gapPx = ringGap.toPx()
        val centerPt = Offset(size.width / 2f, size.height / 2f)
        val outerBoundaryRadius = (size.minDimension / 2f) - 2.dp.toPx()

        // Outer hairline instrument perimeter + radial tick scale
        drawCircle(
            color = outlineColor.copy(alpha = 0.22f),
            radius = outerBoundaryRadius,
            center = centerPt,
            style = Stroke(width = 1.dp.toPx())
        )
        if (tickCount > 0) {
            drawConcentricTicks(
                center = centerPt,
                outerRadius = outerBoundaryRadius,
                tickLength = 3.dp.toPx(),
                majorTickLength = 5.dp.toPx(),
                tickCount = tickCount,
                majorEvery = (tickCount / 4).coerceAtLeast(1),
                color = outlineColor.copy(alpha = 0.30f),
                majorColor = outlineColor.copy(alpha = 0.55f)
            )
        }

        val firstRingRadius = outerBoundaryRadius - 7.dp.toPx() - strokePx / 2f
        val stepPx = strokePx + gapPx
        var innermostRadius = firstRingRadius

        rings.forEachIndexed { index, spec ->
            val radius = firstRingRadius - (index * stepPx)
            if (radius <= strokePx * 0.75f) return@forEachIndexed
            innermostRadius = radius

            // Recessed track groove + subtle inner bevel highlight
            drawCircle(
                color = spec.trackColor,
                radius = radius,
                center = centerPt,
                style = Stroke(width = strokePx)
            )
            drawCircle(
                color = outlineColor.copy(alpha = 0.14f),
                radius = radius,
                center = centerPt,
                style = Stroke(width = 0.75.dp.toPx())
            )

            val clampedProgress = (spec.progress * sweepScale).coerceIn(0f, 1f)
            if (clampedProgress > 0f) {
                val rawSweep = clampedProgress * 360f
                val sweepDeg = if (rawSweep < 8f) 8f else rawSweep.coerceAtMost(359.5f)
                val topLeft = Offset(centerPt.x - radius, centerPt.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                if (spec.highlighted) {
                    drawArc(
                        color = spec.endColor.copy(alpha = 0.16f),
                        startAngle = startAngleDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 1.48f, cap = StrokeCap.Round)
                    )
                }

                drawArcSweepGradient(
                    center = centerPt,
                    radius = radius,
                    startAngle = startAngleDeg,
                    sweepAngle = sweepDeg,
                    strokeWidth = strokePx,
                    startColor = spec.startColor,
                    endColor = spec.endColor
                )

                // Specular leading-edge pip on active rings
                if (sweepDeg >= 12f) {
                    val tipRad = ((startAngleDeg + sweepDeg) * PI / 180.0)
                    val tipOffset = Offset(
                        x = centerPt.x + radius * cos(tipRad).toFloat(),
                        y = centerPt.y + radius * sin(tipRad).toFloat()
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = if (spec.highlighted) 0.90f else 0.70f),
                        radius = strokePx * 0.22f,
                        center = tipOffset
                    )
                }
            }
        }

        // Center aperture bezel framing center numeric readout
        if (showInnerAperture) {
            val apertureRadius = innermostRadius - strokePx / 2f - gapPx * 0.75f
            if (apertureRadius > 8.dp.toPx()) {
                drawCircle(
                    color = outlineColor.copy(alpha = 0.22f),
                    radius = apertureRadius,
                    center = centerPt,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

/**
 * Triple-concentric segmented radial donut: outer hairline scale ring, gradient segment slices,
 * and an inner concentric dial circle framing center totals.
 */
@Composable
fun PrecisionSegmentedRingCanvas(
    segments: List<SegmentedRadialRingSpec>,
    emptyTrackColor: Color,
    outlineColor: Color,
    modifier: Modifier = Modifier,
    strokeNormal: Dp = 12.dp,
    strokeActive: Dp = 16.dp,
    gapAngleDeg: Float = 4f,
    startAngleDeg: Float = -90f,
    sweepScale: Float = 1f,
    tickCount: Int = 12
) {
    Canvas(modifier = modifier) {
        val centerPt = Offset(size.width / 2f, size.height / 2f)
        val strokeNormalPx = strokeNormal.toPx()
        val strokeActivePx = strokeActive.toPx()
        val outerRimRadius = (size.minDimension / 2f) - 2.dp.toPx()
        val mainRadius = outerRimRadius - 5.dp.toPx() - strokeActivePx / 2f
        val innerRimRadius = mainRadius - strokeActivePx / 2f - 5.dp.toPx()

        // Outer concentric dial perimeter + hairline compass ticks
        drawCircle(
            color = outlineColor.copy(alpha = 0.24f),
            radius = outerRimRadius,
            center = centerPt,
            style = Stroke(width = 1.dp.toPx())
        )
        if (tickCount > 0) {
            drawConcentricTicks(
                center = centerPt,
                outerRadius = outerRimRadius,
                tickLength = 2.5.dp.toPx(),
                majorTickLength = 4.dp.toPx(),
                tickCount = tickCount,
                majorEvery = (tickCount / 4).coerceAtLeast(1),
                color = outlineColor.copy(alpha = 0.30f),
                majorColor = outlineColor.copy(alpha = 0.50f)
            )
        }

        // Recessed base track + inner aperture guide ring
        drawCircle(
            color = emptyTrackColor,
            radius = mainRadius,
            center = centerPt,
            style = Stroke(width = strokeNormalPx)
        )
        if (innerRimRadius > 8.dp.toPx()) {
            drawCircle(
                color = outlineColor.copy(alpha = 0.22f),
                radius = innerRimRadius,
                center = centerPt,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        if (segments.isEmpty()) return@Canvas

        val effectiveGap = if (segments.size > 1) gapAngleDeg else 0f
        var cursorAngle = startAngleDeg
        val topLeft = Offset(centerPt.x - mainRadius, centerPt.y - mainRadius)
        val arcSize = Size(mainRadius * 2f, mainRadius * 2f)

        segments.forEach { segment ->
            val rawSweep = (segment.fraction.coerceIn(0f, 1f) * 360f) * sweepScale
            val sweep = (rawSweep - effectiveGap).coerceAtLeast(if (rawSweep > 1f) 3f else 0f)
            val stroke = if (segment.active) strokeActivePx else strokeNormalPx

            if (sweep > 0f) {
                if (segment.active) {
                    drawArc(
                        color = segment.endColor.copy(alpha = 0.18f),
                        startAngle = cursorAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke + 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                drawArcSweepGradient(
                    center = centerPt,
                    radius = mainRadius,
                    startAngle = cursorAngle,
                    sweepAngle = sweep,
                    strokeWidth = stroke,
                    startColor = segment.startColor,
                    endColor = segment.endColor
                )
            }
            cursorAngle += rawSweep
        }
    }
}

/**
 * Draws evenly spaced radial instrument ticks inside [outerRadius].
 */
fun DrawScope.drawConcentricTicks(
    center: Offset,
    outerRadius: Float,
    tickLength: Float,
    majorTickLength: Float,
    tickCount: Int,
    majorEvery: Int,
    color: Color,
    majorColor: Color
) {
    val angleStep = 360f / tickCount.coerceAtLeast(1)
    for (i in 0 until tickCount) {
        val isMajor = majorEvery > 0 && i % majorEvery == 0
        val angleRad = ((-90f + i * angleStep) * PI / 180.0)
        val len = if (isMajor) majorTickLength else tickLength
        val innerR = outerRadius - len
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()
        drawLine(
            color = if (isMajor) majorColor else color,
            start = Offset(center.x + innerR * cosA, center.y + innerR * sinA),
            end = Offset(center.x + outerRadius * cosA, center.y + outerRadius * sinA),
            strokeWidth = if (isMajor) 1.4.dp.toPx() else 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draws a stroke arc whose sweep gradient aligns smoothly with [startAngle] and [sweepAngle],
 * preventing rounded-cap seam artifacts where start and end caps cross 0 degrees.
 */
fun DrawScope.drawArcSweepGradient(
    center: Offset,
    radius: Float,
    startAngle: Float,
    sweepAngle: Float,
    strokeWidth: Float,
    startColor: Color,
    endColor: Color,
    cap: StrokeCap = StrokeCap.Round
) {
    val absSweep = kotlin.math.abs(sweepAngle).coerceIn(0f, 360f)
    if (absSweep <= 0.1f) return

    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)

    // For nearly full loops, close the gradient smoothly back to startColor so caps match cleanly
    val stops = if (absSweep >= 340f) {
        arrayOf(
            0.0f to startColor,
            0.55f to endColor,
            1.0f to startColor
        )
    } else {
        val endFrac = (absSweep / 360f).coerceIn(0.02f, 0.92f)
        val capEndFrac = (endFrac + 0.03f).coerceAtMost(0.95f)
        arrayOf(
            0.0f to startColor,
            endFrac to endColor,
            capEndFrac to endColor,
            0.97f to startColor,
            1.0f to startColor
        )
    }

    val rotationDeg = if (sweepAngle >= 0f) startAngle else startAngle + sweepAngle
    val positiveSweep = if (sweepAngle >= 0f) absSweep else absSweep

    rotate(degrees = rotationDeg, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                colorStops = stops,
                center = center
            ),
            startAngle = 0f,
            sweepAngle = positiveSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = cap)
        )
    }
}
