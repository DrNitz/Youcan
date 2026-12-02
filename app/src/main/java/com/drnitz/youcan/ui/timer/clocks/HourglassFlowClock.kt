package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.LocalExtendedColors
import com.drnitz.youcan.domain.model.TimerPhase
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import kotlin.math.sin

@Composable
fun HourglassFlowClock(
    snapshot: TimerSnapshot,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    val progressRatio = if (snapshot.totalSeconds > 0) {
        snapshot.remainingSeconds.toFloat() / snapshot.totalSeconds.toFloat()
    } else 1f

    val extendedColors = LocalExtendedColors.current
    val accentColor = when (snapshot.phase) {
        TimerPhase.FOCUS -> MaterialTheme.colorScheme.primary
        TimerPhase.SHORT_BREAK -> extendedColors.phaseShortBreak
        TimerPhase.LONG_BREAK -> extendedColors.phaseLongBreak
    }

    val isRunning = snapshot.status == TimerStatus.RUNNING
    val flowTransition = rememberInfiniteTransition(label = "hourglass_flow")
    val flowProgress by if (isRunning) {
        flowTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "flow_stream"
        )
    } else {
        animateFloatAsState(targetValue = 0f, label = "idle_stream")
    }

    val minutes = snapshot.remainingSeconds / 60
    val seconds = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", minutes, seconds)

    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            val glassWidth = w * 0.62f
            val glassHeight = h * 0.88f
            val topY = (h - glassHeight) / 2f
            val bottomY = topY + glassHeight
            val leftX = (w - glassWidth) / 2f
            val rightX = leftX + glassWidth
            val neckWidth = glassWidth * 0.12f

            // Upper glass bulb path
            val upperBulb = Path().apply {
                moveTo(leftX, topY)
                lineTo(rightX, topY)
                cubicTo(
                    rightX, topY + glassHeight * 0.32f,
                    cx + neckWidth / 2f, cy - glassHeight * 0.12f,
                    cx + neckWidth / 2f, cy
                )
                lineTo(cx - neckWidth / 2f, cy)
                cubicTo(
                    cx - neckWidth / 2f, cy - glassHeight * 0.12f,
                    leftX, topY + glassHeight * 0.32f,
                    leftX, topY
                )
                close()
            }

            // Lower glass bulb path
            val lowerBulb = Path().apply {
                moveTo(cx - neckWidth / 2f, cy)
                lineTo(cx + neckWidth / 2f, cy)
                cubicTo(
                    cx + neckWidth / 2f, cy + glassHeight * 0.12f,
                    rightX, bottomY - glassHeight * 0.32f,
                    rightX, bottomY
                )
                lineTo(leftX, bottomY)
                cubicTo(
                    leftX, bottomY - glassHeight * 0.32f,
                    cx - neckWidth / 2f, cy + glassHeight * 0.12f,
                    cx - neckWidth / 2f, cy
                )
                close()
            }

            // Glass background fill
            drawPath(upperBulb, color = surfaceVariantColor.copy(alpha = 0.2f))
            drawPath(lowerBulb, color = surfaceVariantColor.copy(alpha = 0.2f))

            // Upper sand reservoir (drains from top to waist as progressRatio goes from 1.0 to 0.0)
            val upperSandFraction = progressRatio.coerceIn(0f, 1f)
            if (upperSandFraction > 0.02f) {
                val upperSandLevelY = cy - (cy - topY) * upperSandFraction
                val sandUpperPath = Path().apply {
                    val halfW = (glassWidth / 2f) * upperSandFraction
                    moveTo(cx - halfW, upperSandLevelY)
                    lineTo(cx + halfW, upperSandLevelY)
                    cubicTo(
                        cx + halfW, upperSandLevelY + (cy - upperSandLevelY) * 0.4f,
                        cx + neckWidth / 2f, cy - 4f,
                        cx + neckWidth / 2f, cy
                    )
                    lineTo(cx - neckWidth / 2f, cy)
                    cubicTo(
                        cx - neckWidth / 2f, cy - 4f,
                        cx - halfW, upperSandLevelY + (cy - upperSandLevelY) * 0.4f,
                        cx - halfW, upperSandLevelY
                    )
                    close()
                }
                drawPath(
                    sandUpperPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.85f),
                            accentColor.copy(alpha = 0.65f)
                        ),
                        startY = upperSandLevelY,
                        endY = cy
                    )
                )
            }

            // Lower sand reservoir (accumulates from bottom as progressRatio goes from 1.0 to 0.0)
            val lowerSandFraction = (1f - progressRatio).coerceIn(0f, 1f)
            if (lowerSandFraction > 0.02f) {
                val lowerSandHeight = (bottomY - cy) * lowerSandFraction
                val lowerSandTopY = bottomY - lowerSandHeight
                val halfW = (glassWidth / 2f) * lowerSandFraction

                val sandLowerPath = Path().apply {
                    moveTo(cx - halfW, bottomY)
                    lineTo(cx + halfW, bottomY)
                    cubicTo(
                        cx + halfW, bottomY - lowerSandHeight * 0.4f,
                        cx + neckWidth, lowerSandTopY,
                        cx, lowerSandTopY
                    )
                    cubicTo(
                        cx - neckWidth, lowerSandTopY,
                        cx - halfW, bottomY - lowerSandHeight * 0.4f,
                        cx - halfW, bottomY
                    )
                    close()
                }
                drawPath(
                    sandLowerPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.65f),
                            accentColor.copy(alpha = 0.85f)
                        ),
                        startY = lowerSandTopY,
                        endY = bottomY
                    )
                )
            }

            // Central falling sand stream
            if (isRunning && progressRatio > 0.01f) {
                drawLine(
                    color = accentColor,
                    start = Offset(cx, cy),
                    end = Offset(cx, bottomY - (bottomY - cy) * lowerSandFraction),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }

            // Glass contours
            val strokeW = 2.5f
            drawPath(upperBulb, color = outlineVariantColor.copy(alpha = 0.5f), style = Stroke(width = strokeW))
            drawPath(lowerBulb, color = outlineVariantColor.copy(alpha = 0.5f), style = Stroke(width = strokeW))

            // Upper and lower brass mounting plates
            drawRoundRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(leftX - 6f, topY - 5f),
                size = androidx.compose.ui.geometry.Size(glassWidth + 12f, 6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(leftX - 6f, bottomY - 1f),
                size = androidx.compose.ui.geometry.Size(glassWidth + 12f, 6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
            )
        }

        // Overlay readout with high-contrast scrim for instant readability
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${snapshot.phase.displayName} • C${snapshot.currentCycle}/${snapshot.totalCycles}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = accentColor
                    )
                }
            }
        }
    }
}
