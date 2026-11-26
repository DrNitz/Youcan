package com.drnitz.youcan.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.designsystem.components.LiquidTabs
import com.drnitz.youcan.core.designsystem.components.PinCompactTaskRow
import com.drnitz.youcan.core.designsystem.components.PinLiquidTabs
import com.drnitz.youcan.core.designsystem.components.PinSoftCard
import com.drnitz.youcan.core.designsystem.components.PinTabItem
import com.drnitz.youcan.core.designsystem.components.PinTactileButton
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import com.drnitz.youcan.domain.model.CountdownTimeRemaining
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TaskPriority
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.ui.countdowns.AddCountdownDialog
import com.drnitz.youcan.ui.navigation.LucideIcons
import com.drnitz.youcan.ui.reminders.AddReminderDialog
import com.drnitz.youcan.ui.tasks.AddTaskDialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * World-Class Redesigned Home Screen.
 *
 * Streamlined & Decluttered Architecture:
 * 1. Inspiring Wisdom Card (Eye-catching, tactile, micro-interactions).
 * 2. Beautified Focus Hero (Pure "Focus" + addictive "Start" CTA, zero clutter).
 * 3. Modern Calendar Strip (Month/year navigation, day capsules, multi-event indicators).
 * 4. All-In-One Date Expansion Deck (Tasks, Milestones & Reminders for selected date).
 */
@Composable
fun HomeScreen(
    countdowns: List<CountdownItem> = emptyList(),
    nearestCountdown: CountdownItem? = null,
    plans: List<TaskItem> = emptyList(),
    allUpcomingTasks: List<TaskItem> = emptyList(),
    allReminders: List<StudyReminderItem> = emptyList(),
    selectedDate: LocalDate = LocalDate.now(),
    onDateSelected: (LocalDate) -> Unit = {},
    streakData: StreakData = StreakData(),
    sessions: List<FocusSessionEntity> = emptyList(),
    dailyGoalMinutes: Int = 120,
    onStartFocus: () -> Unit = {},
    onNavigateToStreaks: () -> Unit = {},
    onNavigateToCountdowns: () -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {},
    onNavigateToTasks: () -> Unit = {},
    onNavigateToBlocker: () -> Unit = {},
    onNavigateToWidgetStudio: () -> Unit = {},
    onTogglePlan: (TaskItem) -> Unit = {},
    onDeletePlan: (TaskItem) -> Unit = {},
    onToggleReminder: (Long) -> Unit = {},
    onAddReminder: (
        title: String,
        hour: Int,
        minute: Int,
        daysOfWeek: List<Int>
    ) -> Unit = { _, _, _, _ -> },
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onAddCountdown: (
        title: String,
        targetEpochMillis: Long,
        subject: String,
        offsets: List<Int>,
        dailyTargetMinutes: Int,
        phases: List<com.drnitz.youcan.domain.model.CountdownPhaseItem>
    ) -> Unit = { _, _, _, _, _, _ -> },
    onCopyPlanToTomorrow: () -> Unit = {},
    quoteCategory: QuoteCategory = QuoteCategory.GENERAL,
    favoriteQuotes: List<FavoriteQuoteEntity> = emptyList(),
    userMantras: List<UserMantraEntity> = emptyList(),
    onToggleFavoriteQuote: (text: String, author: String, category: String) -> Unit = { _, _, _ -> },
    onAddUserMantra: (String) -> Unit = {},
    onQuoteCategoryChanged: (QuoteCategory) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddCountdownDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }

    // Quotes logic: combine provider with mantras & keep synchronized with widgets
    val activeMantras = remember(userMantras) { userMantras.filter { it.isActive } }
    val availableQuotes = remember(quoteCategory, activeMantras) {
        com.drnitz.youcan.widget.WidgetHelpers.buildQuotePool(quoteCategory, activeMantras)
    }

    val quoteSyncRev by com.drnitz.youcan.widget.WidgetHelpers.syncedQuoteRevision.collectAsState()
    val quoteIndex = remember(quoteCategory, availableQuotes.size, quoteSyncRev) {
        com.drnitz.youcan.widget.WidgetHelpers.getSyncedQuoteIndex(
            context = context,
            category = quoteCategory,
            totalQuotes = availableQuotes.size
        )
    }

    val currentQuote = remember(availableQuotes, quoteIndex) {
        if (availableQuotes.isNotEmpty()) {
            availableQuotes[quoteIndex % availableQuotes.size]
        } else null
    }

    val isQuoteFavorited = remember(currentQuote, favoriteQuotes) {
        currentQuote != null && favoriteQuotes.any { it.quoteText == currentQuote.text }
    }

    // Dynamic Activity Indicators for Modern Calendar Strip
    val taskDates = remember(allUpcomingTasks, plans) {
        val fromAll = allUpcomingTasks.map { it.date }.toSet()
        val fromPlans = plans.map { it.date }.toSet()
        fromAll + fromPlans
    }

    val milestoneDates = remember(countdowns) {
        countdowns.map {
            Instant.ofEpochMilli(it.targetEpochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        }.toSet()
    }

    val reminderDates = remember(allReminders, allUpcomingTasks) {
        val taskReminderDates = allUpcomingTasks.filter { it.hasReminder }.map { it.date }.toSet()
        val studyReminderDates = allReminders.mapNotNull { it.oneOffDate }.toSet()
        taskReminderDates + studyReminderDates
    }

    // Milestones falling on the selected date
    val milestonesOnSelectedDate = remember(countdowns, selectedDate) {
        val isToday = selectedDate == LocalDate.now()
        countdowns.filter { item ->
            val itemDate = Instant.ofEpochMilli(item.targetEpochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            if (isToday) {
                itemDate == selectedDate || (itemDate.isAfter(selectedDate) && itemDate.isBefore(selectedDate.plusDays(4)))
            } else {
                itemDate == selectedDate
            }
        }
    }

    // Reminders falling on the selected date
    val remindersOnSelectedDate = remember(allReminders, selectedDate) {
        val dayOfWeekNum = selectedDate.dayOfWeek.value // 1=Mon..7=Sun
        allReminders.filter { reminder ->
            if (reminder.oneOffDate != null) {
                reminder.oneOffDate == selectedDate
            } else if (reminder.daysOfWeek.isNotEmpty()) {
                reminder.daysOfWeek.contains(dayOfWeekNum)
            } else {
                true // Recurring daily
            }
        }
    }

    val selectedDateFormatted = remember(selectedDate) {
        val isToday = selectedDate == LocalDate.now()
        val isTomorrow = selectedDate == LocalDate.now().plusDays(1)
        when {
            isToday -> "Today • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}"
            isTomorrow -> "Tomorrow • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}"
            else -> selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        }
    }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val homeTabs = remember(plans.size, milestonesOnSelectedDate.size, remindersOnSelectedDate.size) {
        listOf(
            PinTabItem(
                title = "All",
                count = plans.size + milestonesOnSelectedDate.size + remindersOnSelectedDate.size
            ),
            PinTabItem(
                title = "Schedule",
                count = plans.size
            ),
            PinTabItem(
                title = "Goals",
                count = milestonesOnSelectedDate.size
            ),
            PinTabItem(
                title = "Alerts",
                count = remindersOnSelectedDate.size
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Inspiring Quote Card (Attractive, engaging, top position)
        if (currentQuote != null) {
            item {
                InspiringQuoteCard(
                    quote = currentQuote,
                    isFavorite = isQuoteFavorited,
                    onRotateQuote = {
                        if (availableQuotes.isNotEmpty()) {
                            com.drnitz.youcan.widget.WidgetHelpers.advanceSyncedQuoteIndex(
                                context = context,
                                category = quoteCategory,
                                totalQuotes = availableQuotes.size
                            )
                            com.drnitz.youcan.widget.WidgetUpdateHelper.updateQuoteWidgets(context)
                        }
                    },
                    onToggleFavorite = {
                        onToggleFavoriteQuote(currentQuote.text, currentQuote.author, currentQuote.category.name)
                    }
                )
            }
        }

        // 2. Beautified Focus Hero (Focus & Start Button, zero clutter)
        item {
            PinSoftCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    letterSpacing = 0.3.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = "25-minute study block",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                        }
                    }

                    PinTactileButton(
                        onClick = {
                            haptic.success()
                            FocusTimerService.startTimer(
                                context = context,
                                subject = "General Study",
                                customDurationMinutes = 25
                            )
                            onStartFocus()
                        },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Start",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                        )
                    }
                }
            }
        }

        // 3. Modern Calendar Strip (Snapping horizontal calendar with week navigation)
        item {
            ModernCalendarStrip(
                selectedDate = selectedDate,
                onDateSelected = onDateSelected,
                taskDates = taskDates,
                milestoneDates = milestoneDates,
                reminderDates = reminderDates
            )
        }

        // 4. Liquid Tabs below the calendar
        item {
            LiquidTabs(
                tabs = homeTabs,
                selectedIndex = selectedTabIndex,
                onTabSelected = { selectedTabIndex = it }
            )
        }

        // 5. All-In-One Date Expansion Deck (Tasks + Milestones + Reminders)
        item {
            AnimatedContent(
                targetState = selectedDate to selectedTabIndex,
                transitionSpec = {
                    fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                },
                label = "DateExpansionDeck"
            ) { (targetDate, currentTab) ->
                val showMilestones = currentTab == 0 || currentTab == 2
                val showReminders = currentTab == 0 || currentTab == 3
                val showTasks = currentTab == 0 || currentTab == 1

                val currentTabCount = when (currentTab) {
                    1 -> plans.size
                    2 -> milestonesOnSelectedDate.size
                    3 -> remindersOnSelectedDate.size
                    else -> plans.size + milestonesOnSelectedDate.size + remindersOnSelectedDate.size
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header Row for Selected Date + Add Task CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = selectedDateFormatted,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val subtitle = when {
                                currentTabCount == 0 -> when (currentTab) {
                                    1 -> "No tasks scheduled"
                                    2 -> "No countdowns today"
                                    3 -> "No study alarms today"
                                    else -> "Nothing planned yet"
                                }
                                currentTab == 1 -> "$currentTabCount task${if (currentTabCount == 1) "" else "s"}"
                                currentTab == 2 -> "$currentTabCount milestone${if (currentTabCount == 1) "" else "s"}"
                                currentTab == 3 -> "$currentTabCount reminder${if (currentTabCount == 1) "" else "s"}"
                                else -> "$currentTabCount item${if (currentTabCount == 1) "" else "s"} today"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                        }

                        // 3 Compact, soft-cornered, borderless action buttons (Task, Countdown, Reminder)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactHeaderActionIcon(
                                icon = LucideIcons.Plus,
                                contentDescription = "Add Task",
                                accentColor = Color(0xFF66BB6A),
                                onClick = { showAddTaskDialog = true }
                            )

                            CompactHeaderActionIcon(
                                icon = LucideIcons.CalendarDays,
                                contentDescription = "Add Countdown",
                                accentColor = Color(0xFF42A5F5),
                                onClick = { showAddCountdownDialog = true }
                            )

                            CompactHeaderActionIcon(
                                icon = LucideIcons.Bell,
                                contentDescription = "Add Reminder",
                                accentColor = Color(0xFFFFA726),
                                onClick = { showAddReminderDialog = true }
                            )
                        }
                    }

                    // A. Milestones on Selected Date
                    if (showMilestones && milestonesOnSelectedDate.isNotEmpty()) {
                        for (milestone in milestonesOnSelectedDate) {
                            val remaining = CountdownTimeCalculator.calculate(milestone.targetEpochMillis)
                            DayCountHeroCard(
                                item = milestone,
                                remaining = remaining,
                                onClick = onNavigateToCountdowns,
                                onPinWidget = {
                                    WidgetPinningHelper.pinWidget(
                                        context,
                                        com.drnitz.youcan.widget.CountdownWidgetReceiver::class.java,
                                        milestone.title
                                    )
                                }
                            )
                        }
                    }

                    // B. Study Reminders on Selected Date
                    if (showReminders && remindersOnSelectedDate.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Reminders (${remindersOnSelectedDate.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFFFA726),
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )

                            for (reminder in remindersOnSelectedDate) {
                                CompactReminderRow(
                                    reminder = reminder,
                                    onToggle = { onToggleReminder(reminder.id) }
                                )
                            }
                        }
                    }

                    // C. Tasks on Selected Date
                    if (showTasks && plans.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Tasks (${plans.size})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )

                            for (task in plans) {
                                PinCompactTaskRow(
                                    task = task,
                                    onToggle = onTogglePlan,
                                    onDelete = onDeletePlan,
                                    onFocus = {
                                        val durationMins = if (task.estimatedMinutes > 0) task.estimatedMinutes
                                        else if (task.targetMinutes > 0) task.targetMinutes else 25
                                        FocusTimerService.startTimer(
                                            context = context,
                                            subject = task.task,
                                            customDurationMinutes = durationMins
                                        )
                                        onStartFocus()
                                    }
                                )
                            }

                            if (targetDate == LocalDate.now()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = {
                                        haptic.standardClick()
                                        onCopyPlanToTomorrow()
                                    },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Copy tasks to tomorrow",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }

                    // D. Unified Empty State
                    if (currentTabCount == 0) {
                        PinSoftCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                val (emptyTitle, emptySubtitle) = when (currentTab) {
                                    1 -> "Clear List" to "No tasks scheduled for this day"
                                    2 -> "No Milestones" to "No countdowns ending on this date"
                                    3 -> "No Reminders" to "No study alarms for this date"
                                    else -> "Clear Day" to "Nothing on the schedule today"
                                }
                                Text(
                                    text = emptyTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.SansSerif,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        letterSpacing = 0.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = emptySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        AddTaskDialog(
            initialDate = selectedDate,
            onConfirm = { task, date, targetMinutes, hasReminder, reminderHour, reminderMinute, priority, estimatedMinutes, subtasks, startMin, endMin, catLabel ->
                onAddTask(task, date, targetMinutes, hasReminder, reminderHour, reminderMinute, priority, estimatedMinutes, subtasks, startMin, endMin, catLabel)
                showAddTaskDialog = false
            },
            onDismiss = { showAddTaskDialog = false }
        )
    }

    if (showAddCountdownDialog) {
        AddCountdownDialog(
            onDismiss = { showAddCountdownDialog = false },
            onSave = { title, subject, targetEpochMillis, offsets, dailyTargetMins, phases ->
                onAddCountdown(title, targetEpochMillis, subject, offsets, dailyTargetMins, phases)
                showAddCountdownDialog = false
            }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            onDismiss = { showAddReminderDialog = false },
            onSave = { title, hour, minute, daysOfWeek ->
                onAddReminder(title, hour, minute, daysOfWeek)
                showAddReminderDialog = false
            }
        )
    }
}

/**
 * Compact Reminder Row showing scheduled time, title, and active toggle switch.
 */
@Composable
private fun CompactReminderRow(
    reminder: StudyReminderItem,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val hour12 = when (val h = reminder.hour % 12) {
        0 -> 12
        else -> h
    }
    val amPm = if (reminder.hour < 12) "AM" else "PM"
    val timeFormatted = String.format("%02d:%02d %s", hour12, reminder.minute, amPm)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFA726).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = Color(0xFFFFA726),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = reminder.title.ifBlank { "Study Reminder" },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = Color(0xFFFFA726)
                    )
                }
            }

            Switch(
                checked = reminder.isEnabled,
                onCheckedChange = {
                    haptic.toggleCheck()
                    onToggle()
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFFFFA726),
                    checkedTrackColor = Color(0xFFFFA726).copy(alpha = 0.35f)
                )
            )
        }
    }
}

/**
 * Milestone hero card displaying countdown metrics for the selected date.
 */
@Composable
private fun DayCountHeroCard(
    item: CountdownItem,
    remaining: CountdownTimeRemaining,
    onClick: () -> Unit,
    onPinWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val isPast = remaining.isPast
    val daysLeft = remaining.days

    Surface(
        onClick = {
            haptic.lightClick()
            onClick()
        },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.subject.ifBlank { "Milestone" },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isPast) "Passed" else "$daysLeft",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                if (!isPast) {
                    Text(
                        text = "days left",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Small, compact header action icon with soft corners, zero borders, and bouncy spring animation.
 */
@Composable
private fun CompactHeaderActionIcon(
    icon: ImageVector,
    contentDescription: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.78f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "HeaderActionScale"
    )

    MinTouchTargetBox(
        onClick = {
            haptic.lightClick()
            isPressed = true
            onClick()
        },
        clipShape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accentColor.copy(alpha = 0.14f),
            tonalElevation = 1.dp,
            modifier = Modifier
                .size(34.dp)
                .scale(scale)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            kotlinx.coroutines.delay(120)
            isPressed = false
        }
    }
}
