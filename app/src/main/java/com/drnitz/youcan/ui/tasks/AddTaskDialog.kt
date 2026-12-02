package com.drnitz.youcan.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskPriority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun AddTaskDialog(
    initialDate: LocalDate = LocalDate.now(),
    onConfirm: (
        task: String,
        date: LocalDate,
        targetMinutes: Int,
        hasReminder: Boolean,
        reminderHour: Int?,
        reminderMinute: Int?,
        priority: TaskPriority,
        estimatedMinutes: Int,
        subtasks: List<SubTask>,
        startMinuteOfDay: Int?,
        endMinuteOfDay: Int?,
        categoryLabel: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val now = remember { LocalDateTime.now() }
    val defaultWindow = remember(initialDate, now) {
        if (!initialDate.isAfter(now.toLocalDate())) {
            ScheduleTimeRules.defaultFutureTimeWindow(now)
        } else {
            (9 * 60) to (10 * 60)
        }
    }

    var scheduleTitle by remember { mutableStateOf("") }
    var categoryLabel by remember { mutableStateOf("General") }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }

    var hasTimeWindow by remember { mutableStateOf(true) }
    var startHour by remember { mutableIntStateOf(defaultWindow.first / 60) }
    var startMinute by remember { mutableIntStateOf(defaultWindow.first % 60) }
    var endHour by remember { mutableIntStateOf(defaultWindow.second / 60) }
    var endMinute by remember { mutableIntStateOf(defaultWindow.second % 60) }

    var hasReminder by remember { mutableStateOf(false) }
    var reminderHour by remember { mutableIntStateOf(defaultWindow.first / 60) }
    var reminderMinute by remember { mutableIntStateOf(defaultWindow.first % 60) }

    var subtaskInput by remember { mutableStateOf("") }
    var subtaskMinutes by remember { mutableIntStateOf(30) }
    val subtasks = remember { mutableStateListOf<SubTask>() }

    var showCalendarPicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showPastWarningDialog by remember { mutableStateOf(false) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }

    fun formatClock(h24: Int, m: Int): String {
        val amPm = if (h24 >= 12) "PM" else "AM"
        val displayHour = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format("%d:%02d %s", displayHour, m, amPm)
    }

    val sMinCurrent = if (hasTimeWindow) startHour * 60 + startMinute else null
    val remHourCurrent = if (hasReminder) reminderHour else null
    val remMinCurrent = if (hasReminder) reminderMinute else null
    val isAddingPastTime = ScheduleTimeRules.isPastForNewSchedule(
        date = selectedDate,
        startMinuteOfDay = sMinCurrent,
        reminderHour = remHourCurrent,
        reminderMinute = remMinCurrent
    )

    fun commitSchedule() {
        val sMin = if (hasTimeWindow) startHour * 60 + startMinute else null
        val eMin = if (hasTimeWindow) endHour * 60 + endMinute else null
        val duration = when {
            sMin != null && eMin != null && eMin > sMin -> eMin - sMin
            subtasks.any { it.durationMinutes > 0 } -> subtasks.sumOf { it.durationMinutes }
            else -> 30
        }
        onConfirm(
            scheduleTitle.trim(),
            selectedDate,
            duration,
            hasReminder,
            if (hasReminder) reminderHour else null,
            if (hasReminder) reminderMinute else null,
            priority,
            duration,
            subtasks.toList(),
            sMin,
            eMin,
            categoryLabel
        )
        onDismiss()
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
            text = {
                Text("You're adding a past time. Do you want to save this schedule anyway?")
            },
            confirmButton = {
                Button(onClick = {
                    showPastWarningDialog = false
                    commitSchedule()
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

    if (showCalendarPicker) {
        CustomCalendarPickerDialog(
            initialDate = selectedDate,
            onDateSelected = { selectedDate = it },
            onDismiss = { showCalendarPicker = false }
        )
    }

    if (showStartTimePicker) {
        CustomTimePickerDialog(
            initialHour = startHour,
            initialMinute = startMinute,
            onTimeSelected = { h, m ->
                startHour = h
                startMinute = m
                val newStart = h * 60 + m
                val currentEnd = endHour * 60 + endMinute
                if (currentEnd <= newStart) {
                    val autoEnd = (newStart + 60).coerceAtMost(23 * 60 + 59)
                    endHour = autoEnd / 60
                    endMinute = autoEnd % 60
                }
            },
            onDismiss = { showStartTimePicker = false }
        )
    }

    if (showEndTimePicker) {
        CustomTimePickerDialog(
            initialHour = endHour,
            initialMinute = endMinute,
            onTimeSelected = { h, m ->
                endHour = h
                endMinute = m
            },
            onDismiss = { showEndTimePicker = false }
        )
    }

    if (showReminderTimePicker) {
        CustomTimePickerDialog(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onTimeSelected = { h, m ->
                reminderHour = h
                reminderMinute = m
            },
            onDismiss = { showReminderTimePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "New Schedule",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = scheduleTitle,
                    onValueChange = { scheduleTitle = it },
                    label = { Text("Schedule title") },
                    placeholder = { Text("e.g. Morning Deep Work, Client Sprint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Neutral category group chips
                Column {
                    Text(text = "Category Group", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("General", "Work", "Study", "Personal", "Health", "Project")) { group ->
                            FilterChip(
                                selected = categoryLabel == group,
                                onClick = { categoryLabel = group },
                                label = { Text(group) }
                            )
                        }
                    }
                }

                // Date Picker trigger (supports past & future dates)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCalendarPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = selectedDate.format(dateFormatter),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = if (selectedDate == LocalDate.now()) "Today" else "Change",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Schedule Time Slot
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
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
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(text = "Time Block", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = hasTimeWindow,
                                onCheckedChange = { hasTimeWindow = it }
                            )
                        }

                        if (hasTimeWindow) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { showStartTimePicker = true },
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
                                    onClick = { showEndTimePicker = true },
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

                // Optional Tasks Inside This Schedule
                Column {
                    Text(
                        text = "Tasks Inside Schedule (Optional)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "Leave empty for a standalone schedule item.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = subtaskInput,
                            onValueChange = { subtaskInput = it },
                            placeholder = { Text("e.g. Section A, Draft Notes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        IconButton(
                            onClick = {
                                if (subtaskInput.isNotBlank()) {
                                    subtasks.add(
                                        SubTask(
                                            title = subtaskInput.trim(),
                                            durationMinutes = subtaskMinutes
                                        )
                                    )
                                    subtaskInput = ""
                                }
                            },
                            enabled = subtaskInput.isNotBlank()
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add task")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "No timer", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, lbl) ->
                            val selected = subtaskMinutes == mins
                            Surface(
                                onClick = { subtaskMinutes = mins },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (subtasks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        subtasks.forEachIndexed { index, st ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (st.durationMinutes > 0) "• ${st.title} (${st.durationMinutes}m)" else "• ${st.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { subtasks.removeAt(index) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Reminder section
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (hasReminder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(text = "Set Reminder", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = hasReminder,
                                onCheckedChange = { enabled ->
                                    hasReminder = enabled
                                    if (enabled && hasTimeWindow) {
                                        reminderHour = startHour
                                        reminderMinute = startMinute
                                    }
                                }
                            )
                        }

                        if (hasReminder) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showReminderTimePicker = true }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Alert at: ${formatClock(reminderHour, reminderMinute)} (also in Reminders)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Change Time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (isAddingPastTime) {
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (scheduleTitle.isNotBlank()) {
                        if (isAddingPastTime) {
                            showPastWarningDialog = true
                        } else {
                            commitSchedule()
                        }
                    }
                },
                enabled = scheduleTitle.isNotBlank()
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
