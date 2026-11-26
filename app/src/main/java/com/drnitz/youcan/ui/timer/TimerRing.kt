package com.drnitz.youcan.ui.timer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.ui.timer.clocks.TimerClockFace

@Composable
fun TimerRing(
    snapshot: TimerSnapshot,
    size: Dp = 260.dp,
    strokeWidth: Dp = 10.dp,
    clockStyle: ClockStyle = ClockStyle.MINIMAL_ZEN,
    modifier: Modifier = Modifier
) {
    TimerClockFace(
        snapshot = snapshot,
        clockStyle = clockStyle,
        size = size,
        modifier = modifier
    )
}
