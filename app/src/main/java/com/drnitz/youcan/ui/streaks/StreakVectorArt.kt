package com.drnitz.youcan.ui.streaks

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.PinSoftCard
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StreakInsightsSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun formatStreakDuration(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/**
 * Custom Canvas two-tone flame vector inside a soft halo container.
 * Uses pre-allocated Path instances to avoid per-frame draw allocations.
 */
@Composable
fun StreakFlameEmblem(
    isActiveToday: Boolean,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = Color(0xFFFF7A33),
    surfaceColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val outerPath = remember { Path() }
    val innerCutoutPath = remember { Path() }
    val flameTop = if (isActiveToday) Color(0xFFFF9A3C) else primaryColor.copy(alpha = 0.72f)
    val flameBottom = if (isActiveToday) secondaryColor else primaryColor
    val haloColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Subtle crisp halo ring matching the reference top medallion
            drawCircle(
                color = surfaceColor.copy(alpha = 0.72f),
                radius = w * 0.46f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = haloColor,
                radius = w * 0.46f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Outer sculpted flame teardrop silhouette
            val topY = h * 0.16f
            val bottomY = h * 0.80f
            val sideX = w * 0.27f

            outerPath.reset()
            outerPath.moveTo(cx + w * 0.04f, topY)
            outerPath.cubicTo(
                cx + w * 0.20f, topY + h * 0.16f,
                cx + sideX, cy - h * 0.02f,
                cx + sideX * 0.92f, bottomY - h * 0.10f
            )
            outerPath.cubicTo(
                cx + w * 0.22f, bottomY + h * 0.02f,
                cx - w * 0.22f, bottomY + h * 0.02f,
                cx - sideX * 0.92f, bottomY - h * 0.10f
            )
            outerPath.cubicTo(
                cx - sideX, cy - h * 0.02f,
                cx - w * 0.15f, cy - h * 0.10f,
                cx - w * 0.06f, topY + h * 0.16f
            )
            outerPath.quadraticTo(
                cx - w * 0.01f, topY + h * 0.06f,
                cx + w * 0.04f, topY
            )
            outerPath.close()

            drawPath(
                path = outerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(flameTop, flameBottom),
                    startY = topY,
                    endY = bottomY
                )
            )

            // Carved inner flame negative-space teardrop matching reference vector styling
            innerCutoutPath.reset()
            val innerTopY = h * 0.44f
            val innerBottomY = h * 0.72f
            innerCutoutPath.moveTo(cx, innerTopY)
            innerCutoutPath.cubicTo(
                cx + w * 0.11f, innerTopY + h * 0.10f,
                cx + w * 0.12f, innerBottomY,
                cx, innerBottomY
            )
            innerCutoutPath.cubicTo(
                cx - w * 0.12f, innerBottomY,
                cx - w * 0.11f, innerTopY + h * 0.10f,
                cx, innerTopY
            )
            innerCutoutPath.close()

            drawPath(path = innerCutoutPath, color = surfaceColor)
        }
    }
}

/**
 * Custom Canvas beveled medallion coin representing a streak milestone tier.
 */
@Composable
fun StreakMedallionCoin(
    unlocked: Boolean = true,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val starPath = remember { Path() }
    val rimLight = if (unlocked) Color(0xFFFFE082) else Color(0xFF94A3B8).copy(alpha = 0.35f)
    val rimDark = if (unlocked) Color(0xFFE09F1F) else Color(0xFF64748B).copy(alpha = 0.45f)
    val innerFace = if (unlocked) Color(0xFFF6C23E) else Color(0xFF475569).copy(alpha = 0.25f)
    val starColor = if (unlocked) Color(0xFFFFF3B8) else Color(0xFFCBD5E1).copy(alpha = 0.5f)

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rOuter = this.size.minDimension * 0.46f

        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(rimLight, rimDark),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height)
            ),
            radius = rOuter,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = innerFace,
            radius = rOuter * 0.78f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = rimDark.copy(alpha = 0.55f),
            radius = rOuter * 0.78f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.8.dp.toPx())
        )

        // Pre-allocated 5-point star polygon
        starPath.reset()
        val outerR = rOuter * 0.45f
        val innerR = rOuter * 0.21f
        for (i in 0 until 10) {
            val angle = (-90.0 + i * 36.0) * PI / 180.0
            val r = if (i % 2 == 0) outerR else innerR
            val px = cx + (r * cos(angle)).toFloat()
            val py = cy + (r * sin(angle)).toFloat()
            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
        }
        starPath.close()
        drawPath(path = starPath, color = starColor)
    }
}

@Composable
fun YourStatsBentoCard(
    streakData: StreakData,
    insights: StreakInsightsSnapshot,
    onOpenInsights: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()

    PinSoftCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Your Stats",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatCell(
                    label = "Active",
                    value = "${insights.activeDays30d}d",
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = "Sessions",
                    value = "${insights.totalSessionsCount}",
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = "Best",
                    value = "${streakData.longestStreak}d",
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = "Focus",
                    value = formatStreakDuration(insights.totalMinutesAllTime),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Insights Pill Button (opens screen 2 modal from reference)
            Surface(
                onClick = {
                    haptic.lightClick()
                    onOpenInsights()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 40.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val insightCount = insights.insightMessages.size.coerceAtLeast(1)
                    Text(
                        text = "$insightCount Insight${if (insightCount == 1) "" else "s"} Available",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EarnedBadgeShowcaseCard(
    insights: StreakInsightsSnapshot,
    streakData: StreakData,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var showAllBadges by remember { mutableStateOf(false) }

    val highestDays = maxOf(streakData.currentStreak, streakData.longestStreak)
    val badgeProgress = if (insights.nextBadge != null && insights.nextBadge.requiredDays > 0) {
        (highestDays.toFloat() / insights.nextBadge.requiredDays.toFloat()).coerceIn(0.08f, 1f)
    } else 1f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                haptic.lightClick()
                showAllBadges = true
            },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = if (insights.currentBadge.requiredDays > 0) "Earned a Badge" else "Next Milestone",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = insights.currentBadge.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { badgeProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = Color(0xFFE09F1F),
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = insights.nextBadge?.let {
                        "${insights.daysToNextBadge} more day(s) to unlock ${it.title}"
                    } ?: "All streak milestones unlocked!",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                )
            }

            StreakMedallionCoin(
                unlocked = insights.currentBadge.requiredDays > 0,
                size = 58.dp
            )
        }
    }

    if (showAllBadges) {
        AlertDialog(
            onDismissRequest = { showAllBadges = false },
            title = {
                Text(
                    text = "Streak Milestones",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(StreakRepository.BADGE_TIERS) { tier ->
                        val unlocked = highestDays >= tier.requiredDays
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (unlocked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (unlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                StreakMedallionCoin(unlocked = unlocked, size = 44.dp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = tier.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${tier.requiredDays}d streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllBadges = false }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
fun WeeklyComparisonLineChart(
    thisWeekMinutes: List<Int>,
    lastWeekMinutes: List<Int>,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val primaryLine = remember { Path() }
    val primaryFill = remember { Path() }
    val secondaryLine = remember { Path() }

    val activeColor = MaterialTheme.colorScheme.primary
    val prevColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    val dayNames = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
    val dayInitials = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    val maxY = remember(thisWeekMinutes, lastWeekMinutes) {
        maxOf(
            thisWeekMinutes.maxOrNull() ?: 0,
            lastWeekMinutes.maxOrNull() ?: 0,
            30
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = selectedIndex,
            label = "weekly_line_tooltip"
        ) { idx ->
            if (idx != null) {
                val cur = thisWeekMinutes.getOrElse(idx) { 0 }
                val prev = lastWeekMinutes.getOrElse(idx) { 0 }
                Surface(
                    onClick = { selectedIndex = null },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${dayNames[idx]} • This week: ${cur}m • Last week: ${prev}m",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap any day to compare daily focus minutes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(144.dp)
                    .pointerInput(thisWeekMinutes, lastWeekMinutes) {
                        detectTapGestures { offset ->
                            if (size.width <= 0) return@detectTapGestures
                            val idx = ((offset.x / size.width.toFloat()) * 6f)
                                .let { kotlin.math.round(it).toInt() }
                                .coerceIn(0, 6)
                            haptic.lightClick()
                            selectedIndex = if (selectedIndex == idx) null else idx
                        }
                    }
            ) {
                val w = size.width
                val h = size.height - 8.dp.toPx()
                val topPad = 8.dp.toPx()
                val usableH = h - topPad
                val stepX = if (w > 0f) w / 6f else 0f

                // Horizontal grid lines (0, 50%, 100%)
                listOf(0f, 0.5f, 1f).forEach { level ->
                    val y = topPad + usableH * (1f - level)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Last week hairline path
                secondaryLine.reset()
                for (i in 0..6) {
                    val x = i * stepX
                    val ratio = (lastWeekMinutes.getOrElse(i) { 0 }.toFloat() / maxY.toFloat()).coerceIn(0f, 1f)
                    val y = topPad + usableH * (1f - ratio)
                    if (i == 0) secondaryLine.moveTo(x, y) else secondaryLine.lineTo(x, y)
                }
                drawPath(
                    path = secondaryLine,
                    color = prevColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // This week area + foreground vector curve
                primaryLine.reset()
                primaryFill.reset()
                for (i in 0..6) {
                    val x = i * stepX
                    val ratio = (thisWeekMinutes.getOrElse(i) { 0 }.toFloat() / maxY.toFloat()).coerceIn(0f, 1f)
                    val y = topPad + usableH * (1f - ratio)
                    if (i == 0) {
                        primaryLine.moveTo(x, y)
                        primaryFill.moveTo(x, topPad + usableH)
                        primaryFill.lineTo(x, y)
                    } else {
                        primaryLine.lineTo(x, y)
                        primaryFill.lineTo(x, y)
                    }
                    if (i == 6) {
                        primaryFill.lineTo(x, topPad + usableH)
                        primaryFill.close()
                    }
                }

                drawPath(
                    path = primaryFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(activeColor.copy(alpha = 0.20f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + usableH
                    )
                )
                drawPath(
                    path = primaryLine,
                    color = activeColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Highlight selected day point
                selectedIndex?.let { idx ->
                    val cur = thisWeekMinutes.getOrElse(idx) { 0 }
                    val ratio = (cur.toFloat() / maxY.toFloat()).coerceIn(0f, 1f)
                    val px = idx * stepX
                    val py = topPad + usableH * (1f - ratio)
                    drawLine(
                        color = activeColor.copy(alpha = 0.35f),
                        start = Offset(px, topPad),
                        end = Offset(px, topPad + usableH),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawCircle(
                        color = activeColor,
                        radius = 5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(144.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${maxY}m", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${maxY / 2}m", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("0", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 34.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayInitials.forEachIndexed { idx, letter ->
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selectedIndex == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentumInsightsSheet(
    insights: StreakInsightsSnapshot,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val delta = insights.weekOverWeekDeltaPercent

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Insights",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Primary narrative insight banner (matching screen 2 top card in reference)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = insights.insightMessages.firstOrNull()
                        ?: "Build steady daily focus sessions to unlock weekly comparison insights.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Weekly Focus Minutes",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "${insights.thisWeekTotalMinutes}m",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "This week",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${insights.lastWeekTotalMinutes}m",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Last week",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (delta != null) {
                val positive = delta >= 0
                val deltaColor = if (positive) Color(0xFF16A34A) else MaterialTheme.colorScheme.error
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                delta > 0 -> Icons.Rounded.TrendingUp
                                delta < 0 -> Icons.Rounded.TrendingDown
                                else -> Icons.Rounded.TrendingFlat
                            },
                            contentDescription = null,
                            tint = deltaColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${if (delta > 0) "+" else ""}$delta% from last week",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = deltaColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            WeeklyComparisonLineChart(
                thisWeekMinutes = insights.currentWeekMinutes,
                lastWeekMinutes = insights.previousWeekMinutes
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Done", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}
