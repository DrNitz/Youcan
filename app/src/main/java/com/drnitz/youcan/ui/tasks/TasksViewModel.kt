package com.drnitz.youcan.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.data.repository.ReminderRepository
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TaskPriority
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(
    private val planRepo: PlanRepository,
    private val reminderRepo: ReminderRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val tasks: StateFlow<List<TaskItem>> = _selectedDate
        .flatMapLatest { date -> planRepo.getPlansForDay(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Exposes all dates with schedules within +-1 month of selectedDate so past/future strip dots work seamlessly
    val scheduledDateEpochDays: StateFlow<Set<Long>> = _selectedDate
        .flatMapLatest { date ->
            val ym = YearMonth.from(date)
            planRepo.getScheduledDatesBetween(
                fromDate = ym.minusMonths(1).atDay(1),
                toDate = ym.plusMonths(1).atEndOfMonth()
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val reminders: StateFlow<List<StudyReminderItem>> = reminderRepo.allReminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun addTask(
        task: String,
        date: LocalDate,
        targetMinutes: Int,
        hasReminder: Boolean,
        reminderHour: Int?,
        reminderMinute: Int?,
        priority: TaskPriority = TaskPriority.MEDIUM,
        estimatedMinutes: Int = targetMinutes,
        subtasks: List<SubTask> = emptyList(),
        startMinuteOfDay: Int? = null,
        endMinuteOfDay: Int? = null,
        categoryLabel: String = ""
    ) {
        viewModelScope.launch {
            planRepo.addTask(
                date = date,
                task = task,
                targetMinutes = targetMinutes,
                hasReminder = hasReminder,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                priority = priority,
                estimatedMinutes = estimatedMinutes,
                subtasks = subtasks,
                startMinuteOfDay = startMinuteOfDay,
                endMinuteOfDay = endMinuteOfDay,
                categoryLabel = categoryLabel
            )
        }
    }

    fun toggleSubTask(task: TaskItem, subTaskId: String) {
        viewModelScope.launch {
            planRepo.toggleSubTask(task, subTaskId)
        }
    }

    fun addSubTaskToSchedule(task: TaskItem, title: String, durationMinutes: Int = 0) {
        viewModelScope.launch {
            planRepo.addSubTaskToSchedule(task, title, durationMinutes)
        }
    }

    fun rescheduleTaskTime(
        task: TaskItem,
        newStartMinuteOfDay: Int?,
        newEndMinuteOfDay: Int?,
        newReminderHour: Int? = task.reminderHour,
        newReminderMinute: Int? = task.reminderMinute,
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.rescheduleSameDayTime(
                task = task,
                newStartMinuteOfDay = newStartMinuteOfDay,
                newEndMinuteOfDay = newEndMinuteOfDay,
                newReminderHour = newReminderHour,
                newReminderMinute = newReminderMinute
            )
            if (!ok) onRejected()
        }
    }

    fun moveSubTaskToDate(
        task: TaskItem,
        subTaskId: String,
        targetDate: LocalDate = task.date.plusDays(1),
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.moveSubTaskToDate(task, subTaskId, targetDate)
            if (!ok) onRejected()
        }
    }

    fun continueScheduleToDate(
        task: TaskItem,
        targetDate: LocalDate = task.date.plusDays(1),
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.continueScheduleToDate(task, targetDate)
            if (!ok) onRejected()
        }
    }

    fun revertScheduleMove(
        movedTask: TaskItem,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        overrideReminderHour: Int? = null,
        overrideReminderMinute: Int? = null,
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.revertScheduleToOriginDate(
                movedSchedule = movedTask,
                overrideStartMinuteOfDay = overrideStartMinuteOfDay,
                overrideEndMinuteOfDay = overrideEndMinuteOfDay,
                hasOverrideTime = hasOverrideTime,
                overrideReminderHour = overrideReminderHour,
                overrideReminderMinute = overrideReminderMinute
            )
            if (!ok) onRejected()
        }
    }

    fun undoMoveFromSourceSchedule(
        sourceTask: TaskItem,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        overrideReminderHour: Int? = null,
        overrideReminderMinute: Int? = null,
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.undoMoveFromSourceSchedule(
                sourceSchedule = sourceTask,
                overrideStartMinuteOfDay = overrideStartMinuteOfDay,
                overrideEndMinuteOfDay = overrideEndMinuteOfDay,
                hasOverrideTime = hasOverrideTime,
                overrideReminderHour = overrideReminderHour,
                overrideReminderMinute = overrideReminderMinute
            )
            if (!ok) onRejected()
        }
    }

    fun revertSubTaskMove(
        task: TaskItem,
        subTaskId: String,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = planRepo.revertSubTaskMove(
                schedule = task,
                subTaskId = subTaskId,
                overrideStartMinuteOfDay = overrideStartMinuteOfDay,
                overrideEndMinuteOfDay = overrideEndMinuteOfDay,
                hasOverrideTime = hasOverrideTime
            )
            if (!ok) onRejected()
        }
    }

    fun toggleTask(task: TaskItem) {
        viewModelScope.launch {
            planRepo.togglePlanCompletion(task)
        }
    }

    fun deleteTask(task: TaskItem) {
        viewModelScope.launch {
            planRepo.deleteTask(task)
        }
    }

    fun updateTaskReminder(task: TaskItem, hasReminder: Boolean, hour: Int?, minute: Int?) {
        viewModelScope.launch {
            planRepo.updateTask(task.copy(hasReminder = hasReminder, reminderHour = hour, reminderMinute = minute))
        }
    }

    fun copyTasksToTomorrow() {
        val currentDate = _selectedDate.value
        viewModelScope.launch {
            planRepo.copyPlansToDate(currentDate, currentDate.plusDays(1))
        }
    }

    fun addReminder(
        title: String,
        hour: Int,
        minute: Int,
        daysOfWeek: List<Int>,
        oneOffDate: LocalDate? = null
    ) {
        viewModelScope.launch {
            reminderRepo.addReminder(title, hour, minute, daysOfWeek, oneOffDate)
        }
    }

    fun rescheduleReminder(
        reminder: StudyReminderItem,
        title: String,
        hour: Int,
        minute: Int,
        daysOfWeek: List<Int>,
        oneOffDate: LocalDate?,
        onRejected: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = reminderRepo.rescheduleReminder(
                item = reminder.copy(title = title),
                hour = hour,
                minute = minute,
                oneOffDate = oneOffDate,
                daysOfWeek = daysOfWeek
            )
            if (!ok) onRejected()
        }
    }

    fun toggleReminder(reminder: StudyReminderItem, isEnabled: Boolean) {
        viewModelScope.launch {
            reminderRepo.updateReminder(reminder.copy(isEnabled = isEnabled))
        }
    }

    fun toggleReminderCompletion(reminder: StudyReminderItem) {
        viewModelScope.launch {
            reminderRepo.toggleCompletion(reminder)
        }
    }

    fun deleteReminder(reminder: StudyReminderItem) {
        viewModelScope.launch {
            reminderRepo.deleteReminder(reminder)
        }
    }
}
