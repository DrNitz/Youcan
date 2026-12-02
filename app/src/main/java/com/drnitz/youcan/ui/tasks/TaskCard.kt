package com.drnitz.youcan.ui.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun formatMinuteOfDayCompact(minuteOfDay: Int): String {
    val safe = minuteOfDay.coerceIn(0, 23 * 60 + 59)
    val h24 = safe / 60
    val m = safe % 60
    val suffix = if (h24 >= 12) "pm" else "am"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return if (m == 0) {
        String.format(Locale.getDefault(), "%02d %s", h12, suffix)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d %s", h12, m, suffix)
    }
}

private sealed interface PendingFutureTimePrompt {
    data class MoveScheduleToDate(val targetDate: LocalDate) : PendingFutureTimePrompt
    data object RevertScheduleMove : PendingFutureTimePrompt
    data object UndoSourceScheduleMove : PendingFutureTimePrompt
    data class RevertSubTaskMove(val subTaskId: String, val targetDate: LocalDate) : PendingFutureTimePrompt
}

/**
 * Pure Compose fractional circle indicator matching schedule completion (0, 1/2, 3/4, 1/1).
 */
@Composable
fun ScheduleFractionalCircle(
    fraction: Float,
    isCompleted: Boolean,
    accentColor: Color,
    trackColor: Color,
    checkTint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (fraction.coerceIn(0f, 1f) * 360f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "fractional_circle_sweep"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 2.6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            drawCircle(
                color = trackColor,
                radius = (this.size.minDimension - strokePx) / 2f,
                style = Stroke(width = strokePx)
            )

            if (animatedSweep > 0f) {
                if (animatedSweep >= 359f) {
                    drawCircle(
                        color = accentColor,
                        radius = (this.size.minDimension - strokePx) / 2f
                    )
                } else {
                    drawArc(
                        color = accentColor.copy(alpha = 0.28f),
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = true,
                        topLeft = Offset(inset, inset),
                        size = arcSize
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        if (isCompleted || fraction >= 0.999f) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Schedule Completed",
                tint = checkTint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Notched L-Shaped Schedule Timeline Card:
 * - Left time rail with vertical dashed span (clickable to change same-day time)
 * - Shoulder status tab + inline fractional circle gauge
 * - Top-right notch progress bar & percentage
 * - Supports moving single tasks or whole schedule forward AND reverting back to Today
 */
@Composable
fun TaskCard(
    task: TaskItem,
    onToggleCompletion: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit,
    onUpdateReminder: (TaskItem, hasReminder: Boolean, hour: Int?, minute: Int?) -> Unit,
    onFocusTask: ((TaskItem) -> Unit)? = null,
    onToggleSubTask: ((TaskItem, String) -> Unit)? = null,
    onAddSubTask: ((TaskItem, String, Int) -> Unit)? = null,
    onMoveSubTaskToTomorrow: ((TaskItem, String) -> Unit)? = null,
    onContinueScheduleToTomorrow: ((TaskItem) -> Unit)? = null,
    onRescheduleSameDayTime: ((TaskItem, Int?, Int?, Int?, Int?) -> Unit)? = null,
    onContinueScheduleToDate: ((TaskItem, LocalDate) -> Unit)? = null,
    onRevertScheduleMove: ((TaskItem, Int?, Int?, Boolean, Int?, Int?) -> Unit)? = null,
    onUndoSourceScheduleMove: ((TaskItem, Int?, Int?, Boolean, Int?, Int?) -> Unit)? = null,
    onRevertSubTaskMove: ((TaskItem, String, Int?, Int?, Boolean) -> Unit)? = null,
    now: LocalDateTime = LocalDateTime.now(),
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var showTimePicker by remember { mutableStateOf(false) }
    var showSameDayReschedule by remember { mutableStateOf(false) }
    var showMoveDatePicker by remember { mutableStateOf(false) }
    var pendingFuturePrompt by remember { mutableStateOf<PendingFutureTimePrompt?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var expanded by remember(task.id) { mutableStateOf(task.subtasks.isNotEmpty() && !task.isEffectivelyDone) }
    var showInlineAdder by remember { mutableStateOf(false) }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var newSubtaskMinutes by remember { mutableIntStateOf(30) }

    val today = now.toLocalDate()
    val dateChipFormatter = remember { DateTimeFormatter.ofPattern("MMM d") }
    val isDone = task.isEffectivelyDone

    if (showTimePicker) {
        val defaultWindow = remember { ScheduleTimeRules.defaultFutureTimeWindow() }
        val initH = task.reminderHour ?: task.startMinuteOfDay?.div(60) ?: (defaultWindow.first / 60)
        val initM = task.reminderMinute ?: task.startMinuteOfDay?.rem(60) ?: (defaultWindow.first % 60)
        CustomTimePickerDialog(
            initialHour = initH,
            initialMinute = initM,
            title = if (task.hasReminder) "Edit Reminder Time" else "Set Reminder Time",
            validationError = { h, m ->
                if (task.date.isBefore(today)) {
                    "Cannot schedule reminder on a past date"
                } else if (!ScheduleTimeRules.canMoveOrRescheduleTo(task.date, null, h, m)) {
                    "Choose a future reminder time on Today"
                } else null
            },
            onTimeSelected = { h, m ->
                onUpdateReminder(task, true, h, m)
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showSameDayReschedule) {
        RescheduleTimeDialog(
            task = task,
            targetDate = task.date,
            title = "Change Time",
            onConfirm = { sMin, eMin, remH, remM ->
                onRescheduleSameDayTime?.invoke(task, sMin, eMin, remH, remM)
            },
            onDismiss = { showSameDayReschedule = false }
        )
    }

    if (showMoveDatePicker) {
        CustomCalendarPickerDialog(
            initialDate = if (task.date.isAfter(today)) today else task.date.plusDays(1),
            minDate = today,
            title = "Move Schedule to Date",
            onDateSelected = { pickedDate ->
                val remH = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderHour else null
                val remM = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderMinute else null
                if (ScheduleTimeRules.needsFutureTimePickForDate(pickedDate, task.startMinuteOfDay, remH, remM)) {
                    pendingFuturePrompt = PendingFutureTimePrompt.MoveScheduleToDate(pickedDate)
                } else {
                    onContinueScheduleToDate?.invoke(task, pickedDate)
                }
            },
            onDismiss = { showMoveDatePicker = false }
        )
    }

    pendingFuturePrompt?.let { prompt ->
        val promptTargetDate = when (prompt) {
            is PendingFutureTimePrompt.MoveScheduleToDate -> prompt.targetDate
            PendingFutureTimePrompt.RevertScheduleMove -> task.movedFromDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
            PendingFutureTimePrompt.UndoSourceScheduleMove -> task.date
            is PendingFutureTimePrompt.RevertSubTaskMove -> prompt.targetDate
        }
        RescheduleTimeDialog(
            task = task,
            targetDate = promptTargetDate,
            title = "Pick Future Time",
            helperMessage = "Original time has passed today. Pick a future time to move this back.",
            requireTimedSlot = true,
            onConfirm = { sMin, eMin, remH, remM ->
                when (prompt) {
                    is PendingFutureTimePrompt.MoveScheduleToDate -> {
                        val updatedFirst = task.copy(
                            startMinuteOfDay = sMin,
                            endMinuteOfDay = eMin,
                            reminderHour = remH ?: task.reminderHour,
                            reminderMinute = remM ?: task.reminderMinute
                        )
                        onContinueScheduleToDate?.invoke(updatedFirst, prompt.targetDate)
                    }
                    PendingFutureTimePrompt.RevertScheduleMove -> {
                        onRevertScheduleMove?.invoke(task, sMin, eMin, true, remH, remM)
                    }
                    PendingFutureTimePrompt.UndoSourceScheduleMove -> {
                        onUndoSourceScheduleMove?.invoke(task, sMin, eMin, true, remH, remM)
                    }
                    is PendingFutureTimePrompt.RevertSubTaskMove -> {
                        onRevertSubTaskMove?.invoke(task, prompt.subTaskId, sMin, eMin, true)
                    }
                }
                pendingFuturePrompt = null
            },
            onDismiss = { pendingFuturePrompt = null }
        )
    }

    fun triggerRevertMovedSchedule() {
        val originEpoch = task.movedFromDateEpochDay ?: return
        val originDate = LocalDate.ofEpochDay(originEpoch)
        val remH = if (task.hasReminder) task.reminderHour else null
        val remM = if (task.hasReminder) task.reminderMinute else null
        if (ScheduleTimeRules.needsFutureTimePickForDate(originDate, task.startMinuteOfDay, remH, remM)) {
            pendingFuturePrompt = PendingFutureTimePrompt.RevertScheduleMove
        } else {
            onRevertScheduleMove?.invoke(task, null, null, false, null, null)
        }
    }

    fun triggerUndoSourceMove() {
        val remH = if (task.hasReminder) task.reminderHour else null
        val remM = if (task.hasReminder) task.reminderMinute else null
        if (ScheduleTimeRules.needsFutureTimePickForDate(task.date, task.startMinuteOfDay, remH, remM)) {
            pendingFuturePrompt = PendingFutureTimePrompt.UndoSourceScheduleMove
        } else {
            onUndoSourceScheduleMove?.invoke(task, null, null, false, null, null)
        }
    }

    val fraction = task.completionFraction
    val animatedProgress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "schedule_card_progress"
    )

    val nowMinute = now.hour * 60 + now.minute
    val isMoved = task.movedToDateEpochDay != null && task.subtasks.isEmpty()
    val isRunningWindow = !isDone && !isMoved && task.date == today &&
        task.startMinuteOfDay != null && task.endMinuteOfDay != null &&
        nowMinute in task.startMinuteOfDay..task.endMinuteOfDay
    val isMissed = !isRunningWindow && ScheduleTimeRules.isTaskMissed(task, now)
    val isReminderMissed = ScheduleTimeRules.isTaskReminderMissed(task, now)

    val statusLabel = when {
        isMoved -> {
            val dest = LocalDate.ofEpochDay(task.movedToDateEpochDay!!)
            "Moved ${dest.format(dateChipFormatter)}"
        }
        isDone -> "Completed"
        isRunningWindow -> "Running"
        isMissed -> "Missed"
        fraction > 0f -> "Running"
        else -> "Upcoming"
    }

    val cardBg = when {
        isDone -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isMissed -> MaterialTheme.colorScheme.surfaceContainerHigh
        fraction > 0f -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val shoulderBg = when {
        isMissed -> MaterialTheme.colorScheme.errorContainer
        else -> cardBg
    }
    val shoulderTextColor = when {
        isMissed -> MaterialTheme.colorScheme.onErrorContainer
        else -> when {
            isDone -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.74f)
            fraction > 0f -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.74f)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
        }
    }
    val cardTextColor = when {
        isDone -> MaterialTheme.colorScheme.onPrimaryContainer
        fraction > 0f && !isMissed -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val cardMutedColor = cardTextColor.copy(alpha = 0.74f)
    val gaugeAccent = when {
        isDone -> MaterialTheme.colorScheme.primary
        isMissed -> MaterialTheme.colorScheme.error
        fraction > 0f -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val canEditTime = !isDone && task.movedToDateEpochDay == null && !task.date.isBefore(today) && onRescheduleSameDayTime != null

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Left Time Rail (tap to change same-day time)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = canEditTime) {
                        haptic.lightClick()
                        showSameDayReschedule = true
                    }
                    .padding(top = 6.dp, bottom = 6.dp, end = 6.dp)
            ) {
                if (task.startMinuteOfDay != null) {
                    Text(
                        text = formatMinuteOfDayCompact(task.startMinuteOfDay),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (canEditTime) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (task.endMinuteOfDay != null) {
                        Canvas(
                            modifier = Modifier
                                .padding(vertical = 6.dp)
                                .width(2.dp)
                                .height(46.dp)
                        ) {
                            drawLine(
                                color = dashColor,
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                            )
                        }
                        Text(
                            text = formatMinuteOfDayCompact(task.endMinuteOfDay),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = "Anytime",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = if (canEditTime) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }

            // Right L-Shaped Notched Schedule Card
            Column(modifier = Modifier.weight(1f)) {
                // Top Row: Left Shoulder tab (Status) + Right Cutout Progress Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 16.dp))
                            .background(shoulderBg)
                            .clickable {
                                if (task.subtasks.isEmpty()) {
                                    haptic.toggleCheck()
                                    onToggleCompletion(task)
                                } else {
                                    haptic.lightClick()
                                    expanded = !expanded
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            ),
                            color = shoulderTextColor,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp, end = 4.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape),
                            color = gaugeAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "${task.completionPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Main Card Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(cardBg)
                        .then(
                            if (isMissed) {
                                Modifier.border(
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                    RoundedCornerShape(topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            if (task.subtasks.isEmpty()) {
                                haptic.toggleCheck()
                                onToggleCompletion(task)
                            } else {
                                haptic.lightClick()
                                expanded = !expanded
                            }
                        }
                        .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (task.subtasks.isEmpty()) {
                                        haptic.toggleCheck()
                                        onToggleCompletion(task)
                                    } else {
                                        haptic.lightClick()
                                        expanded = !expanded
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .rotate(45f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        gaugeAccent.copy(alpha = 0.35f),
                                        RoundedCornerShape(9.dp)
                                    )
                            )
                            ScheduleFractionalCircle(
                                fraction = fraction,
                                isCompleted = isDone,
                                accentColor = gaugeAccent,
                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                checkTint = MaterialTheme.colorScheme.onPrimary,
                                size = 24.dp
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.task,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                textDecoration = if (task.movedToDateEpochDay != null && task.subtasks.isEmpty()) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                },
                                color = cardTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            val subtitleParts = buildList {
                                if (task.categoryLabel.isNotBlank()) add(task.categoryLabel)
                                if (task.subtasks.isNotEmpty()) {
                                    add("${task.resolvedSubtasksCount}/${task.subtasks.size} tasks")
                                } else if (task.movedToDateEpochDay == null) {
                                    add("Single schedule")
                                }
                                if (task.movedFromDateEpochDay != null) {
                                    val fromDate = LocalDate.ofEpochDay(task.movedFromDateEpochDay)
                                    add("From ${if (fromDate == today) "Today" else fromDate.format(dateChipFormatter)}")
                                }
                                val mins = task.scheduleDurationMinutes
                                if (mins > 0) add("${mins}m")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = cardMutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (task.hasReminder && task.reminderFormatted != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsActive,
                                            contentDescription = if (isReminderMissed) "Reminder missed" else "Reminder set",
                                            tint = if (isReminderMissed) MaterialTheme.colorScheme.error else gaugeAccent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (isReminderMissed) "Missed ${task.reminderFormatted}" else task.reminderFormatted!!,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = if (isReminderMissed) FontWeight.Bold else FontWeight.Medium,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (isReminderMissed) MaterialTheme.colorScheme.error else gaugeAccent,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (task.subtasks.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptic.lightClick()
                                    expanded = !expanded
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (expanded) "Collapse tasks" else "Expand tasks",
                                    tint = cardMutedColor
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Schedule options",
                                    tint = cardMutedColor
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                if (canEditTime) {
                                    DropdownMenuItem(
                                        text = { Text("Change time") },
                                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            showSameDayReschedule = true
                                        }
                                    )
                                }
                                if (onAddSubTask != null) {
                                    DropdownMenuItem(
                                        text = { Text("Add task to schedule") },
                                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            expanded = true
                                            showInlineAdder = true
                                        }
                                    )
                                }
                                if (task.movedFromDateEpochDay != null && !isDone && onRevertScheduleMove != null) {
                                    val originDate = LocalDate.ofEpochDay(task.movedFromDateEpochDay)
                                    if (!originDate.isBefore(today)) {
                                        val originLabel = if (originDate == today) "Today" else originDate.format(dateChipFormatter)
                                        DropdownMenuItem(
                                            text = { Text("Move back to $originLabel") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                haptic.standardClick()
                                                triggerRevertMovedSchedule()
                                            }
                                        )
                                    }
                                }
                                if (task.movedToDateEpochDay != null && task.subtasks.isEmpty() && !task.date.isBefore(today) && onUndoSourceScheduleMove != null) {
                                    val todayOrDate = if (task.date == today) "Today" else task.date.format(dateChipFormatter)
                                    DropdownMenuItem(
                                        text = { Text("Undo move back to $todayOrDate") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            haptic.standardClick()
                                            triggerUndoSourceMove()
                                        }
                                    )
                                }
                                if (!isDone && (onContinueScheduleToTomorrow != null || onContinueScheduleToDate != null)) {
                                    val nextDay = task.date.plusDays(1)
                                    if (!nextDay.isBefore(today)) {
                                        val nextLabel = if (nextDay == today) "today" else if (nextDay == today.plusDays(1)) "tomorrow" else nextDay.format(dateChipFormatter)
                                        DropdownMenuItem(
                                            text = { Text("Continue to $nextLabel") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                haptic.standardClick()
                                                val remH = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderHour else null
                                                val remM = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderMinute else null
                                                if (ScheduleTimeRules.needsFutureTimePickForDate(nextDay, task.startMinuteOfDay, remH, remM)) {
                                                    pendingFuturePrompt = PendingFutureTimePrompt.MoveScheduleToDate(nextDay)
                                                } else if (onContinueScheduleToDate != null) {
                                                    onContinueScheduleToDate(task, nextDay)
                                                } else {
                                                    onContinueScheduleToTomorrow?.invoke(task)
                                                }
                                            }
                                        )
                                    }
                                    if (onContinueScheduleToDate != null) {
                                        DropdownMenuItem(
                                            text = { Text("Move to date...") },
                                            leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                showMoveDatePicker = true
                                            }
                                        )
                                    }
                                }
                                if (onFocusTask != null && !isDone) {
                                    DropdownMenuItem(
                                        text = { Text("Start Focus session") },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            haptic.success()
                                            onFocusTask(task)
                                        }
                                    )
                                }
                                if (!task.date.isBefore(today) && !isDone) {
                                    DropdownMenuItem(
                                        text = { Text(if (task.hasReminder) "Edit reminder (${task.reminderFormatted})" else "Set reminder") },
                                        leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            showTimePicker = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete schedule", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        haptic.lightClick()
                                        onDelete(task)
                                    }
                                )
                            }
                        }
                    }

                    // Expandable Subtasks inside the Schedule Group
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            task.subtasks.forEach { subtask ->
                                val canMoveSubForward = onMoveSubTaskToTomorrow != null &&
                                    !subtask.isResolved &&
                                    !task.date.plusDays(1).isBefore(today)
                                val subOriginDate = subtask.movedFromDateEpochDay?.let { LocalDate.ofEpochDay(it) }
                                val canRevertFromTomorrow = onRevertSubTaskMove != null &&
                                    subOriginDate != null &&
                                    !subtask.isCompleted &&
                                    !subOriginDate.isBefore(today)
                                val canUndoFromSource = onRevertSubTaskMove != null &&
                                    subtask.movedToDateEpochDay != null &&
                                    !task.date.isBefore(today)

                                SubTaskRow(
                                    subtask = subtask,
                                    today = today,
                                    dateFormatter = dateChipFormatter,
                                    onToggle = {
                                        haptic.toggleCheck()
                                        onToggleSubTask?.invoke(task, subtask.id)
                                    },
                                    onMoveTomorrow = if (canMoveSubForward) {
                                        {
                                            haptic.standardClick()
                                            onMoveSubTaskToTomorrow(task, subtask.id)
                                        }
                                    } else null,
                                    onRevertBack = when {
                                        canRevertFromTomorrow -> {
                                            {
                                                haptic.standardClick()
                                                if (ScheduleTimeRules.needsFutureTimePickForDate(subOriginDate, task.startMinuteOfDay, null, null)) {
                                                    pendingFuturePrompt = PendingFutureTimePrompt.RevertSubTaskMove(subtask.id, subOriginDate)
                                                } else {
                                                    onRevertSubTaskMove(task, subtask.id, null, null, false)
                                                }
                                            }
                                        }
                                        canUndoFromSource -> {
                                            {
                                                haptic.standardClick()
                                                if (ScheduleTimeRules.needsFutureTimePickForDate(task.date, task.startMinuteOfDay, null, null)) {
                                                    pendingFuturePrompt = PendingFutureTimePrompt.RevertSubTaskMove(subtask.id, task.date)
                                                } else {
                                                    onRevertSubTaskMove(task, subtask.id, null, null, false)
                                                }
                                            }
                                        }
                                        else -> null
                                    }
                                )
                            }

                            if (showInlineAdder && onAddSubTask != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = newSubtaskTitle,
                                                onValueChange = { newSubtaskTitle = it },
                                                placeholder = { Text("Task inside schedule...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                onClick = {
                                                    if (newSubtaskTitle.isNotBlank()) {
                                                        haptic.lightClick()
                                                        onAddSubTask(task, newSubtaskTitle, newSubtaskMinutes)
                                                        newSubtaskTitle = ""
                                                        showInlineAdder = false
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(15, 30, 45, 60).forEach { mins ->
                                                val selected = newSubtaskMinutes == mins
                                                Surface(
                                                    onClick = { newSubtaskMinutes = mins },
                                                    shape = CircleShape,
                                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                                                ) {
                                                    Text(
                                                        text = "${mins}m",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (onAddSubTask != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.lightClick()
                                            showInlineAdder = true
                                        }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = cardMutedColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Add task",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = cardMutedColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle horizontal dashed divider separating timeline slots
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 2.dp)
                .height(2.dp)
        ) {
            drawLine(
                color = dashColor.copy(alpha = 0.5f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
        }
    }
}

@Composable
private fun SubTaskRow(
    subtask: SubTask,
    today: LocalDate,
    dateFormatter: DateTimeFormatter,
    onToggle: () -> Unit,
    onMoveTomorrow: (() -> Unit)?,
    onRevertBack: (() -> Unit)? = null
) {
    val isMoved = subtask.movedToDateEpochDay != null
    val isResolved = subtask.isResolved

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isResolved) 0.52f else 0.82f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clickable(enabled = !isMoved) { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            subtask.isCompleted -> MaterialTheme.colorScheme.primary
                            isMoved -> MaterialTheme.colorScheme.secondaryContainer
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = if (subtask.isCompleted || isMoved) 0.dp else 1.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    subtask.isCompleted -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    isMoved -> Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Moved",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subtask.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isResolved) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (isResolved) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isResolved) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                subtask.movedToDateEpochDay?.let { movedEpoch ->
                    val movedDate = LocalDate.ofEpochDay(movedEpoch)
                    Text(
                        text = "Moved to ${if (movedDate == today.plusDays(1)) "Tomorrow" else movedDate.format(dateFormatter)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (subtask.movedToDateEpochDay == null && subtask.movedFromDateEpochDay != null) {
                    val fromDate = LocalDate.ofEpochDay(subtask.movedFromDateEpochDay)
                    Text(
                        text = "From ${if (fromDate == today) "Today" else fromDate.format(dateFormatter)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (subtask.durationMinutes > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${subtask.durationMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            if (onRevertBack != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onRevertBack,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Move back",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (onMoveTomorrow != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onMoveTomorrow,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Continue this task tomorrow",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
