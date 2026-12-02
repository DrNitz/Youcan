package com.drnitz.youcan.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDateTime

const val WIDE_SCREEN_BREAKPOINT_DP = 600
const val EXPANDED_SCREEN_BREAKPOINT_DP = 840
val MIN_TOUCH_TARGET_DP = 48.dp

/**
 * Three-tier width breakpoint aligned with Material 3 window size classes:
 * - [COMPACT]: phones (`< 600.dp`)
 * - [MEDIUM]: foldables / small tablets (`600.dp..839.dp`)
 * - [EXPANDED]: large tablets / landscape desktops (`>= 840.dp`)
 */
enum class AppWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Composable
fun rememberWindowWidthClass(): AppWindowWidthClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= EXPANDED_SCREEN_BREAKPOINT_DP -> AppWindowWidthClass.EXPANDED
        widthDp >= WIDE_SCREEN_BREAKPOINT_DP -> AppWindowWidthClass.MEDIUM
        else -> AppWindowWidthClass.COMPACT
    }
}

/**
 * Wraps a visually compact interactive element in at least a 48.dp x 48.dp touch target
 * so tap accuracy complies with mobile accessibility without inflating the visual chrome.
 */
@Composable
fun MinTouchTargetBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = MIN_TOUCH_TARGET_DP,
    minHeight: Dp = MIN_TOUCH_TARGET_DP,
    clipShape: Shape = RoundedCornerShape(12.dp),
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .clip(clipShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Returns the bottom scroll padding needed so list content clears the compact-phone
 * floating Hub/Mic bar (64.dp above navigation bar insets) and an optional FAB.
 */
@Composable
fun rememberBottomOverlayClearance(
    hasFab: Boolean = false,
    basePadding: Dp = 16.dp
): Dp {
    val isWideScreen = rememberWindowWidthClass() != AppWindowWidthClass.COMPACT
    val overlayClearance = if (isWideScreen) 0.dp else 80.dp
    val fabClearance = if (hasFab) 76.dp else 0.dp
    return overlayClearance + fabClearance + basePadding
}

/**
 * Returns the bottom margin above navigation bar insets for a bottom-end FAB
 * so it clears the compact-phone Hub/Mic bar without floating mid-screen on tablets.
 */
@Composable
fun rememberFabBottomMargin(): Dp {
    val isWideScreen = rememberWindowWidthClass() != AppWindowWidthClass.COMPACT
    return if (isWideScreen) 24.dp else 84.dp
}

/**
 * Emits the current [LocalDateTime] and refreshes at each wall-clock minute boundary so
 * time-sensitive schedule/reminder statuses flip to Missed automatically without polling.
 */
@Composable
fun rememberCurrentMinuteDateTime(): LocalDateTime {
    var current by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            current = now
            val millisIntoMinute = now.second * 1000L + now.nano / 1_000_000L
            val delayMillis = (60_000L - millisIntoMinute).coerceIn(500L, 60_500L)
            delay(delayMillis)
        }
    }
    return current
}
