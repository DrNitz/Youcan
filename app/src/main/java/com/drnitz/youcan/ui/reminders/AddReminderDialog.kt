package com.drnitz.youcan.ui.reminders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.ui.tasks.CustomCalendarPickerDialog
import com.drnitz.youcan.ui.tasks.CustomTimePickerDialog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddReminderDialog(
    initialReminder: StudyReminderItem? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, hour: Int, minute: Int, daysOfWeek: List<Int>, oneOffDate: LocalDate?) -> Unit
) {
    val isEditMode = initialReminder != null
    val now = remember { LocalDateTime.now() }
    val defaultWindow = remember(now) { ScheduleTimeRules.defaultFutureTimeWindow(now) }

    var title by remember { mutableStateOf(initialReminder?.title ?: "Study Focus Time") }
    var selectedHour by remember {
        mutableIntStateOf(initialReminder?.hour ?: (defaultWindow.first / 60))
    }
    var selectedMinute by remember {
        mutableIntStateOf(initialReminder?.minute ?: (defaultWindow.first % 60))
    }
    val selectedDays = remember {
        mutableStateListOf<Int>().apply {
            if (initialReminder != null) {
                addAll(initialReminder.daysOfWeek)
            } else {
                addAll(listOf(1, 2, 3, 4, 5))
            }
        }
    }
    var oneOffDate by remember {
        mutableStateOf(initialReminder?.oneOffDate ?: LocalDate.now())
    }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showPastWarningDialog by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    fun formatClock(h24: Int, m: Int): String {
        val amPm = if (h24 >= 12) "PM" else "AM"
        val displayHour = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, m, amPm)
    }

    val isRecurring = selectedDays.isNotEmpty()
    val effectiveDate = if (isRecurring) null else oneOffDate
    val isPastForAdd = !isEditMode && ScheduleTimeRules.isPastForNewReminder(
        oneOffDate = effectiveDate,
        hour = selectedHour,
        minute = selectedMinute,
        isRecurring = isRecurring
    )
    val isInvalidPastMove = isEditMode && !isRecurring && !ScheduleTimeRules.canMoveOrRescheduleTo(
        targetDate = oneOffDate,
        reminderHour = selectedHour,
        reminderMinute = selectedMinute
    )

    if (showTimePicker) {
        CustomTimePickerDialog(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            title = if (isEditMode) "Move Reminder Time" else "Set Reminder Time",
            validationError = { h, m ->
                if (isEditMode && !isRecurring &&
                    !ScheduleTimeRules.canMoveOrRescheduleTo(oneOffDate, null, h, m)
                ) {
                    "Reminders can only be moved to a future time"
                } else null
            },
            onTimeSelected = { h, m ->
                selectedHour = h
                selectedMinute = m
                error = null
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showDatePicker) {
        CustomCalendarPickerDialog(
            initialDate = oneOffDate,
            minDate = if (isEditMode) LocalDate.now() else null,
            title = if (isEditMode) "Move Reminder Date" else "Select Reminder Date",
            onDateSelected = { picked ->
                oneOffDate = picked
                error = null
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showPastWarningDialog) {
        AlertDialog(
            onDismissRequest = { showPastWarningDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = { Text("Past time selected") },
            text = { Text("You're adding a past time. Do you want to save this reminder anyway?") },
            confirmButton = {
                Button(onClick = {
                    showPastWarningDialog = false
                    onSave(title.trim(), selectedHour, selectedMinute, selectedDays.sorted(), effectiveDate)
                }) {
                    Text("Save anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPastWarningDialog = false }) {
                    Text("Change time")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditMode) "Reschedule Reminder" else "Set Study Reminder",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = formatClock(selectedHour, selectedMinute),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (initialReminder?.linkedPlanId == null) {
                    Column {
                        Text(
                            text = "Repeat on days (clear all for a one-off date):",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (i in 1..7) {
                                val isSelected = selectedDays.contains(i)
                                val dayLabel = DayOfWeek.of(i).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedDays.remove(i) else selectedDays.add(i)
                                    },
                                    label = { Text(dayLabel) }
                                )
                            }
                        }
                    }
                }

                if (!isRecurring) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = initialReminder?.linkedPlanId == null) { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = oneOffDate.format(dateFormatter),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (initialReminder?.linkedPlanId == null) {
                                Text(
                                    text = "Date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (isPastForAdd) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "You're adding a past time",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (isInvalidPastMove) {
                    Text(
                        text = "Moves can only use a future time or future date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (error != null) {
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
                    } else if (isInvalidPastMove) {
                        error = "Cannot move to a past time"
                    } else if (isPastForAdd) {
                        showPastWarningDialog = true
                    } else {
                        onSave(title.trim(), selectedHour, selectedMinute, selectedDays.sorted(), effectiveDate)
                    }
                },
                enabled = !isInvalidPastMove
            ) {
                Text(if (isEditMode) "Save Move" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
