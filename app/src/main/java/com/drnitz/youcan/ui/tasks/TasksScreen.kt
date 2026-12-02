package com.drnitz.youcan.ui.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.SegmentedPill
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberCurrentMinuteDateTime
import com.drnitz.youcan.core.designsystem.rememberFabBottomMargin
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TaskPriority
import com.drnitz.youcan.ui.navigation.AppIcons
import com.drnitz.youcan.ui.reminders.RemindersScreen
import com.drnitz.youcan.widget.TasksWidgetReceiver
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter

/**
 * Today's Schedule & Reminders Screen.
 * Supports multi-era history & future dates, time-blocked schedule groups with fractional progress
 * circles, standalone single schedules, and continuing tasks into matching tomorrow schedules.
 */
@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    selectedDate: LocalDate,
    scheduledDateEpochDays: Set<Long> = emptySet(),
    onDateChanged: (LocalDate) -> Unit,
    onAddTask: (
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
    onToggleTask: (TaskItem) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    onUpdateTaskReminder: (TaskItem, hasReminder: Boolean, hour: Int?, minute: Int?) -> Unit,
    onCopyTasksToTomorrow: () -> Unit,
    onFocusTask: (TaskItem) -> Unit = {},
    onToggleSubTask: (TaskItem, String) -> Unit = { _, _ -> },
    onAddSubTask: (TaskItem, String, Int) -> Unit = { _, _, _ -> },
    onMoveSubTaskToTomorrow: (TaskItem, String) -> Unit = { _, _ -> },
    onContinueScheduleToTomorrow: (TaskItem) -> Unit = {},
    onRescheduleSameDayTime: (TaskItem, Int?, Int?, Int?, Int?) -> Unit = { _, _, _, _, _ -> },
    onContinueScheduleToDate: (TaskItem, LocalDate) -> Unit = { _, _ -> },
    onRevertScheduleMove: (TaskItem, Int?, Int?, Boolean, Int?, Int?) -> Unit = { _, _, _, _, _, _ -> },
    onUndoSourceScheduleMove: (TaskItem, Int?, Int?, Boolean, Int?, Int?) -> Unit = { _, _, _, _, _, _ -> },
    onRevertSubTaskMove: (TaskItem, String, Int?, Int?, Boolean) -> Unit = { _, _, _, _, _ -> },
    reminders: List<StudyReminderItem> = emptyList(),
    onToggleReminder: (StudyReminderItem, Boolean) -> Unit = { _, _ -> },
    onDeleteReminder: (StudyReminderItem) -> Unit = {},
    onAddReminder: (title: String, hour: Int, minute: Int, daysOfWeek: List<Int>, oneOffDate: LocalDate?) -> Unit = { _, _, _, _, _ -> },
    onToggleReminderCompleted: ((StudyReminderItem) -> Unit)? = null,
    onRescheduleReminder: ((StudyReminderItem, String, Int, Int, List<Int>, LocalDate?) -> Unit)? = null,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }
    var celebrationParties by remember { mutableStateOf<List<Party>>(emptyList()) }
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    val today = remember { LocalDate.now() }
    val currentDateTime = rememberCurrentMinuteDateTime()
    val monthYearFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }
    val weekdayShortFormatter = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }

    val allCompleted = remember(tasks) {
        tasks.isNotEmpty() && tasks.all { it.isEffectivelyDone }
    }

    LaunchedEffect(allCompleted) {
        if (allCompleted) {
            celebrationParties = listOf(
                Party(
                    speed = 0f,
                    maxSpeed = 28f,
                    damping = 0.9f,
                    spread = 360,
                    colors = listOf(0xFF7EB09B.toInt(), 0xFFE2B774.toInt(), 0xFF689FB8.toInt(), 0xFF9B87BA.toInt()),
                    emitter = Emitter(duration = 100, TimeUnit.MILLISECONDS).max(75),
                    position = Position.Relative(0.5, 0.3)
                )
            )
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            initialDate = selectedDate,
            onConfirm = { task, date, targetMinutes, hasReminder, reminderHour, reminderMinute, priority, estimatedMinutes, subtasks, startMin, endMin, catLabel ->
                onAddTask(
                    task, date, targetMinutes, hasReminder, reminderHour, reminderMinute,
                    priority, estimatedMinutes, subtasks, startMin, endMin, catLabel
                )
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (showCalendarPicker) {
        CustomCalendarPickerDialog(
            initialDate = selectedDate,
            scheduledEpochDays = scheduledDateEpochDays,
            onDateSelected = { onDateChanged(it) },
            onDismiss = { showCalendarPicker = false }
        )
    }

    // Build a 31-day rolling window centered around selectedDate so past & future browsing is seamless
    val dayWindow = remember(selectedDate) {
        (-15L..15L).map { selectedDate.plusDays(it) }
    }
    val dayStripState = rememberLazyListState(initialFirstVisibleItemIndex = 13)
    LaunchedEffect(selectedDate) {
        dayStripState.animateScrollToItem(13)
    }

    val headingTitle = when (selectedDate) {
        today -> "Today's Schedule"
        today.minusDays(1) -> "Yesterday's Schedule"
        today.plusDays(1) -> "Tomorrow's Schedule"
        else -> "Schedule"
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 1. Segmented Pill Selector (Schedule | Reminders)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                SegmentedPill(
                    items = listOf("Schedule", "Reminders"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    label = { it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedTab == 0) {
                val listBottomPadding = rememberBottomOverlayClearance(hasFab = true, basePadding = 8.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 2. Curved Header Shelf matching Reference (Heading + Month-Year Picker + Tall Day Pills)
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp, bottom = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = headingTitle,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (selectedDate != today) {
                                            Surface(
                                                onClick = {
                                                    haptic.lightClick()
                                                    onDateChanged(today)
                                                },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "Today",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }

                                        IconButton(
                                            onClick = {
                                                haptic.lightClick()
                                                WidgetPinningHelper.pinWidget(context, TasksWidgetReceiver::class.java, "Schedule Widget")
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Widgets,
                                                contentDescription = "Pin Schedule Widget",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Interactive Month & Year Dropdown Selector (supports any past or future year/month)
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                haptic.lightClick()
                                                showCalendarPicker = true
                                            }
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = selectedDate.format(monthYearFormatter),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Pick any past or future month and year",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Horizontal Day Pills Strip
                                LazyRow(
                                    state = dayStripState,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(dayWindow, key = { it.toEpochDay() }) { date ->
                                        val isSelected = date == selectedDate
                                        val isToday = date == today
                                        val hasPlans = scheduledDateEpochDays.contains(date.toEpochDay())

                                        Surface(
                                            onClick = {
                                                haptic.lightClick()
                                                onDateChanged(date)
                                            },
                                            shape = RoundedCornerShape(22.dp),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .width(54.dp)
                                                .height(74.dp)
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = "${date.dayOfMonth}",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = date.format(weekdayShortFormatter),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (hasPlans) {
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.primary
                                                            } else {
                                                                Color.Transparent
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Milestone All-Completed Card
                    if (allCompleted) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Celebration,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Schedule Complete",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "All scheduled items for ${selectedDate.format(shortDateFormatter)} are finished or carried forward.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Overall Schedule Day Progress Summary
                    if (tasks.isNotEmpty()) {
                        item {
                            val overallProgress = remember(tasks) {
                                val sum = tasks.sumOf { it.completionFraction.toDouble() }.toFloat()
                                (sum / tasks.size.toFloat()).coerceIn(0f, 1f)
                            }
                            val completedSchedules = tasks.count { it.isEffectivelyDone }
                            val missedSchedules = tasks.count { ScheduleTimeRules.isTaskMissed(it, currentDateTime) }

                            YoucanCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Schedule progress",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val summarySuffix = if (missedSchedules > 0) " • $missedSchedules missed" else ""
                                        Text(
                                            text = "$completedSchedules/${tasks.size} schedules$summarySuffix • ${(overallProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (missedSchedules > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { overallProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }

                    // 5. Schedule Timeline List or Empty State
                    if (tasks.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = AppIcons.CircleCheckBig,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No schedule on ${selectedDate.format(shortDateFormatter)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Create a time-blocked schedule with multiple tasks or a standalone session.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = {
                                            haptic.lightClick()
                                            showAddDialog = true
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Add Schedule")
                                    }
                                }
                            }
                        }
                    } else {
                        items(tasks, key = { it.id }) { scheduleItem ->
                            TaskCard(
                                task = scheduleItem,
                                onToggleCompletion = onToggleTask,
                                onDelete = onDeleteTask,
                                onUpdateReminder = onUpdateTaskReminder,
                                onFocusTask = onFocusTask,
                                onToggleSubTask = onToggleSubTask,
                                onAddSubTask = onAddSubTask,
                                onMoveSubTaskToTomorrow = onMoveSubTaskToTomorrow,
                                onContinueScheduleToTomorrow = onContinueScheduleToTomorrow,
                                onRescheduleSameDayTime = onRescheduleSameDayTime,
                                onContinueScheduleToDate = onContinueScheduleToDate,
                                onRevertScheduleMove = onRevertScheduleMove,
                                onUndoSourceScheduleMove = onUndoSourceScheduleMove,
                                onRevertSubTaskMove = onRevertSubTaskMove,
                                now = currentDateTime
                            )
                        }

                        if (!allCompleted && !selectedDate.plusDays(1).isBefore(today)) {
                            item {
                                OutlinedButton(
                                    onClick = {
                                        haptic.standardClick()
                                        onCopyTasksToTomorrow()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val nextDayLabel = if (selectedDate == today) "Tomorrow" else selectedDate.plusDays(1).format(DateTimeFormatter.ofPattern("MMM d"))
                                    Text("Continue Unfinished to $nextDayLabel")
                                }
                            }
                        }
                    }
                }
            } else {
                RemindersScreen(
                    reminders = reminders,
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder,
                    onAddReminder = onAddReminder,
                    onToggleReminderCompleted = onToggleReminderCompleted,
                    onRescheduleReminder = onRescheduleReminder,
                    now = currentDateTime
                )
            }
        }

        // Floating Action Button
        if (selectedTab == 0) {
            val fabBottomMargin = rememberFabBottomMargin()
            FloatingActionButton(
                onClick = {
                    haptic.lightClick()
                    showAddDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = fabBottomMargin, end = 16.dp),
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add Schedule"
                )
            }
        }

        if (celebrationParties.isNotEmpty()) {
            KonfettiView(
                modifier = Modifier.fillMaxSize(),
                parties = celebrationParties
            )
        }
    }
}
