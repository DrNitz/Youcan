package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.LocalExtendedColors
import com.drnitz.youcan.domain.model.TimerPhase
import com.drnitz.youcan.domain.model.TimerSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClassicAnalogClock(
    snapshot: TimerSnapshot,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    val progressRatio = if (snapshot.totalSeconds > 0) {
        snapshot.remainingSeconds.toFloat() / snapshot.totalSeconds.toFloat()
    } else 1f

    // Sweeping hand angle (starts at -90deg, rotates proportionally)
    val targetAngleDeg = -90f + (progressRatio * 360f)
    val animatedAngle by animateFloatAsState(
        targetValue = targetAngleDeg,
        label = "analog_hand_angle"
    )

    val extendedColors = LocalExtendedColors.current
    val accentColor = when (snapshot.phase) {
        TimerPhase.FOCUS -> MaterialTheme.colorScheme.primary
        TimerPhase.SHORT_BREAK -> extendedColors.phaseShortBreak
        TimerPhase.LONG_BREAK -> extendedColors.phaseLongBreak
    }

    val minutes = snapshot.remainingSeconds / 60
    val seconds = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", minutes, seconds)

    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val centerOffset = center
            val dialRadius = size.toPx() / 2f - 6f

            // Watch dial surface
            drawCircle(
                color = surfaceVariantColor.copy(alpha = 0.25f),
                radius = dialRadius
            )

            // Outer bezel ring
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.4f),
                radius = dialRadius,
                style = Stroke(width = 2.5f)
            )

            // Sector shading representing remaining time
            drawArc(
                color = accentColor.copy(alpha = 0.08f),
                startAngle = -90f,
                sweepAngle = progressRatio * 360f,
                useCenter = true
            )

            // Outer perimeter progress track
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = progressRatio * 360f,
                useCenter = false,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )

            // 12 hour / 5-min index markers
            for (i in 0 until 12) {
                val angleDeg = -90f + (i * 30f)
                val angleRad = (angleDeg * PI / 180f).toFloat()

                val isCardinal = i % 3 == 0
                val tickLength = if (isCardinal) 16f else 9f
                val strokeW = if (isCardinal) 3.5f else 1.8f

                val startR = dialRadius - 6f
                val endR = startR - tickLength

                drawLine(
                    color = if (isCardinal) onSurfaceColor else onSurfaceVariantColor.copy(alpha = 0.6f),
                    start = Offset(centerOffset.x + startR * cos(angleRad), centerOffset.y + startR * sin(angleRad)),
                    end = Offset(centerOffset.x + endR * cos(angleRad), centerOffset.y + endR * sin(angleRad)),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }

            // Watch sweeping hand
            val handRad = (animatedAngle * PI / 180f).toFloat()
            val handLength = dialRadius * 0.76f
            val tailLength = dialRadius * 0.18f

            val handTip = Offset(
                centerOffset.x + handLength * cos(handRad),
                centerOffset.y + handLength * sin(handRad)
            )
            val handTail = Offset(
                centerOffset.x - tailLength * cos(handRad),
                centerOffset.y - tailLength * sin(handRad)
            )

            // Main tapered hand
            drawLine(
                color = accentColor,
                start = centerOffset,
                end = handTip,
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )

            // Counterweight tail
            drawLine(
                color = accentColor.copy(alpha = 0.8f),
                start = centerOffset,
                end = handTail,
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )

            // Center pinion hub
            drawCircle(
                color = surfaceColor,
                radius = 10f,
                center = centerOffset
            )
            drawCircle(
                color = accentColor,
                radius = 6.5f,
                center = centerOffset
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.7f),
                radius = 2.5f,
                center = centerOffset
            )
        }

        // Sub-chronometer digital readout & phase placed at 6 o'clock position
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = timeFormatted,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "${snapshot.phase.displayName} • C${snapshot.currentCycle}/${snapshot.totalCycles}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
