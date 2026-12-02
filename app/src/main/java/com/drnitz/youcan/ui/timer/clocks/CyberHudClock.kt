package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CyberHudClock(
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

    // Slow tactical radar sweep rotation
    val infiniteTransition = rememberInfiniteTransition(label = "cyber_hud_anim")
    val radarAngle by if (isRunning) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_sweep"
        )
    } else {
        animateFloatAsState(targetValue = 0f, label = "idle_radar")
    }

    val animatedSweep by animateFloatAsState(
        targetValue = progressRatio * 360f,
        label = "hud_sweep"
    )

    val minutes = snapshot.remainingSeconds / 60
    val seconds = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", minutes, seconds)

    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val outerRadius = (w.coerceAtMost(h) / 2f) - 12f
            val midRadius = outerRadius * 0.82f
            val innerRadius = outerRadius * 0.62f

            // 1. Tactical Outer Corner Brackets (0, 90, 180, 270)
            val bracketLen = outerRadius * 0.18f
            for (quadrant in 0..3) {
                val baseAngle = quadrant * 90.0
                val radStart = Math.toRadians(baseAngle - 8.0)
                val radEnd = Math.toRadians(baseAngle + 8.0)

                val x1 = cx + outerRadius * cos(radStart).toFloat()
                val y1 = cy + outerRadius * sin(radStart).toFloat()
                val x2 = cx + outerRadius * cos(radEnd).toFloat()
                val y2 = cy + outerRadius * sin(radEnd).toFloat()

                drawLine(
                    color = accentColor.copy(alpha = 0.85f),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // 2. Outer Progress Arc
            drawArc(
                color = outlineColor.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 3.5f),
                topLeft = Offset(cx - outerRadius, cy - outerRadius),
                size = Size(outerRadius * 2, outerRadius * 2)
            )

            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = -animatedSweep,
                useCenter = false,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
                topLeft = Offset(cx - outerRadius, cy - outerRadius),
                size = Size(outerRadius * 2, outerRadius * 2)
            )

            // 3. Middle Telemetry 24-tick graduation ring
            val tickCount = 24
            for (i in 0 until tickCount) {
                val tickAngle = (i * 360f / tickCount) - 90f
                val isMajor = i % 6 == 0
                val tickLen = if (isMajor) 9f else 4.5f
                val rad = Math.toRadians(tickAngle.toDouble())

                val startR = midRadius - tickLen
                val endR = midRadius

                val sx = cx + startR * cos(rad).toFloat()
                val sy = cy + startR * sin(rad).toFloat()
                val ex = cx + endR * cos(rad).toFloat()
                val ey = cy + endR * sin(rad).toFloat()

                drawLine(
                    color = if (isMajor) accentColor.copy(alpha = 0.7f) else outlineColor.copy(alpha = 0.4f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isMajor) 2.5f else 1.5f,
                    cap = StrokeCap.Round
                )
            }

            // 4. Subtle Rotating Tactical Radar Needle
            if (isRunning) {
                val sweepRad = Math.toRadians((radarAngle - 90.0))
                val needleX = cx + innerRadius * cos(sweepRad).toFloat()
                val needleY = cy + innerRadius * sin(sweepRad).toFloat()

                drawLine(
                    color = accentColor.copy(alpha = 0.35f),
                    start = Offset(cx, cy),
                    end = Offset(needleX, needleY),
                    strokeWidth = 1.8f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.8f),
                    radius = 3f,
                    center = Offset(needleX, needleY)
                )
            }

            // 5. Angular Inner Reticle Box
            val reticleHalf = innerRadius * 0.78f
            val notch = 12f
            val reticlePath = Path().apply {
                moveTo(cx - reticleHalf + notch, cy - reticleHalf)
                lineTo(cx + reticleHalf - notch, cy - reticleHalf)
                lineTo(cx + reticleHalf, cy - reticleHalf + notch)
                lineTo(cx + reticleHalf, cy + reticleHalf - notch)
                lineTo(cx + reticleHalf - notch, cy + reticleHalf)
                lineTo(cx - reticleHalf + notch, cy + reticleHalf)
                lineTo(cx - reticleHalf, cy + reticleHalf - notch)
                lineTo(cx - reticleHalf, cy - reticleHalf + notch)
                close()
            }
            drawPath(
                path = reticlePath,
                color = outlineColor.copy(alpha = 0.35f),
                style = Stroke(width = 1.5f)
            )
        }

        // Tactical Monospace Digital HUD Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "SYS // ${snapshot.phase.name}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                ),
                color = accentColor
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = timeFormatted,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isRunning) "SYNC.ACTIVE" else "SYNC.STANDBY",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
