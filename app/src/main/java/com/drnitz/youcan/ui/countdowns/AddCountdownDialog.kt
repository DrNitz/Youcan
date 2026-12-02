package com.drnitz.youcan.ui.countdowns

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import com.drnitz.youcan.domain.model.CountdownRoadmapEngine
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import com.drnitz.youcan.ui.tasks.CustomCalendarPickerDialog
import com.drnitz.youcan.ui.tasks.CustomTimePickerDialog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private data class DraftPhase(
    val title: String,
    val days: Int,
    val colorHex: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCountdownDialog(
    editingCountdown: CountdownItem? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        subject: String,
        targetEpochMillis: Long,
        reminderOffsetsMinutes: List<Int>,
        dailyTargetMinutes: Int,
        phases: List<CountdownPhaseItem>
    ) -> Unit
) {
    val haptic = rememberHapticFeedback()
    val zoneId = remember { ZoneId.systemDefault() }

    val initialDateTime = remember(editingCountdown) {
        if (editingCountdown != null) {
            Instant.ofEpochMilli(editingCountdown.targetEpochMillis).atZone(zoneId).toLocalDateTime()
        } else {
            LocalDateTime.of(LocalDate.now().plusWeeks(2), LocalTime.of(9, 0))
        }
    }

    var title by remember { mutableStateOf(editingCountdown?.title ?: "") }
    var subject by remember { mutableStateOf(editingCountdown?.subject ?: "") }
    var selectedDate by remember { mutableStateOf(initialDateTime.toLocalDate()) }
    var selectedHour by remember { mutableIntStateOf(initialDateTime.hour) }
    var selectedMinute by remember { mutableIntStateOf(initialDateTime.minute) }

    var dailyTargetMinutes by remember { mutableIntStateOf(editingCountdown?.dailyTargetMinutes ?: 0) }
    var showCustomTargetInput by remember {
        val initial = editingCountdown?.dailyTargetMinutes ?: 0
        mutableStateOf(initial > 0 && initial !in listOf(60, 120, 240, 360, 480))
    }
    var customHoursText by remember {
        val mins = editingCountdown?.dailyTargetMinutes ?: 0
        mutableStateOf(if (mins > 0) String.format("%.1f", mins / 60f).removeSuffix(".0") else "")
    }

    val draftPhases = remember {
        mutableStateListOf<DraftPhase>().apply {
            editingCountdown?.phases?.sortedBy { it.orderIndex }?.forEach { p ->
                add(DraftPhase(p.title, p.durationDays, p.colorHex))
            }
        }
    }
    var showPhasesSection by remember { mutableStateOf(draftPhases.isNotEmpty()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val formattedTime = remember(selectedHour, selectedMinute) {
        LocalTime.of(selectedHour, selectedMinute).format(timeFormatter)
    }

    val targetDateTime = remember(selectedDate, selectedHour, selectedMinute) {
        LocalDateTime.of(selectedDate, LocalTime.of(selectedHour, selectedMinute))
    }
    val targetMillis = remember(targetDateTime, zoneId) {
        targetDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }
    val liveRemaining = remember(targetMillis) {
        CountdownTimeCalculator.calculate(targetMillis)
    }

    val anchorStartDate = remember(editingCountdown) {
        if (editingCountdown != null) {
            Instant.ofEpochMilli(editingCountdown.startEpochMillis).atZone(zoneId).toLocalDate()
        } else {
            LocalDate.now(zoneId)
        }
    }
    val totalWindowDays = remember(anchorStartDate, selectedDate) {
        ChronoUnit.DAYS.between(anchorStartDate, selectedDate).toInt().coerceAtLeast(1)
    }

    val availableOffsets = remember {
        listOf(
            1440 to "1 Day before",
            720 to "12 Hours before",
            120 to "2 Hours before",
            60 to "1 Hour before",
            15 to "15 Min before"
        )
    }
    val selectedOffsets = remember {
        mutableStateListOf<Int>().apply {
            addAll(editingCountdown?.reminderOffsetsMinutes ?: listOf(1440, 60))
        }
    }

    if (showDatePicker) {
        CustomCalendarPickerDialog(
            initialDate = selectedDate,
            onDateSelected = {
                selectedDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        CustomTimePickerDialog(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            onTimeSelected = { h, m ->
                selectedHour = h
                selectedMinute = m
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text(
                    text = if (editingCountdown != null) "EDIT GOAL ROADMAP" else "TARGET MILESTONE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (editingCountdown != null) "Update Countdown" else "New Countdown",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal or Milestone Title") },
                    placeholder = { Text("e.g. Anatomy Finals, Marathon, App Launch") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Focus / Category Tag (Optional)") },
                    placeholder = { Text("e.g. Study, Coding, Training, Home") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Date Picker Card
                Text(
                    text = "TARGET DATE & TIME",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            haptic.lightClick()
                            showDatePicker = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(1.35f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedDate.format(dateFormatter),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.lightClick()
                            showTimePicker = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(0.95f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val presets = listOf(
                        "+1 Week" to 7L,
                        "+2 Weeks" to 14L,
                        "+1 Month" to 30L,
                        "+3 Months" to 90L
                    )
                    items(presets) { (label, days) ->
                        Surface(
                            onClick = {
                                haptic.lightClick()
                                selectedDate = LocalDate.now().plusDays(days)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Daily Focus Goal -> Star Reward Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFF5B700),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "DAILY FOCUS TARGET (EARN ★)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.0.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val targetChips = listOf(
                        0 to "Off",
                        60 to "1h",
                        120 to "2h",
                        240 to "4h",
                        360 to "6h",
                        480 to "8h"
                    )
                    targetChips.forEach { (mins, label) ->
                        val isSelected = !showCustomTargetInput && dailyTargetMinutes == mins
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.lightClick()
                                showCustomTargetInput = false
                                dailyTargetMinutes = mins
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                    FilterChip(
                        selected = showCustomTargetInput,
                        onClick = {
                            haptic.lightClick()
                            showCustomTargetInput = true
                        },
                        label = { Text("Custom", fontSize = 11.sp) }
                    )
                }

                AnimatedVisibility(visible = showCustomTargetInput) {
                    OutlinedTextField(
                        value = customHoursText,
                        onValueChange = { raw ->
                            customHoursText = raw
                            val parsedHours = raw.toFloatOrNull()
                            if (parsedHours != null && parsedHours > 0f) {
                                dailyTargetMinutes = (parsedHours * 60f).toInt().coerceIn(5, 1440)
                            }
                        },
                        label = { Text("Hours per day (e.g. 1.5 or 5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Phased Breakdown Builder
                Surface(
                    onClick = {
                        haptic.lightClick()
                        showPhasesSection = !showPhasesSection
                        if (showPhasesSection && draftPhases.isEmpty()) {
                            draftPhases.add(
                                DraftPhase(
                                    title = subject.ifBlank { "Phase 1" },
                                    days = totalWindowDays.coerceAtLeast(1),
                                    colorHex = CountdownRoadmapEngine.colorForPhaseIndex(0)
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAY-BY-DAY BREAKDOWN (OPTIONAL)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            val sumDays = draftPhases.sumOf { it.days }
                            Text(
                                text = if (draftPhases.isEmpty()) {
                                    "Split into blocks (e.g., 7d Anatomy, 2d Physio)"
                                } else {
                                    "${draftPhases.size} blocks • ${sumDays}d planned / ${totalWindowDays}d window"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (showPhasesSection) "Hide" else "Customize",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showPhasesSection,
                    enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (draftPhases.isNotEmpty()) {
                            SegmentedPhaseTimelineBar(
                                phases = draftPhases.mapIndexed { idx, p ->
                                    CountdownPhaseItem(
                                        orderIndex = idx,
                                        title = p.title,
                                        durationDays = p.days,
                                        colorHex = p.colorHex
                                    )
                                },
                                activePhase = null
                            )
                        }

                        draftPhases.forEachIndexed { idx, phase ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(phase.colorHex))
                                    )
                                    OutlinedTextField(
                                        value = phase.title,
                                        onValueChange = { updated ->
                                            draftPhases[idx] = phase.copy(title = updated)
                                        },
                                        placeholder = { Text("Block name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        MinTouchTargetBox(
                                            onClick = {
                                                if (phase.days > 1) {
                                                    draftPhases[idx] = phase.copy(days = phase.days - 1)
                                                }
                                            },
                                            minWidth = 44.dp,
                                            minHeight = 44.dp,
                                            clipShape = CircleShape
                                        ) {
                                            Icon(
                                                Icons.Rounded.Remove,
                                                contentDescription = "Decrease days",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "${phase.days}d",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                        MinTouchTargetBox(
                                            onClick = {
                                                draftPhases[idx] = phase.copy(days = (phase.days + 1).coerceAtMost(365))
                                            },
                                            minWidth = 44.dp,
                                            minHeight = 44.dp,
                                            clipShape = CircleShape
                                        ) {
                                            Icon(
                                                Icons.Rounded.Add,
                                                contentDescription = "Increase days",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { draftPhases.removeAt(idx) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove block",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextIdx = draftPhases.size
                                    val used = draftPhases.sumOf { it.days }
                                    val remaining = (totalWindowDays - used).coerceAtLeast(1)
                                    draftPhases.add(
                                        DraftPhase(
                                            title = "Block ${nextIdx + 1}",
                                            days = remaining.coerceAtMost(7),
                                            colorHex = CountdownRoadmapEngine.colorForPhaseIndex(nextIdx)
                                        )
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Block", fontSize = 11.sp)
                            }

                            if (draftPhases.isNotEmpty() && draftPhases.sumOf { it.days } != totalWindowDays) {
                                OutlinedButton(
                                    onClick = {
                                        val rebalanced = CountdownRoadmapEngine.rebalancePhases(
                                            phases = draftPhases.mapIndexed { idx, p ->
                                                CountdownPhaseItem(
                                                    orderIndex = idx,
                                                    title = p.title,
                                                    durationDays = p.days,
                                                    colorHex = p.colorHex
                                                )
                                            },
                                            totalAvailableDays = totalWindowDays
                                        )
                                        draftPhases.clear()
                                        rebalanced.forEach { r ->
                                            draftPhases.add(DraftPhase(r.title, r.durationDays, r.colorHex))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Auto-Fit ${totalWindowDays}d", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live Countdown Preview Banner
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (liveRemaining.isPast) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (liveRemaining.isPast) MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (liveRemaining.isPast) "⚠️ Target date/time must be in the future" else "⏱️ ${liveRemaining.toFullString()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = if (liveRemaining.isPast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reminder Offsets
                Text(
                    text = "NOTIFICATION REMINDERS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for ((offset, label) in availableOffsets) {
                        val isSelected = selectedOffsets.contains(offset)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.lightClick()
                                if (isSelected) selectedOffsets.remove(offset) else selectedOffsets.add(offset)
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        error = "Title cannot be empty"
                    } else if (editingCountdown == null && liveRemaining.isPast) {
                        error = "Please select a date and time in the future"
                    } else {
                        haptic.success()
                        val validPhases = draftPhases
                            .filter { it.title.isNotBlank() && it.days > 0 }
                            .mapIndexed { idx, p ->
                                CountdownPhaseItem(
                                    orderIndex = idx,
                                    title = p.title.trim(),
                                    durationDays = p.days.coerceAtLeast(1),
                                    colorHex = p.colorHex
                                )
                            }
                        onSave(
                            title.trim(),
                            subject.trim(),
                            targetMillis,
                            selectedOffsets.toList(),
                            dailyTargetMinutes.coerceAtLeast(0),
                            validPhases
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (editingCountdown != null) "Save Changes" else "Save Countdown")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
