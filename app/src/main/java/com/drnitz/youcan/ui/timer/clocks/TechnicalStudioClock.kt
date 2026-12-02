package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TechnicalStudioClock(
    snapshot: TimerSnapshot,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    val progressRatio = if (snapshot.totalSeconds > 0) {
        snapshot.remainingSeconds.toFloat() / snapshot.totalSeconds.toFloat()
    } else 1f

    val animatedSweep by animateFloatAsState(
        targetValue = progressRatio * 360f,
        label = "studio_sweep"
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
    val percentText = (progressRatio * 100).toInt()

    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val centerOffset = center
            val outerRadius = size.toPx() / 2f - 8f

            // Outer gauge boundary
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.3f),
                radius = outerRadius,
                style = Stroke(width = 1.5f)
            )

            // Inner boundary
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.15f),
                radius = outerRadius - 28f,
                style = Stroke(width = 1f)
            )

            // Precision 60-tick dial
            val remainingDeg = progressRatio * 360f
            for (i in 0 until 60) {
                val tickAngleDeg = -90f + (i * 6f)
                val tickAngleRad = (tickAngleDeg * PI / 180f).toFloat()

                val isMajor = i % 5 == 0
                val tickLen = if (isMajor) 22f else 12f
                val strokeW = if (isMajor) 3f else 1.5f

                val startRadius = outerRadius - 4f
                val endRadius = startRadius - tickLen

                val p1 = Offset(
                    centerOffset.x + startRadius * cos(tickAngleRad),
                    centerOffset.y + startRadius * sin(tickAngleRad)
                )
                val p2 = Offset(
                    centerOffset.x + endRadius * cos(tickAngleRad),
                    centerOffset.y + endRadius * sin(tickAngleRad)
                )

                // Current degree from -90
                val tickRelDeg = i * 6f
                val isTickActive = tickRelDeg <= remainingDeg

                val tickColor = if (isTickActive) {
                    if (isMajor) accentColor else accentColor.copy(alpha = 0.85f)
                } else {
                    outlineColor.copy(alpha = 0.22f)
                }

                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }

            // Inner thin accent progress arc
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
        }

        // Tactical Studio Center Readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Technical Tag
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "STUDIO // ${snapshot.phase.name}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main Monospace Readout
            AnimatedContent(
                targetState = timeFormatted,
                transitionSpec = {
                    slideInVertically(animationSpec = tween(180)) { it / 3 } + fadeIn() togetherWith
                            slideOutVertically(animationSpec = tween(150)) { -it / 3 } + fadeOut()
                },
                label = "studio_time"
            ) { time ->
                Text(
                    text = time,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Bottom telemetry readout
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REMAIN $percentText%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = "CYC ${snapshot.currentCycle}/${snapshot.totalCycles}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor
                )
            }
        }
    }
}
