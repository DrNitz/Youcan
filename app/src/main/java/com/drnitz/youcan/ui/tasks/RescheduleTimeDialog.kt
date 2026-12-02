package com.drnitz.youcan.ui.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.TaskItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RescheduleTimeDialog(
    task: TaskItem,
    targetDate: LocalDate = task.date,
    title: String = "Change Time",
    helperMessage: String? = null,
    requireTimedSlot: Boolean = false,
    onConfirm: (
        startMinuteOfDay: Int?,
        endMinuteOfDay: Int?,
        reminderHour: Int?,
        reminderMinute: Int?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val now = remember { LocalDateTime.now() }
    val today = now.toLocalDate()
    val defaultWindow = remember(now) { ScheduleTimeRules.defaultFutureTimeWindow(now) }
    val existingDuration = remember(task) {
        if (task.startMinuteOfDay != null && task.endMinuteOfDay != null && task.endMinuteOfDay > task.startMinuteOfDay) {
            task.endMinuteOfDay - task.startMinuteOfDay
        } else {
            60
        }
    }

    val initialHasTime = requireTimedSlot || task.startMinuteOfDay != null
    val initialStart = remember(task, targetDate, now) {
        val currentStart = task.startMinuteOfDay
        if (currentStart != null &&
            ScheduleTimeRules.canMoveOrRescheduleTo(targetDate, currentStart, null, null, now)
        ) {
            currentStart
        } else {
            defaultWindow.first
        }
    }
    val initialEnd = remember(initialStart, existingDuration) {
        (initialStart + existingDuration).coerceAtMost(23 * 60 + 59)
    }

    var hasTimeWindow by remember { mutableStateOf(initialHasTime) }
    var startHour by remember { mutableIntStateOf(initialStart / 60) }
    var startMinute by remember { mutableIntStateOf(initialStart % 60) }
    var endHour by remember { mutableIntStateOf(initialEnd / 60) }
    var endMinute by remember { mutableIntStateOf(initialEnd % 60) }

    var syncReminderToStart by remember { mutableStateOf(task.hasReminder) }
    var reminderHour by remember { mutableIntStateOf(task.reminderHour ?: startHour) }
    var reminderMinute by remember { mutableIntStateOf(task.reminderMinute ?: startMinute) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }

    fun formatClock(h24: Int, m: Int): String {
        val amPm = if (h24 >= 12) "PM" else "AM"
        val displayHour = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, m, amPm)
    }

    val sMin = if (hasTimeWindow) startHour * 60 + startMinute else null
    val eMin = if (hasTimeWindow) endHour * 60 + endMinute else null
    val effectiveRemH = if (task.hasReminder) {
        if (syncReminderToStart && hasTimeWindow) startHour else reminderHour
    } else null
    val effectiveRemM = if (task.hasReminder) {
        if (syncReminderToStart && hasTimeWindow) startMinute else reminderMinute
    } else null

    val isFutureValid = ScheduleTimeRules.canMoveOrRescheduleTo(
        targetDate = targetDate,
        startMinuteOfDay = sMin,
        reminderHour = effectiveRemH,
        reminderMinute = effectiveRemM,
        now = LocalDateTime.now()
    )
    val isRangeValid = !hasTimeWindow || (eMin != null && sMin != null && eMin > sMin)

    if (showStartPicker) {
        CustomTimePickerDialog(
            initialHour = startHour,
            initialMinute = startMinute,
            title = "Start Time",
            validationError = { h, m ->
                val candidateMin = h * 60 + m
                if (!ScheduleTimeRules.canMoveOrRescheduleTo(targetDate, candidateMin, null, null, LocalDateTime.now())) {
                    "Pick a future time on ${if (targetDate == today) "Today" else targetDate.toString()}"
                } else null
            },
            onTimeSelected = { h, m ->
                startHour = h
                startMinute = m
                val newStart = h * 60 + m
                val autoEnd = (newStart + existingDuration).coerceAtMost(23 * 60 + 59)
                endHour = autoEnd / 60
                endMinute = autoEnd % 60
                if (syncReminderToStart) {
                    reminderHour = h
                    reminderMinute = m
                }
            },
            onDismiss = { showStartPicker = false }
        )
    }

    if (showEndPicker) {
        CustomTimePickerDialog(
            initialHour = endHour,
            initialMinute = endMinute,
            title = "End Time",
            validationError = { h, m ->
                val endCandidate = h * 60 + m
                val currentStart = startHour * 60 + startMinute
                if (endCandidate <= currentStart) "End time must be after start time" else null
            },
            onTimeSelected = { h, m ->
                endHour = h
                endMinute = m
            },
            onDismiss = { showEndPicker = false }
        )
    }

    if (showReminderPicker) {
        CustomTimePickerDialog(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            title = "Reminder Time",
            validationError = { h, m ->
                if (!ScheduleTimeRules.canMoveOrRescheduleTo(targetDate, null, h, m, LocalDateTime.now())) {
                    "Pick a future reminder time"
                } else null
            },
            onTimeSelected = { h, m ->
                reminderHour = h
                reminderMinute = m
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    val dateLabel = when (targetDate) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> targetDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${task.task} • $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (helperMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = helperMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (!requireTimedSlot) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (hasTimeWindow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Time Block", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = hasTimeWindow,
                                    onCheckedChange = { hasTimeWindow = it }
                                )
                            }
                        }

                        if (hasTimeWindow) {
                            if (!requireTimedSlot) Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { showStartPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Start", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = formatClock(startHour, startMinute),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showEndPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("End", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = formatClock(endHour, endMinute),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (task.hasReminder) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = syncReminderToStart && hasTimeWindow,
                                    enabled = hasTimeWindow,
                                    onCheckedChange = { syncReminderToStart = it }
                                )
                                Text(
                                    text = "Match reminder to start time",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!syncReminderToStart || !hasTimeWindow) {
                                Surface(
                                    onClick = { showReminderPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.NotificationsActive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Reminder: ${formatClock(reminderHour, reminderMinute)}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isFutureValid) {
                    Text(
                        text = "Moves can only use a future time or future date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (!isRangeValid) {
                    Text(
                        text = "End time must be after start time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(sMin, eMin, effectiveRemH, effectiveRemM)
                    onDismiss()
                },
                enabled = isFutureValid && isRangeValid
            ) {
                Text("Save Time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
