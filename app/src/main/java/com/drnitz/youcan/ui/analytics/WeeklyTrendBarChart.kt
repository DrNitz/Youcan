package com.drnitz.youcan.ui.analytics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeeklyTrendBarChart(
    past7DaysMinutes: Map<LocalDate, Int>,
    dailyGoalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    val days = remember(today) { (0..6).map { today.minusDays(it.toLong()) }.reversed() }
    val goalMins = dailyGoalMinutes.coerceAtLeast(1)
    val maxMinutes = remember(past7DaysMinutes, goalMins) {
        (past7DaysMinutes.values.maxOrNull() ?: goalMins)
            .coerceAtLeast(goalMins)
            .coerceAtLeast(60)
    }

    var selectedDate by remember { mutableStateOf(today) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    var animTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(past7DaysMinutes) {
        animTarget = 1f
    }
    val barFillScale by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "BarChartEntrance"
    )

    val emeraldTop = MaterialTheme.colorScheme.primary
    val skyBottom = Color(0xFF0EA5E9)
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val selectedTrackColor = skyBottom.copy(alpha = 0.14f)
    val selectedMinutes = past7DaysMinutes[selectedDate] ?: 0
    val selectedGoalPct = ((selectedMinutes.toFloat() / goalMins.toFloat()) * 100).toInt()

    fun selectDayAtX(xPos: Float, widthPx: Float) {
        if (widthPx <= 0f || days.isEmpty()) return
        val slotWidth = widthPx / days.size
        val index = (xPos / slotWidth).toInt().coerceIn(0, days.lastIndex)
        val newDate = days[index]
        if (selectedDate != newDate) {
            selectedDate = newDate
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    AnalyticsCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Focus over the last 7 days",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Goal ${formatFocusDuration(goalMins)}/d",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedContent(
            targetState = selectedDate to selectedMinutes,
            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
            label = "BarReadout"
        ) { (date, mins) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = formatFocusDuration(mins),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (mins >= goalMins) emeraldTop else skyBottom,
                        maxLines = 1
                    )
                    Text(
                        text = if (date == today) "  today" else "  ${date.format(dateFormatter)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (selectedGoalPct >= 100) "Goal met ($selectedGoalPct%)" else "$selectedGoalPct% of goal",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (selectedGoalPct >= 100) emeraldTop else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .pointerInput(days) {
                    detectTapGestures { offset -> selectDayAtX(offset.x, size.width.toFloat()) }
                }
                .pointerInput(days) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> selectDayAtX(offset.x, size.width.toFloat()) },
                        onHorizontalDrag = { change, _ ->
                            selectDayAtX(change.position.x, size.width.toFloat())
                            change.consume()
                        }
                    )
                }
        ) {
            val totalWidth = size.width
            val availableHeight = size.height
            val slotWidth = totalWidth / days.size
            val barWidth = (slotWidth * 0.48f).coerceAtMost(26.dp.toPx())
            val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

            val goalRatio = (goalMins.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
            val goalY = availableHeight - (availableHeight * goalRatio)
            drawLine(
                color = skyBottom.copy(alpha = 0.35f),
                start = Offset(0f, goalY),
                end = Offset(totalWidth, goalY),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            days.forEachIndexed { index, date ->
                val minutes = past7DaysMinutes[date] ?: 0
                val ratio = (minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                val barHeight = (availableHeight * ratio * barFillScale).coerceAtLeast(if (minutes > 0) 8.dp.toPx() else 0f)

                val x = (slotWidth * index) + ((slotWidth - barWidth) / 2f)
                val y = availableHeight - barHeight
                val isSelected = (selectedDate == date)

                drawRoundRect(
                    color = if (isSelected) selectedTrackColor else trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, availableHeight),
                    cornerRadius = barRadius
                )

                if (minutes > 0 && barHeight > 0f) {
                    val topColor = when {
                        isSelected -> skyBottom
                        minutes >= goalMins -> emeraldTop
                        else -> skyBottom.copy(alpha = 0.72f)
                    }
                    val bottomColor = when {
                        isSelected -> emeraldTop
                        minutes >= goalMins -> skyBottom.copy(alpha = 0.78f)
                        else -> emeraldTop.copy(alpha = 0.55f)
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, bottomColor),
                            startY = y,
                            endY = availableHeight
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = barRadius
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { date ->
                val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2)
                val isSelected = (selectedDate == date)
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) skyBottom else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
