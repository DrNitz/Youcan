package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.LocalExtendedColors
import com.drnitz.youcan.core.designsystem.components.drawArcSweepGradient
import com.drnitz.youcan.core.designsystem.components.drawConcentricTicks
import com.drnitz.youcan.domain.model.TimerPhase
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PlanetaryOrbitClock(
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

    // Slow celestial pulse around core
    val breathTransition = rememberInfiniteTransition(label = "planet_pulse")
    val pulseGlow by if (isRunning) {
        breathTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(4000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "core_pulse"
        )
    } else {
        animateFloatAsState(targetValue = 1f, label = "idle_pulse")
    }

    // Moon orbital angle (from -90 deg top, sweeping clockwise)
    val moonAngle = -90f + (1f - progressRatio) * 360f

    val minutes = snapshot.remainingSeconds / 60
    val seconds = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", minutes, seconds)

    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val orbitRadius = (w.coerceAtMost(h) / 2f) - 16f
            val outerOrbitRadius = orbitRadius + 10f
            val innerRingRadius = orbitRadius * 0.72f

            // 1. Subtle Outer Star Dust Orbit Ring + precision orbital ticks
            drawCircle(
                color = outlineColor.copy(alpha = 0.25f),
                radius = outerOrbitRadius,
                center = Offset(cx, cy),
                style = Stroke(
                    width = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 10f), 0f)
                )
            )
            drawConcentricTicks(
                center = Offset(cx, cy),
                outerRadius = outerOrbitRadius,
                tickLength = 3.dp.toPx(),
                majorTickLength = 5.dp.toPx(),
                tickCount = 24,
                majorEvery = 6,
                color = outlineColor.copy(alpha = 0.22f),
                majorColor = accentColor.copy(alpha = 0.45f)
            )

            // 2. Primary Planetary Orbit Path
            drawCircle(
                color = outlineColor.copy(alpha = 0.35f),
                radius = orbitRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )

            // 3. Swept Orbit Arc (Remaining Time Trail) aligned cleanly to 12 o'clock
            val sweepDeg = progressRatio * 360f
            drawArcSweepGradient(
                center = Offset(cx, cy),
                radius = orbitRadius,
                startAngle = -90f,
                sweepAngle = -sweepDeg,
                strokeWidth = 3.5.dp.toPx(),
                startColor = accentColor,
                endColor = accentColor.copy(alpha = 0.14f)
            )

            // 4. Orbiting Moon / Satellite
            val rad = Math.toRadians(moonAngle.toDouble())
            val moonX = cx + orbitRadius * cos(rad).toFloat()
            val moonY = cy + orbitRadius * sin(rad).toFloat()

            // Moon halo & body
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = 10f * pulseGlow,
                center = Offset(moonX, moonY)
            )
            drawCircle(
                color = accentColor,
                radius = 5.5f,
                center = Offset(moonX, moonY)
            )

            // 5. Inner Core Celestial Disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.15f * pulseGlow),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = innerRingRadius
                ),
                radius = innerRingRadius,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = outlineColor.copy(alpha = 0.2f),
                radius = innerRingRadius * 0.95f,
                center = Offset(cx, cy),
                style = Stroke(width = 1f)
            )
        }

        // Central Celestial Core Time
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = snapshot.phase.name.replace('_', ' '),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = accentColor
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = timeFormatted,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${(progressRatio * 100).toInt()}% ORBIT",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
