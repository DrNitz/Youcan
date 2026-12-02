package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MinimalZenClock(
    snapshot: TimerSnapshot,
    size: Dp = 260.dp,
    strokeWidth: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val progressRatio = if (snapshot.totalSeconds > 0) {
        snapshot.remainingSeconds.toFloat() / snapshot.totalSeconds.toFloat()
    } else 1f

    val animatedSweep by animateFloatAsState(
        targetValue = progressRatio * 360f,
        label = "zen_sweep"
    )

    val extendedColors = LocalExtendedColors.current
    val accentColor = when (snapshot.phase) {
        TimerPhase.FOCUS -> MaterialTheme.colorScheme.primary
        TimerPhase.SHORT_BREAK -> extendedColors.phaseShortBreak
        TimerPhase.LONG_BREAK -> extendedColors.phaseLongBreak
    }

    // Gentle breathing pulse on the outer halo when actively running
    val isRunning = snapshot.status == TimerStatus.RUNNING
    val breathTransition = rememberInfiniteTransition(label = "zen_breath")
    val breathAlpha by if (isRunning) {
        breathTransition.animateFloat(
            initialValue = 0.12f,
            targetValue = 0.32f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breath_alpha"
        )
    } else {
        animateFloatAsState(targetValue = 0.15f, label = "idle_alpha")
    }

    val minutes = snapshot.remainingSeconds / 60
    val seconds = snapshot.remainingSeconds % 60
    val mmStr = String.format("%02d", minutes)
    val ssStr = String.format("%02d", seconds)

    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val centerOffset = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRimRadius = (this.size.minDimension / 2f) - 2.dp.toPx()
            val mainRadius = outerRimRadius - 6.dp.toPx() - strokePx / 2f
            val innerGuideRadius = mainRadius - strokePx / 2f - 5.dp.toPx()

            // Outer hairline concentric dial & precision ticks
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.22f),
                radius = outerRimRadius,
                center = centerOffset,
                style = Stroke(width = 1.dp.toPx())
            )
            drawConcentricTicks(
                center = centerOffset,
                outerRadius = outerRimRadius,
                tickLength = 2.5.dp.toPx(),
                majorTickLength = 4.5.dp.toPx(),
                tickCount = 24,
                majorEvery = 6,
                color = outlineVariantColor.copy(alpha = 0.25f),
                majorColor = accentColor.copy(alpha = 0.45f)
            )

            // Ambient breathing halo + recessed main track
            drawCircle(
                color = accentColor.copy(alpha = breathAlpha),
                radius = mainRadius,
                center = centerOffset,
                style = Stroke(width = strokePx * 1.45f)
            )
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.22f),
                radius = mainRadius,
                center = centerOffset,
                style = Stroke(width = strokePx)
            )

            // True inner concentric aperture guide ring
            drawCircle(
                color = outlineVariantColor.copy(alpha = 0.22f),
                radius = innerGuideRadius,
                center = centerOffset,
                style = Stroke(width = 1.dp.toPx())
            )

            // Dynamic sweep-gradient progress arc
            if (animatedSweep > 0.1f) {
                drawArcSweepGradient(
                    center = centerOffset,
                    radius = mainRadius,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    strokeWidth = strokePx,
                    startColor = accentColor.copy(alpha = 0.65f),
                    endColor = accentColor
                )

                val tipRad = ((-90f + animatedSweep) * PI / 180.0)
                val tipCenter = Offset(
                    x = centerOffset.x + mainRadius * cos(tipRad).toFloat(),
                    y = centerOffset.y + mainRadius * sin(tipRad).toFloat()
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = strokePx * 0.22f,
                    center = tipCenter
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated digits (minutes and seconds roll smoothly)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = mmStr,
                    transitionSpec = {
                        slideInVertically(animationSpec = tween(240)) { it / 3 } + fadeIn() togetherWith
                                slideOutVertically(animationSpec = tween(200)) { -it / 3 } + fadeOut()
                    },
                    label = "zen_mm"
                ) { mm ->
                    Text(
                        text = mm,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Text(
                    text = ":",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                AnimatedContent(
                    targetState = ssStr,
                    transitionSpec = {
                        slideInVertically(animationSpec = tween(200)) { it / 3 } + fadeIn() togetherWith
                                slideOutVertically(animationSpec = tween(180)) { -it / 3 } + fadeOut()
                    },
                    label = "zen_ss"
                ) { ss ->
                    Text(
                        text = ss,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Phase and Cycle badge
            Text(
                text = snapshot.phase.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Cycle Indicator Dots (Tactile pills)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (cycle in 1..snapshot.totalCycles) {
                    val isPast = cycle < snapshot.currentCycle
                    val isCurrent = cycle == snapshot.currentCycle

                    val dotWidth by animateFloatAsState(
                        targetValue = if (isCurrent) 18f else 6f,
                        animationSpec = spring(),
                        label = "dot_width"
                    )

                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dotWidth.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                when {
                                    isCurrent -> accentColor
                                    isPast -> accentColor.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                }
                            )
                    )
                }
            }
        }
    }
}
