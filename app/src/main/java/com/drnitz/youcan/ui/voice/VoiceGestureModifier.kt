package com.drnitz.youcan.ui.voice

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Cleanly separates a quick tap from a sustained hold (>= [holdThresholdMs]) so that
 * tapping a mic button never triggers push-to-talk start/stop on finger release.
 */
fun Modifier.voiceMicGestures(
    holdThresholdMs: Long = 320L,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit
): Modifier = pointerInput(holdThresholdMs) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val releasedEarly = withTimeoutOrNull(holdThresholdMs) {
            waitForUpOrCancellation()
        }
        if (releasedEarly != null) {
            onTap()
        } else {
            onHoldStart()
            waitForUpOrCancellation()
            onHoldEnd()
        }
    }
}
