package com.drnitz.youcan.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Formats a minute total into a concise duration label without dropping sub-hour focus time.
 */
internal fun formatFocusDuration(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val hours = safe / 60
    val mins = safe % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

/**
 * Converts bucketed second totals into integer minutes whose sum matches [targetTotalMinutes]
 * via largest-remainder apportionment so breakdown totals align with the hero summary.
 */
internal fun <K> apportionMinutesBySeconds(
    bucketSeconds: Map<K, Int>,
    targetTotalMinutes: Int = bucketSeconds.values.sum() / 60
): Map<K, Int> {
    if (bucketSeconds.isEmpty()) return emptyMap()
    val result = bucketSeconds.mapValues { (_, secs) -> secs.coerceAtLeast(0) / 60 }.toMutableMap()
    val currentSum = result.values.sum()
    var remainderMinutes = (targetTotalMinutes - currentSum).coerceAtLeast(0)
    if (remainderMinutes > 0) {
        val rankedKeys = bucketSeconds.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value % 60 }
            .map { it.key }
        for (key in rankedKeys) {
            if (remainderMinutes <= 0) break
            result[key] = (result[key] ?: 0) + 1
            remainderMinutes--
        }
    }
    return result
}

/**
 * Subtle surface container following Material 3 surface luminance with hairline borders
 * and an optional subtle gradient wash.
 */
@Composable
internal fun AnalyticsCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    backgroundBrush: Brush? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (backgroundBrush != null) Modifier.background(backgroundBrush) else Modifier)
                .padding(contentPadding),
            content = content
        )
    }
}
