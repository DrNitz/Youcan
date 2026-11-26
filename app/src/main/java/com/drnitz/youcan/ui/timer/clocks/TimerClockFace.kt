package com.drnitz.youcan.ui.timer.clocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.domain.model.TimerSnapshot

@Composable
fun TimerClockFace(
    snapshot: TimerSnapshot,
    clockStyle: ClockStyle,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = clockStyle,
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.94f, animationSpec = tween(300)) togetherWith
                        fadeOut(animationSpec = tween(220)) + scaleOut(targetScale = 1.04f, animationSpec = tween(220))
            },
            label = "clock_style_switch"
        ) { style ->
            when (style) {
                ClockStyle.MINIMAL_ZEN -> MinimalZenClock(snapshot = snapshot, size = size)
                ClockStyle.TECHNICAL_STUDIO -> TechnicalStudioClock(snapshot = snapshot, size = size)
                ClockStyle.CLASSIC_ANALOG -> ClassicAnalogClock(snapshot = snapshot, size = size)
                ClockStyle.RETRO_FLIP -> RetroFlipClock(snapshot = snapshot, size = size)
                ClockStyle.HOURGLASS_FLOW -> HourglassFlowClock(snapshot = snapshot, size = size)
                ClockStyle.CYBER_HUD -> CyberHudClock(snapshot = snapshot, size = size)
                ClockStyle.PLANETARY_ORBIT -> PlanetaryOrbitClock(snapshot = snapshot, size = size)
                ClockStyle.BINARY_MATRIX -> BinaryMatrixClock(snapshot = snapshot, size = size)
            }
        }
    }
}
