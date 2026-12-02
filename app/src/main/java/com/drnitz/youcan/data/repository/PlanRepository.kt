package com.drnitz.youcan.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.drnitz.youcan.data.local.dao.DailyPlanDao
import com.drnitz.youcan.data.local.dao.ReminderDao
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TaskPriority
import com.drnitz.youcan.receiver.ExactAlarmReceiver
import com.drnitz.youcan.widget.WidgetUpdateHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class PlanRepository(
    private val context: Context,
    private val dailyPlanDao: DailyPlanDao,
    private val reminderDao: ReminderDao? = null
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun getPlansForDay(date: LocalDate): Flow<List<TaskItem>> {
        return dailyPlanDao.getPlansForDay(date.toEpochDay()).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun getScheduledDatesBetween(fromDate: LocalDate, toDate: LocalDate): Flow<Set<Long>> {
        return dailyPlanDao.getScheduledDateEpochDays(fromDate.toEpochDay(), toDate.toEpochDay())
            .map { it.toSet() }
    }

    fun getAllUpcomingTasks(fromDate: LocalDate = LocalDate.now()): Flow<List<TaskItem>> {
        return dailyPlanDao.getAllUpcomingTasks(fromDate.toEpochDay()).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun addTask(
        date: LocalDate,
        task: String,
        targetMinutes: Int = 0,
        hasReminder: Boolean = false,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        estimatedMinutes: Int = targetMinutes,
        subtasks: List<SubTask> = emptyList(),
        startMinuteOfDay: Int? = null,
        endMinuteOfDay: Int? = null,
        categoryLabel: String = "",
        seriesKey: String = UUID.randomUUID().toString()
    ): Long {
        val computedMinutes = when {
            startMinuteOfDay != null && endMinuteOfDay != null && endMinuteOfDay > startMinuteOfDay ->
                endMinuteOfDay - startMinuteOfDay
            estimatedMinutes > 0 -> estimatedMinutes
            subtasks.any { it.durationMinutes > 0 } -> subtasks.sumOf { it.durationMinutes.coerceAtLeast(0) }
            else -> targetMinutes
        }
        val entity = DailyPlanEntity(
            dateEpochDay = date.toEpochDay(),
            task = task,
            isCompleted = false,
            targetMinutes = computedMinutes,
            estimatedMinutes = computedMinutes,
            priority = priority.name,
            subtasksJson = serializeSubtasks(subtasks),
            hasReminder = hasReminder,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            categoryLabel = categoryLabel.trim(),
            seriesKey = seriesKey.ifBlank { UUID.randomUUID().toString() }
        )
        val id = dailyPlanDao.insertPlan(entity)
        val saved = entity.copy(id = id).toDomain()
        syncLinkedReminder(saved)
        WidgetUpdateHelper.updateAll(context)
        return id
    }

    suspend fun toggleSubTask(task: TaskItem, subTaskId: String) {
        val updatedSubtasks = task.subtasks.map {
            if (it.id == subTaskId && it.movedToDateEpochDay == null) {
                it.copy(isCompleted = !it.isCompleted)
            } else {
                it
            }
        }
        val allResolved = updatedSubtasks.isNotEmpty() && updatedSubtasks.all { it.isResolved }
        updateTask(task.copy(subtasks = updatedSubtasks, isCompleted = allResolved))
    }

    suspend fun addSubTaskToSchedule(
        task: TaskItem,
        title: String,
        durationMinutes: Int = 0
    ) {
        val cleaned = title.trim()
        if (cleaned.isEmpty()) return
        val newSub = SubTask(
            title = cleaned,
            durationMinutes = durationMinutes.coerceAtLeast(0)
        )
        val updatedSubtasks = task.subtasks + newSub
        updateTask(task.copy(subtasks = updatedSubtasks, isCompleted = false))
    }

    /**
     * Changes the schedule time window (or removes it to Anytime) on the same date, enforcing
     * the rule that moves on Today cannot land in a past time.
     */
    suspend fun rescheduleSameDayTime(
        task: TaskItem,
        newStartMinuteOfDay: Int?,
        newEndMinuteOfDay: Int?,
        newReminderHour: Int? = task.reminderHour,
        newReminderMinute: Int? = task.reminderMinute,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val remH = if (task.hasReminder) newReminderHour else null
        val remM = if (task.hasReminder) newReminderMinute else null
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(task.date, newStartMinuteOfDay, remH, remM, now)) {
            return false
        }
        val duration = when {
            newStartMinuteOfDay != null && newEndMinuteOfDay != null && newEndMinuteOfDay > newStartMinuteOfDay ->
                newEndMinuteOfDay - newStartMinuteOfDay
            task.subtasks.any { it.durationMinutes > 0 } ->
                task.subtasks.sumOf { it.durationMinutes.coerceAtLeast(0) }
            else -> task.estimatedMinutes.takeIf { it > 0 } ?: task.targetMinutes
        }
        val updated = task.copy(
            startMinuteOfDay = newStartMinuteOfDay,
            endMinuteOfDay = newEndMinuteOfDay,
            estimatedMinutes = duration,
            targetMinutes = duration,
            reminderHour = if (task.hasReminder) newReminderHour else task.reminderHour,
            reminderMinute = if (task.hasReminder) newReminderMinute else task.reminderMinute
        )
        updateTask(updated)
        return true
    }

    /**
     * Moves a single child task from [task] onto [targetDate] inside the matching schedule block
     * (creating the companion schedule on [targetDate] if needed), while leaving the original item
     * struck through with "Moved" metadata and marking [task] completed if all items are resolved.
     * Enforces future-date/time move rules.
     */
    suspend fun moveSubTaskToDate(
        task: TaskItem,
        subTaskId: String,
        targetDate: LocalDate = task.date.plusDays(1),
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(targetDate, task.startMinuteOfDay, null, null, now)) {
            return false
        }
        val targetEpochDay = targetDate.toEpochDay()
        val existingOnTarget = dailyPlanDao.getPlansForDaySync(targetEpochDay).map { it.toDomain() }
        val result = planSingleSubtaskMove(
            sourceSchedule = task,
            subTaskId = subTaskId,
            targetDate = targetDate,
            existingTargetSchedules = existingOnTarget
        ) ?: return false

        applyScheduleMovePlan(result)
        return true
    }

    /**
     * Continues an entire schedule block (standalone if it has no subtasks, or all remaining
     * uncompleted subtasks if multi-task) onto [targetDate], merging cleanly into any matching
     * schedule already present on [targetDate]. Enforces future-date/time move rules.
     */
    suspend fun continueScheduleToDate(
        task: TaskItem,
        targetDate: LocalDate = task.date.plusDays(1),
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val remH = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderHour else null
        val remM = if (task.subtasks.isEmpty() && task.hasReminder) task.reminderMinute else null
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(targetDate, task.startMinuteOfDay, remH, remM, now)) {
            return false
        }
        val targetEpochDay = targetDate.toEpochDay()
        val existingOnTarget = dailyPlanDao.getPlansForDaySync(targetEpochDay).map { it.toDomain() }
        val result = planScheduleContinuation(
            sourceSchedule = task,
            targetDate = targetDate,
            existingTargetSchedules = existingOnTarget
        ) ?: return false

        applyScheduleMovePlan(result)
        return true
    }

    /**
     * Reverts a moved schedule block on [movedSchedule] back to its origin date (e.g., Tomorrow -> Today),
     * restoring the origin record cleanly without leaving duplicates.
     */
    suspend fun revertScheduleToOriginDate(
        movedSchedule: TaskItem,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        overrideReminderHour: Int? = null,
        overrideReminderMinute: Int? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val originEpoch = movedSchedule.movedFromDateEpochDay ?: return false
        val originDate = LocalDate.ofEpochDay(originEpoch)
        val originList = dailyPlanDao.getPlansForDaySync(originEpoch).map { it.toDomain() }

        val checkStart = if (hasOverrideTime) overrideStartMinuteOfDay else movedSchedule.startMinuteOfDay
        val checkRemH = overrideReminderHour ?: if (movedSchedule.hasReminder) movedSchedule.reminderHour else null
        val checkRemM = overrideReminderMinute ?: if (movedSchedule.hasReminder) movedSchedule.reminderMinute else null
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(originDate, checkStart, checkRemH, checkRemM, now)) {
            return false
        }

        val plan = planScheduleRevert(
            movedSchedule = movedSchedule,
            originSchedules = originList,
            overrideStartMinuteOfDay = overrideStartMinuteOfDay,
            overrideEndMinuteOfDay = overrideEndMinuteOfDay,
            hasOverrideTime = hasOverrideTime,
            overrideReminderHour = overrideReminderHour,
            overrideReminderMinute = overrideReminderMinute
        ) ?: return false

        applyScheduleRevertPlan(plan)
        return true
    }

    /**
     * Undoes a move directly from a struck-through [sourceSchedule] on Today, removing its unresolved
     * copy from [movedToDateEpochDay] and restoring Today's record.
     */
    suspend fun undoMoveFromSourceSchedule(
        sourceSchedule: TaskItem,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        overrideReminderHour: Int? = null,
        overrideReminderMinute: Int? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val destEpoch = sourceSchedule.movedToDateEpochDay ?: return false
        val checkStart = if (hasOverrideTime) overrideStartMinuteOfDay else sourceSchedule.startMinuteOfDay
        val checkRemH = overrideReminderHour ?: if (sourceSchedule.hasReminder) sourceSchedule.reminderHour else null
        val checkRemM = overrideReminderMinute ?: if (sourceSchedule.hasReminder) sourceSchedule.reminderMinute else null
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(sourceSchedule.date, checkStart, checkRemH, checkRemM, now)) {
            return false
        }

        val destPlans = dailyPlanDao.getPlansForDaySync(destEpoch).map { it.toDomain() }
        val matchingDest = findMatchingTargetSchedule(destPlans, sourceSchedule.seriesKey, sourceSchedule)
        if (matchingDest != null) {
            // If destination had carried the linked reminder, delete or transfer cleanly via plan
            if (matchingDest.movedFromDateEpochDay == sourceSchedule.date.toEpochDay() && matchingDest.subtasks.isEmpty()) {
                deleteTask(matchingDest)
            } else if (matchingDest.subtasks.isEmpty() && matchingDest.task.equals(sourceSchedule.task, ignoreCase = true)) {
                deleteTask(matchingDest)
            }
        }

        val restoredStart = if (hasOverrideTime) overrideStartMinuteOfDay else sourceSchedule.startMinuteOfDay
        val restoredEnd = if (hasOverrideTime) overrideEndMinuteOfDay else sourceSchedule.endMinuteOfDay
        val restoredRemH = overrideReminderHour ?: sourceSchedule.reminderHour
        val restoredRemM = overrideReminderMinute ?: sourceSchedule.reminderMinute
        val shouldRestoreReminder = sourceSchedule.hasReminder || (matchingDest?.hasReminder == true)
        val updatedSource = sourceSchedule.copy(
            movedToDateEpochDay = null,
            isCompleted = false,
            startMinuteOfDay = restoredStart,
            endMinuteOfDay = restoredEnd,
            hasReminder = shouldRestoreReminder && restoredRemH != null && restoredRemM != null,
            reminderHour = restoredRemH,
            reminderMinute = restoredRemM
        )
        updateTask(updatedSource)
        return true
    }

    /**
     * Reverts a moved subtask from either its Tomorrow card ([movedSub.movedFromDateEpochDay != null])
     * or Today's struck-through subtask ([movedSub.movedToDateEpochDay != null]).
     */
    suspend fun revertSubTaskMove(
        schedule: TaskItem,
        subTaskId: String,
        overrideStartMinuteOfDay: Int? = null,
        overrideEndMinuteOfDay: Int? = null,
        hasOverrideTime: Boolean = false,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val targetSub = schedule.subtasks.find { it.id == subTaskId } ?: return false
        return if (targetSub.movedFromDateEpochDay != null) {
            val originEpoch = targetSub.movedFromDateEpochDay
            val originDate = LocalDate.ofEpochDay(originEpoch)
            val originList = dailyPlanDao.getPlansForDaySync(originEpoch).map { it.toDomain() }
            val matchedOrigin = findMatchingOriginSchedule(originList, schedule)
            val checkStart = if (hasOverrideTime) overrideStartMinuteOfDay else (matchedOrigin?.startMinuteOfDay ?: schedule.startMinuteOfDay)
            if (!ScheduleTimeRules.canMoveOrRescheduleTo(originDate, checkStart, null, null, now)) {
                return false
            }
            val plan = planSubTaskRevert(
                movedSchedule = schedule,
                movedSubTaskId = subTaskId,
                originSchedules = originList,
                overrideStartMinuteOfDay = overrideStartMinuteOfDay,
                overrideEndMinuteOfDay = overrideEndMinuteOfDay,
                hasOverrideTime = hasOverrideTime
            ) ?: return false
            applyScheduleRevertPlan(plan)
            true
        } else if (targetSub.movedToDateEpochDay != null) {
            val destEpoch = targetSub.movedToDateEpochDay
            val checkStart = if (hasOverrideTime) overrideStartMinuteOfDay else schedule.startMinuteOfDay
            if (!ScheduleTimeRules.canMoveOrRescheduleTo(schedule.date, checkStart, null, null, now)) {
                return false
            }
            val destList = dailyPlanDao.getPlansForDaySync(destEpoch).map { it.toDomain() }
            val matchedDest = findMatchingTargetSchedule(destList, schedule.seriesKey, schedule)
            if (matchedDest != null) {
                val subToRemove = matchedDest.subtasks.firstOrNull { sub ->
                    sub.movedFromDateEpochDay == schedule.date.toEpochDay() &&
                        sub.title.equals(targetSub.title, ignoreCase = true)
                } ?: matchedDest.subtasks.firstOrNull { it.title.equals(targetSub.title, ignoreCase = true) }
                if (subToRemove != null) {
                    val remaining = matchedDest.subtasks.filterNot { it.id == subToRemove.id }
                    if (remaining.isEmpty() && (matchedDest.movedFromDateEpochDay != null || subToRemove.movedFromDateEpochDay != null)) {
                        deleteTask(matchedDest)
                    } else {
                        updateTask(
                            matchedDest.copy(
                                subtasks = remaining,
                                isCompleted = remaining.isNotEmpty() && remaining.all { it.isResolved }
                            )
                        )
                    }
                }
            }
            val restoredSubtasks = schedule.subtasks.map { sub ->
                if (sub.id == subTaskId) {
                    sub.copy(movedToDateEpochDay = null, isCompleted = false)
                } else {
                    sub
                }
            }
            val restoredStart = if (hasOverrideTime) overrideStartMinuteOfDay else schedule.startMinuteOfDay
            val restoredEnd = if (hasOverrideTime) overrideEndMinuteOfDay else schedule.endMinuteOfDay
            updateTask(
                schedule.copy(
                    subtasks = restoredSubtasks,
                    isCompleted = restoredSubtasks.all { it.isResolved },
                    startMinuteOfDay = restoredStart,
                    endMinuteOfDay = restoredEnd
                )
            )
            true
        } else {
            false
        }
    }

    private suspend fun applyScheduleMovePlan(result: ScheduleMovePlan) {
        dailyPlanDao.updatePlan(result.updatedSource.toEntity())
        syncLinkedReminder(result.updatedSource)
        if (result.updatedExistingTarget != null) {
            dailyPlanDao.updatePlan(result.updatedExistingTarget.toEntity())
            syncLinkedReminder(result.updatedExistingTarget)
        } else if (result.newTargetToInsert != null) {
            val insertedId = dailyPlanDao.insertPlan(result.newTargetToInsert.toEntity())
            val insertedItem = result.newTargetToInsert.copy(id = insertedId)
            syncLinkedReminder(insertedItem)
        }
        WidgetUpdateHelper.updateAll(context)
    }

    private suspend fun applyScheduleRevertPlan(plan: ScheduleRevertPlan) {
        if (plan.targetToDelete != null) {
            deleteTask(plan.targetToDelete)
        } else if (plan.updatedTarget != null) {
            dailyPlanDao.updatePlan(plan.updatedTarget.toEntity())
            syncLinkedReminder(plan.updatedTarget)
        }

        if (plan.updatedOrigin != null) {
            dailyPlanDao.updatePlan(plan.updatedOrigin.toEntity())
            syncLinkedReminder(plan.updatedOrigin)
        } else if (plan.newOriginToInsert != null) {
            val insertedId = dailyPlanDao.insertPlan(plan.newOriginToInsert.toEntity())
            syncLinkedReminder(plan.newOriginToInsert.copy(id = insertedId))
        }
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun addPlan(date: LocalDate, task: String, targetMinutes: Int = 0): Long {
        return addTask(date, task, targetMinutes)
    }

    suspend fun updateTask(item: TaskItem) {
        dailyPlanDao.updatePlan(item.toEntity())
        syncLinkedReminder(item)
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun togglePlanCompletion(item: TaskItem) {
        val updated = if (item.subtasks.isEmpty()) {
            item.copy(isCompleted = !item.isCompleted)
        } else {
            val nextDone = !item.isEffectivelyDone
            val updatedSubtasks = item.subtasks.map { sub ->
                if (sub.movedToDateEpochDay != null) sub else sub.copy(isCompleted = nextDone)
            }
            item.copy(subtasks = updatedSubtasks, isCompleted = nextDone)
        }
        dailyPlanDao.updatePlan(updated.toEntity())
        syncLinkedReminder(updated)
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun togglePlanCompletion(taskId: Long) {
        val plan = dailyPlanDao.getPlanById(taskId) ?: return
        togglePlanCompletion(plan.toDomain())
    }

    suspend fun deleteTask(item: TaskItem) {
        cancelAlarm(item)
        if (reminderDao != null) {
            val linked = item.linkedReminderId?.let { reminderDao.getReminderById(it) }
                ?: reminderDao.getReminderByLinkedPlanId(item.id)
            if (linked != null) {
                ReminderRepository.cancelReminderAlarm(context, linked.id)
                reminderDao.deleteReminder(linked)
            }
        }
        dailyPlanDao.deletePlan(item.toEntity())
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun deletePlan(item: TaskItem) {
        deleteTask(item)
    }

    suspend fun copyPlansToDate(fromDate: LocalDate, toDate: LocalDate, now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (!ScheduleTimeRules.canMoveOrRescheduleTo(toDate, null, null, null, now)) return false
        val sourcePlans = dailyPlanDao.getPlansForDaySync(fromDate.toEpochDay()).map { it.toDomain() }
        var anyCopied = false
        for (plan in sourcePlans) {
            if (!plan.isEffectivelyDone) {
                if (continueScheduleToDate(plan, toDate, now)) {
                    anyCopied = true
                }
            }
        }
        return anyCopied
    }

    suspend fun rescheduleAllReminders() {
        val tasks = dailyPlanDao.getAllTasksWithReminderSync()
        for (entity in tasks) {
            val domain = entity.toDomain()
            if (reminderDao != null) {
                syncLinkedReminder(domain)
            } else {
                scheduleAlarm(domain)
            }
        }
    }

    private suspend fun syncLinkedReminder(plan: TaskItem) {
        val rDao = reminderDao
        if (rDao == null) {
            if (plan.hasReminder && !plan.isEffectivelyDone) {
                scheduleAlarm(plan)
            } else {
                cancelAlarm(plan)
            }
            return
        }

        // Prevent duplicate TYPE_TASK alarm whenever ReminderRepository handles linked reminder alarms
        cancelAlarm(plan)

        val existing = plan.linkedReminderId?.let { rDao.getReminderById(it) }
            ?: rDao.getReminderByLinkedPlanId(plan.id)

        if (plan.hasReminder && plan.reminderHour != null && plan.reminderMinute != null) {
            val isDone = plan.isEffectivelyDone
            val remEntity = StudyReminderEntity(
                id = existing?.id ?: 0L,
                title = plan.task,
                hour = plan.reminderHour,
                minute = plan.reminderMinute,
                daysOfWeek = "",
                oneOffDateEpochDay = plan.date.toEpochDay(),
                isEnabled = !isDone,
                linkedPlanId = plan.id,
                isCompleted = isDone
            )
            val savedId = if (existing == null) {
                rDao.insertReminder(remEntity)
            } else {
                rDao.updateReminder(remEntity)
                existing.id
            }

            if (plan.linkedReminderId != savedId) {
                dailyPlanDao.updatePlan(plan.copy(linkedReminderId = savedId).toEntity())
            }

            val finalDomain = StudyReminderItem(
                id = savedId,
                title = plan.task,
                hour = plan.reminderHour,
                minute = plan.reminderMinute,
                daysOfWeek = emptyList(),
                oneOffDate = plan.date,
                isEnabled = !isDone,
                linkedPlanId = plan.id,
                isCompleted = isDone
            )
            if (finalDomain.isEnabled && !finalDomain.isCompleted) {
                ReminderRepository.scheduleReminderAlarm(context, finalDomain)
            } else {
                ReminderRepository.cancelReminderAlarm(context, savedId)
            }
        } else if (existing != null) {
            ReminderRepository.cancelReminderAlarm(context, existing.id)
            rDao.deleteReminder(existing)
            if (plan.linkedReminderId != null) {
                dailyPlanDao.updatePlan(plan.copy(linkedReminderId = null).toEntity())
            }
        }
    }

    fun scheduleAlarm(item: TaskItem) {
        if (!item.hasReminder || item.reminderHour == null || item.reminderMinute == null) return
        val ldt = LocalDateTime.of(item.date, LocalTime.of(item.reminderHour, item.reminderMinute))
        val triggerMillis = ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (triggerMillis <= System.currentTimeMillis()) return

        val requestCode = ExactAlarmReceiver.taskRequestCode(item.id)
        val intent = Intent(context, ExactAlarmReceiver::class.java).apply {
            putExtra(ExactAlarmReceiver.EXTRA_REMINDER_ID, item.id)
            putExtra(ExactAlarmReceiver.EXTRA_REMINDER_TITLE, item.task)
            putExtra(ExactAlarmReceiver.EXTRA_ALARM_TYPE, ExactAlarmReceiver.TYPE_TASK)
            putExtra(ExactAlarmReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {}
    }

    fun cancelAlarm(item: TaskItem) {
        val intent = Intent(context, ExactAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ExactAlarmReceiver.taskRequestCode(item.id),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun DailyPlanEntity.toDomain(): TaskItem {
        return TaskItem(
            id = id,
            date = LocalDate.ofEpochDay(dateEpochDay),
            task = task,
            isCompleted = isCompleted,
            targetMinutes = targetMinutes,
            estimatedMinutes = if (estimatedMinutes > 0) estimatedMinutes else targetMinutes,
            priority = TaskPriority.fromString(priority),
            subtasks = parseSubtasks(subtasksJson),
            hasReminder = hasReminder,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            categoryLabel = categoryLabel,
            seriesKey = seriesKey,
            movedToDateEpochDay = movedToDateEpochDay,
            movedFromDateEpochDay = movedFromDateEpochDay,
            linkedReminderId = linkedReminderId
        )
    }

    private fun TaskItem.toEntity(): DailyPlanEntity {
        return DailyPlanEntity(
            id = id,
            dateEpochDay = date.toEpochDay(),
            task = task,
            isCompleted = isCompleted,
            targetMinutes = targetMinutes,
            estimatedMinutes = if (estimatedMinutes > 0) estimatedMinutes else targetMinutes,
            priority = priority.name,
            subtasksJson = serializeSubtasks(subtasks),
            hasReminder = hasReminder,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            startMinuteOfDay = startMinuteOfDay,
            endMinuteOfDay = endMinuteOfDay,
            categoryLabel = categoryLabel,
            seriesKey = seriesKey,
            movedToDateEpochDay = movedToDateEpochDay,
            movedFromDateEpochDay = movedFromDateEpochDay,
            linkedReminderId = linkedReminderId
        )
    }

    data class ScheduleMovePlan(
        val updatedSource: TaskItem,
        val updatedExistingTarget: TaskItem? = null,
        val newTargetToInsert: TaskItem? = null
    )

    data class ScheduleRevertPlan(
        val targetToDelete: TaskItem? = null,
        val updatedTarget: TaskItem? = null,
        val updatedOrigin: TaskItem? = null,
        val newOriginToInsert: TaskItem? = null
    )

    companion object {
        private val jsonEngine = Json { ignoreUnknownKeys = true }

        internal fun parseSubtasks(json: String?): List<SubTask> {
            if (json.isNullOrBlank() || json == "[]") return emptyList()
            return try {
                jsonEngine.parseToJsonElement(json).jsonArray.mapNotNull { element ->
                    val obj = element.jsonObject
                    val title = obj["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    SubTask(
                        id = obj["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
                        title = title,
                        isCompleted = obj["isCompleted"]?.jsonPrimitive?.booleanOrNull ?: false,
                        durationMinutes = obj["durationMinutes"]?.jsonPrimitive?.intOrNull ?: 0,
                        movedToDateEpochDay = obj["movedToDateEpochDay"]?.jsonPrimitive?.longOrNull,
                        movedFromDateEpochDay = obj["movedFromDateEpochDay"]?.jsonPrimitive?.longOrNull
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        internal fun serializeSubtasks(subtasks: List<SubTask>): String {
            if (subtasks.isEmpty()) return "[]"
            return buildJsonArray {
                for (st in subtasks) {
                    addJsonObject {
                        put("id", st.id)
                        put("title", st.title)
                        put("isCompleted", st.isCompleted)
                        if (st.durationMinutes > 0) put("durationMinutes", st.durationMinutes)
                        if (st.movedToDateEpochDay != null) put("movedToDateEpochDay", st.movedToDateEpochDay)
                        if (st.movedFromDateEpochDay != null) put("movedFromDateEpochDay", st.movedFromDateEpochDay)
                    }
                }
            }.toString()
        }

        private fun findMatchingTargetSchedule(
            candidates: List<TaskItem>,
            stableSeriesKey: String,
            source: TaskItem
        ): TaskItem? {
            return candidates.firstOrNull { candidate ->
                (stableSeriesKey.isNotBlank() && candidate.seriesKey == stableSeriesKey) ||
                    (candidate.task.trim().equals(source.task.trim(), ignoreCase = true) &&
                        candidate.startMinuteOfDay == source.startMinuteOfDay &&
                        candidate.endMinuteOfDay == source.endMinuteOfDay)
            }
        }

        private fun findMatchingOriginSchedule(
            originCandidates: List<TaskItem>,
            movedSchedule: TaskItem
        ): TaskItem? {
            return originCandidates.firstOrNull { candidate ->
                (movedSchedule.seriesKey.isNotBlank() && candidate.seriesKey == movedSchedule.seriesKey) ||
                    (candidate.task.trim().equals(movedSchedule.task.trim(), ignoreCase = true) &&
                        (candidate.movedToDateEpochDay == movedSchedule.date.toEpochDay() ||
                            candidate.subtasks.any { it.movedToDateEpochDay == movedSchedule.date.toEpochDay() }))
            }
        }

        fun planSingleSubtaskMove(
            sourceSchedule: TaskItem,
            subTaskId: String,
            targetDate: LocalDate,
            existingTargetSchedules: List<TaskItem>
        ): ScheduleMovePlan? {
            val targetSub = sourceSchedule.subtasks.find { it.id == subTaskId } ?: return null
            if (targetSub.movedToDateEpochDay != null) return null

            val sourceEpochDay = sourceSchedule.date.toEpochDay()
            val targetEpochDay = targetDate.toEpochDay()
            val stableKey = sourceSchedule.seriesKey.ifBlank { UUID.randomUUID().toString() }

            val updatedSourceSubtasks = sourceSchedule.subtasks.map { sub ->
                if (sub.id == subTaskId) {
                    sub.copy(isCompleted = false, movedToDateEpochDay = targetEpochDay)
                } else {
                    sub
                }
            }
            val sourceFullyDone = updatedSourceSubtasks.all { it.isResolved }
            val updatedSource = sourceSchedule.copy(
                seriesKey = stableKey,
                subtasks = updatedSourceSubtasks,
                isCompleted = sourceFullyDone
            )

            val movedChildCopy = SubTask(
                id = UUID.randomUUID().toString(),
                title = targetSub.title,
                isCompleted = false,
                durationMinutes = targetSub.durationMinutes,
                movedToDateEpochDay = null,
                movedFromDateEpochDay = sourceEpochDay
            )

            val matchedTarget = findMatchingTargetSchedule(existingTargetSchedules, stableKey, sourceSchedule)
            return if (matchedTarget != null) {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    updatedExistingTarget = matchedTarget.copy(
                        seriesKey = stableKey,
                        isCompleted = false,
                        movedToDateEpochDay = null,
                        movedFromDateEpochDay = matchedTarget.movedFromDateEpochDay ?: sourceEpochDay,
                        subtasks = matchedTarget.subtasks + movedChildCopy
                    )
                )
            } else {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    newTargetToInsert = TaskItem(
                        id = 0L,
                        date = targetDate,
                        task = sourceSchedule.task,
                        isCompleted = false,
                        targetMinutes = sourceSchedule.targetMinutes,
                        estimatedMinutes = sourceSchedule.estimatedMinutes,
                        priority = sourceSchedule.priority,
                        subtasks = listOf(movedChildCopy),
                        hasReminder = false,
                        startMinuteOfDay = sourceSchedule.startMinuteOfDay,
                        endMinuteOfDay = sourceSchedule.endMinuteOfDay,
                        categoryLabel = sourceSchedule.categoryLabel,
                        seriesKey = stableKey,
                        movedFromDateEpochDay = sourceEpochDay
                    )
                )
            }
        }

        fun planScheduleContinuation(
            sourceSchedule: TaskItem,
            targetDate: LocalDate,
            existingTargetSchedules: List<TaskItem>
        ): ScheduleMovePlan? {
            val sourceEpochDay = sourceSchedule.date.toEpochDay()
            val targetEpochDay = targetDate.toEpochDay()
            val stableKey = sourceSchedule.seriesKey.ifBlank { UUID.randomUUID().toString() }
            val matchedTarget = findMatchingTargetSchedule(existingTargetSchedules, stableKey, sourceSchedule)

            if (sourceSchedule.subtasks.isEmpty()) {
                if (sourceSchedule.isEffectivelyDone) return null
                val updatedSource = sourceSchedule.copy(
                    seriesKey = stableKey,
                    movedToDateEpochDay = targetEpochDay,
                    isCompleted = true,
                    hasReminder = false
                )
                return if (matchedTarget != null) {
                    ScheduleMovePlan(updatedSource = updatedSource)
                } else {
                    ScheduleMovePlan(
                        updatedSource = updatedSource,
                        newTargetToInsert = TaskItem(
                            id = 0L,
                            date = targetDate,
                            task = sourceSchedule.task,
                            isCompleted = false,
                            targetMinutes = sourceSchedule.targetMinutes,
                            estimatedMinutes = sourceSchedule.estimatedMinutes,
                            priority = sourceSchedule.priority,
                            subtasks = emptyList(),
                            hasReminder = sourceSchedule.hasReminder,
                            reminderHour = sourceSchedule.reminderHour,
                            reminderMinute = sourceSchedule.reminderMinute,
                            startMinuteOfDay = sourceSchedule.startMinuteOfDay,
                            endMinuteOfDay = sourceSchedule.endMinuteOfDay,
                            categoryLabel = sourceSchedule.categoryLabel,
                            seriesKey = stableKey,
                            movedFromDateEpochDay = sourceEpochDay
                        )
                    )
                }
            }

            val unresolvedSubs = sourceSchedule.subtasks.filter { !it.isResolved }
            if (unresolvedSubs.isEmpty()) return null

            val updatedSourceSubtasks = sourceSchedule.subtasks.map { sub ->
                if (!sub.isResolved) {
                    sub.copy(isCompleted = false, movedToDateEpochDay = targetEpochDay)
                } else {
                    sub
                }
            }
            val updatedSource = sourceSchedule.copy(
                seriesKey = stableKey,
                subtasks = updatedSourceSubtasks,
                isCompleted = true,
                hasReminder = if (matchedTarget == null) false else sourceSchedule.hasReminder
            )
            val movedCopies = unresolvedSubs.map { sub ->
                SubTask(
                    id = UUID.randomUUID().toString(),
                    title = sub.title,
                    isCompleted = false,
                    durationMinutes = sub.durationMinutes,
                    movedToDateEpochDay = null,
                    movedFromDateEpochDay = sourceEpochDay
                )
            }

            return if (matchedTarget != null) {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    updatedExistingTarget = matchedTarget.copy(
                        seriesKey = stableKey,
                        isCompleted = false,
                        movedToDateEpochDay = null,
                        movedFromDateEpochDay = matchedTarget.movedFromDateEpochDay ?: sourceEpochDay,
                        subtasks = matchedTarget.subtasks + movedCopies
                    )
                )
            } else {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    newTargetToInsert = TaskItem(
                        id = 0L,
                        date = targetDate,
                        task = sourceSchedule.task,
                        isCompleted = false,
                        targetMinutes = sourceSchedule.targetMinutes,
                        estimatedMinutes = sourceSchedule.estimatedMinutes,
                        priority = sourceSchedule.priority,
                        subtasks = movedCopies,
                        hasReminder = sourceSchedule.hasReminder,
                        reminderHour = sourceSchedule.reminderHour,
                        reminderMinute = sourceSchedule.reminderMinute,
                        startMinuteOfDay = sourceSchedule.startMinuteOfDay,
                        endMinuteOfDay = sourceSchedule.endMinuteOfDay,
                        categoryLabel = sourceSchedule.categoryLabel,
                        seriesKey = stableKey,
                        movedFromDateEpochDay = sourceEpochDay
                    )
                )
            }
        }

        fun planScheduleRevert(
            movedSchedule: TaskItem,
            originSchedules: List<TaskItem>,
            overrideStartMinuteOfDay: Int? = null,
            overrideEndMinuteOfDay: Int? = null,
            hasOverrideTime: Boolean = false,
            overrideReminderHour: Int? = null,
            overrideReminderMinute: Int? = null
        ): ScheduleRevertPlan? {
            val originEpoch = movedSchedule.movedFromDateEpochDay ?: return null
            val originDate = LocalDate.ofEpochDay(originEpoch)
            val movedDateEpoch = movedSchedule.date.toEpochDay()
            val matchedOrigin = findMatchingOriginSchedule(originSchedules, movedSchedule)

            if (movedSchedule.subtasks.isEmpty()) {
                val updatedOrigin = if (matchedOrigin != null) {
                    val startMin = if (hasOverrideTime) overrideStartMinuteOfDay else matchedOrigin.startMinuteOfDay
                    val endMin = if (hasOverrideTime) overrideEndMinuteOfDay else matchedOrigin.endMinuteOfDay
                    val remH = overrideReminderHour ?: movedSchedule.reminderHour ?: matchedOrigin.reminderHour
                    val remM = overrideReminderMinute ?: movedSchedule.reminderMinute ?: matchedOrigin.reminderMinute
                    val restoreRem = movedSchedule.hasReminder || matchedOrigin.hasReminder
                    matchedOrigin.copy(
                        movedToDateEpochDay = null,
                        isCompleted = false,
                        startMinuteOfDay = startMin,
                        endMinuteOfDay = endMin,
                        hasReminder = restoreRem && remH != null && remM != null,
                        reminderHour = remH,
                        reminderMinute = remM
                    )
                } else null

                val insertOrigin = if (matchedOrigin == null) {
                    movedSchedule.copy(
                        id = 0L,
                        date = originDate,
                        movedFromDateEpochDay = null,
                        movedToDateEpochDay = null,
                        isCompleted = false,
                        linkedReminderId = null,
                        startMinuteOfDay = if (hasOverrideTime) overrideStartMinuteOfDay else movedSchedule.startMinuteOfDay,
                        endMinuteOfDay = if (hasOverrideTime) overrideEndMinuteOfDay else movedSchedule.endMinuteOfDay,
                        reminderHour = overrideReminderHour ?: movedSchedule.reminderHour,
                        reminderMinute = overrideReminderMinute ?: movedSchedule.reminderMinute
                    )
                } else null

                return ScheduleRevertPlan(
                    targetToDelete = movedSchedule,
                    updatedOrigin = updatedOrigin,
                    newOriginToInsert = insertOrigin
                )
            }

            val movedFromOriginSubs = movedSchedule.subtasks.filter { it.movedFromDateEpochDay == originEpoch }
            if (movedFromOriginSubs.isEmpty()) return null
            val remainingTargetSubs = movedSchedule.subtasks.filterNot { it.movedFromDateEpochDay == originEpoch }

            val targetDelete = if (remainingTargetSubs.isEmpty()) movedSchedule else null
            val targetUpdate = if (remainingTargetSubs.isNotEmpty()) {
                movedSchedule.copy(
                    subtasks = remainingTargetSubs,
                    movedFromDateEpochDay = remainingTargetSubs.firstNotNullOfOrNull { it.movedFromDateEpochDay },
                    isCompleted = remainingTargetSubs.all { it.isResolved }
                )
            } else null

            val updatedOrigin = if (matchedOrigin != null) {
                val restoredTitles = movedFromOriginSubs.map { it.title.trim().lowercase() }.toMutableList()
                val restoredSubtasks = matchedOrigin.subtasks.map { sub ->
                    val idx = if (sub.movedToDateEpochDay == movedDateEpoch) {
                        restoredTitles.indexOf(sub.title.trim().lowercase())
                    } else -1
                    if (idx >= 0) {
                        restoredTitles.removeAt(idx)
                        sub.copy(movedToDateEpochDay = null, isCompleted = false)
                    } else {
                        sub
                    }
                }
                val startMin = if (hasOverrideTime) overrideStartMinuteOfDay else matchedOrigin.startMinuteOfDay
                val endMin = if (hasOverrideTime) overrideEndMinuteOfDay else matchedOrigin.endMinuteOfDay
                val remH = overrideReminderHour ?: movedSchedule.reminderHour ?: matchedOrigin.reminderHour
                val remM = overrideReminderMinute ?: movedSchedule.reminderMinute ?: matchedOrigin.reminderMinute
                val restoreRem = movedSchedule.hasReminder || matchedOrigin.hasReminder
                matchedOrigin.copy(
                    subtasks = restoredSubtasks,
                    isCompleted = restoredSubtasks.all { it.isResolved },
                    startMinuteOfDay = startMin,
                    endMinuteOfDay = endMin,
                    hasReminder = restoreRem && remH != null && remM != null,
                    reminderHour = remH,
                    reminderMinute = remM
                )
            } else null

            val insertOrigin = if (matchedOrigin == null) {
                movedSchedule.copy(
                    id = 0L,
                    date = originDate,
                    movedFromDateEpochDay = null,
                    movedToDateEpochDay = null,
                    isCompleted = false,
                    linkedReminderId = null,
                    subtasks = movedFromOriginSubs.map { it.copy(movedFromDateEpochDay = null, isCompleted = false) },
                    startMinuteOfDay = if (hasOverrideTime) overrideStartMinuteOfDay else movedSchedule.startMinuteOfDay,
                    endMinuteOfDay = if (hasOverrideTime) overrideEndMinuteOfDay else movedSchedule.endMinuteOfDay
                )
            } else null

            return ScheduleRevertPlan(
                targetToDelete = targetDelete,
                updatedTarget = targetUpdate,
                updatedOrigin = updatedOrigin,
                newOriginToInsert = insertOrigin
            )
        }

        fun planSubTaskRevert(
            movedSchedule: TaskItem,
            movedSubTaskId: String,
            originSchedules: List<TaskItem>,
            overrideStartMinuteOfDay: Int? = null,
            overrideEndMinuteOfDay: Int? = null,
            hasOverrideTime: Boolean = false
        ): ScheduleRevertPlan? {
            val movedSub = movedSchedule.subtasks.find { it.id == movedSubTaskId } ?: return null
            val originEpoch = movedSub.movedFromDateEpochDay ?: return null
            val originDate = LocalDate.ofEpochDay(originEpoch)
            val movedDateEpoch = movedSchedule.date.toEpochDay()
            val matchedOrigin = findMatchingOriginSchedule(originSchedules, movedSchedule)

            val remainingTargetSubs = movedSchedule.subtasks.filterNot { it.id == movedSubTaskId }
            val deleteTarget = remainingTargetSubs.isEmpty() && movedSchedule.movedFromDateEpochDay != null
            val updatedTarget = if (!deleteTarget) {
                movedSchedule.copy(
                    subtasks = remainingTargetSubs,
                    isCompleted = remainingTargetSubs.isNotEmpty() && remainingTargetSubs.all { it.isResolved }
                )
            } else null

            val updatedOrigin = if (matchedOrigin != null) {
                var matchedOnce = false
                val restoredSubs = matchedOrigin.subtasks.map { sub ->
                    if (!matchedOnce &&
                        sub.movedToDateEpochDay == movedDateEpoch &&
                        sub.title.trim().equals(movedSub.title.trim(), ignoreCase = true)
                    ) {
                        matchedOnce = true
                        sub.copy(movedToDateEpochDay = null, isCompleted = false)
                    } else {
                        sub
                    }
                }
                val finalSubs = if (matchedOnce) {
                    restoredSubs
                } else {
                    restoredSubs + movedSub.copy(movedFromDateEpochDay = null, isCompleted = false)
                }
                matchedOrigin.copy(
                    subtasks = finalSubs,
                    isCompleted = finalSubs.all { it.isResolved },
                    startMinuteOfDay = if (hasOverrideTime) overrideStartMinuteOfDay else matchedOrigin.startMinuteOfDay,
                    endMinuteOfDay = if (hasOverrideTime) overrideEndMinuteOfDay else matchedOrigin.endMinuteOfDay
                )
            } else null

            val newOrigin = if (matchedOrigin == null) {
                movedSchedule.copy(
                    id = 0L,
                    date = originDate,
                    movedFromDateEpochDay = null,
                    movedToDateEpochDay = null,
                    isCompleted = false,
                    hasReminder = false,
                    linkedReminderId = null,
                    subtasks = listOf(movedSub.copy(id = UUID.randomUUID().toString(), movedFromDateEpochDay = null, isCompleted = false)),
                    startMinuteOfDay = if (hasOverrideTime) overrideStartMinuteOfDay else movedSchedule.startMinuteOfDay,
                    endMinuteOfDay = if (hasOverrideTime) overrideEndMinuteOfDay else movedSchedule.endMinuteOfDay
                )
            } else null

            return ScheduleRevertPlan(
                targetToDelete = if (deleteTarget) movedSchedule else null,
                updatedTarget = updatedTarget,
                updatedOrigin = updatedOrigin,
                newOriginToInsert = newOrigin
            )
        }
    }
}

typealias TaskRepository = PlanRepository
