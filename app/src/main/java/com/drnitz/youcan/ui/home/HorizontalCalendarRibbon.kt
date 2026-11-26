package com.drnitz.youcan.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.tactileSurface
import com.drnitz.youcan.core.util.rememberHapticFeedback
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Addictive Themed Horizontal Calendar Ribbon ("Timeline Ribbon").
 *
 * Implements a 30-day snapping date carousel with spring scale bounce,
 * directional theme gradient fill on selection, and multi-colored status glow pips
 * (Tasks, Milestones, and Reminders).
 */
@Composable
fun HorizontalCalendarRibbon(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    taskDates: Set<LocalDate> = emptySet(),
    milestoneDates: Set<LocalDate> = emptySet(),
    reminderDates: Set<LocalDate> = emptySet(),
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    // 31 days total: past 7 days to next 23 days
    val dates = remember(today) {
        (-7..23).map { today.plusDays(it.toLong()) }
    }

    val todayIndex = remember(dates, today) {
        val idx = dates.indexOf(today)
        if (idx >= 0) idx else 7
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (todayIndex - 2).coerceAtLeast(0))

    // Format current month & year display for selected date
    val monthYearText = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Month / Today Jump Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthYearText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(
                visible = selectedDate != today,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    onClick = {
                        haptic.lightClick()
                        onDateSelected(today)
                        scope.launch {
                            listState.animateScrollToItem((todayIndex - 2).coerceAtLeast(0))
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Horizontal Snapping Date Capsules
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(dates, key = { _, date -> date.toEpochDay() }) { index, date ->
                val isSelected = date == selectedDate
                val isToday = date == today

                val scaleAnim by animateFloatAsState(
                    targetValue = if (isSelected) 1.06f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "DateScale_$index"
                )

                val dayOfWeekLabel = remember(date, isToday) {
                    if (isToday) "TODAY"
                    else date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
                }

                val hasTasks = date in taskDates
                val hasMilestone = date in milestoneDates
                val hasReminder = date in reminderDates

                DateCapsule(
                    date = date,
                    dayOfWeekLabel = dayOfWeekLabel,
                    isSelected = isSelected,
                    isToday = isToday,
                    scale = scaleAnim,
                    hasTasks = hasTasks,
                    hasMilestone = hasMilestone,
                    hasReminder = hasReminder,
                    onClick = {
                        haptic.lightClick()
                        onDateSelected(date)
                    }
                )
            }
        }
    }
}

@Composable
private fun DateCapsule(
    date: LocalDate,
    dayOfWeekLabel: String,
    isSelected: Boolean,
    isToday: Boolean,
    scale: Float,
    hasTasks: Boolean,
    hasMilestone: Boolean,
    hasReminder: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    val selectedGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
        )
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .width(54.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (isSelected) {
                    Modifier
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(18.dp), ambientColor = MaterialTheme.colorScheme.primary)
                        .background(selectedGradient)
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp)
                        )
                } else {
                    Modifier
                        .tactileSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            borderAlpha = if (isToday) 0.45f else 0.15f
                        )
                        .then(
                            if (isToday) {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    RoundedCornerShape(18.dp)
                                )
                            } else Modifier
                        )
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Day of Week Label
            Text(
                text = dayOfWeekLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isToday) 9.sp else 10.sp,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                ),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                },
                maxLines = 1
            )

            // Day Number
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                ),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            // Dynamic Status Pips Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(6.dp)
            ) {
                if (hasTasks) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                }

                if (hasMilestone) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.tertiary
                            )
                    )
                }

                if (hasReminder) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.secondary
                            )
                    )
                }

                if (!hasTasks && !hasMilestone && !hasReminder) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
                            )
                    )
                }
            }
        }
    }
}
