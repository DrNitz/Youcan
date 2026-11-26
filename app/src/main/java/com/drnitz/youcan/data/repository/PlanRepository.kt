package com.drnitz.youcan.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.drnitz.youcan.data.local.dao.DailyPlanDao
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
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
    private val dailyPlanDao: DailyPlanDao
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
        if (hasReminder) {
            scheduleAlarm(saved)
        }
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
     * Moves a single child task from [task] onto [targetDate] inside the matching schedule block
     * (creating the companion schedule on [targetDate] if needed), while leaving the original item
     * struck through with "Moved" metadata and marking [task] completed if all items are resolved.
     */
    suspend fun moveSubTaskToDate(
        task: TaskItem,
        subTaskId: String,
        targetDate: LocalDate = task.date.plusDays(1)
    ) {
        val targetEpochDay = targetDate.toEpochDay()
        val existingOnTarget = dailyPlanDao.getPlansForDaySync(targetEpochDay).map { it.toDomain() }
        val result = planSingleSubtaskMove(
            sourceSchedule = task,
            subTaskId = subTaskId,
            targetDate = targetDate,
            existingTargetSchedules = existingOnTarget
        ) ?: return

        dailyPlanDao.updatePlan(result.updatedSource.toEntity())
        if (result.updatedSource.isCompleted) {
            cancelAlarm(result.updatedSource)
        }
        if (result.updatedExistingTarget != null) {
            dailyPlanDao.updatePlan(result.updatedExistingTarget.toEntity())
        } else if (result.newTargetToInsert != null) {
            dailyPlanDao.insertPlan(result.newTargetToInsert.toEntity())
        }
        WidgetUpdateHelper.updateAll(context)
    }

    /**
     * Continues an entire schedule block (standalone if it has no subtasks, or all remaining
     * uncompleted subtasks if multi-task) onto [targetDate], merging cleanly into any matching
     * schedule already present on [targetDate].
     */
    suspend fun continueScheduleToDate(
        task: TaskItem,
        targetDate: LocalDate = task.date.plusDays(1)
    ) {
        val targetEpochDay = targetDate.toEpochDay()
        val existingOnTarget = dailyPlanDao.getPlansForDaySync(targetEpochDay).map { it.toDomain() }
        val result = planScheduleContinuation(
            sourceSchedule = task,
            targetDate = targetDate,
            existingTargetSchedules = existingOnTarget
        ) ?: return

        dailyPlanDao.updatePlan(result.updatedSource.toEntity())
        if (result.updatedSource.isCompleted) {
            cancelAlarm(result.updatedSource)
        }
        if (result.updatedExistingTarget != null) {
            dailyPlanDao.updatePlan(result.updatedExistingTarget.toEntity())
        } else if (result.newTargetToInsert != null) {
            dailyPlanDao.insertPlan(result.newTargetToInsert.toEntity())
        }
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun addPlan(date: LocalDate, task: String, targetMinutes: Int = 0): Long {
        return addTask(date, task, targetMinutes)
    }

    suspend fun updateTask(item: TaskItem) {
        dailyPlanDao.updatePlan(item.toEntity())
        if (item.hasReminder && !item.isCompleted) {
            scheduleAlarm(item)
        } else {
            cancelAlarm(item)
        }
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
        if (updated.isCompleted) {
            cancelAlarm(item)
        } else if (updated.hasReminder) {
            scheduleAlarm(updated)
        }
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun togglePlanCompletion(taskId: Long) {
        val plan = dailyPlanDao.getPlanById(taskId) ?: return
        togglePlanCompletion(plan.toDomain())
    }

    suspend fun deleteTask(item: TaskItem) {
        cancelAlarm(item)
        dailyPlanDao.deletePlan(item.toEntity())
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun deletePlan(item: TaskItem) {
        deleteTask(item)
    }

    suspend fun copyPlansToDate(fromDate: LocalDate, toDate: LocalDate) {
        val sourcePlans = dailyPlanDao.getPlansForDaySync(fromDate.toEpochDay()).map { it.toDomain() }
        for (plan in sourcePlans) {
            if (!plan.isEffectivelyDone) {
                continueScheduleToDate(plan, toDate)
            }
        }
    }

    suspend fun rescheduleAllReminders() {
        val tasks = dailyPlanDao.getAllTasksWithReminderSync()
        for (entity in tasks) {
            scheduleAlarm(entity.toDomain())
        }
    }

    fun scheduleAlarm(item: TaskItem) {
        if (!item.hasReminder || item.reminderHour == null || item.reminderMinute == null) return
        val ldt = LocalDateTime.of(item.date, LocalTime.of(item.reminderHour, item.reminderMinute))
        val triggerMillis = ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (triggerMillis <= System.currentTimeMillis()) return

        val intent = Intent(context, ExactAlarmReceiver::class.java).apply {
            putExtra("reminder_id", item.id)
            putExtra("reminder_title", item.task)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            (item.id + 100000).toInt(),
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
            (item.id + 100000).toInt(),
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
            movedToDateEpochDay = movedToDateEpochDay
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
            movedToDateEpochDay = movedToDateEpochDay
        )
    }

    data class ScheduleMovePlan(
        val updatedSource: TaskItem,
        val updatedExistingTarget: TaskItem? = null,
        val newTargetToInsert: TaskItem? = null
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
                        movedToDateEpochDay = obj["movedToDateEpochDay"]?.jsonPrimitive?.longOrNull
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

        fun planSingleSubtaskMove(
            sourceSchedule: TaskItem,
            subTaskId: String,
            targetDate: LocalDate,
            existingTargetSchedules: List<TaskItem>
        ): ScheduleMovePlan? {
            val targetSub = sourceSchedule.subtasks.find { it.id == subTaskId } ?: return null
            if (targetSub.movedToDateEpochDay != null) return null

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
                movedToDateEpochDay = null
            )

            val matchedTarget = findMatchingTargetSchedule(existingTargetSchedules, stableKey, sourceSchedule)
            return if (matchedTarget != null) {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    updatedExistingTarget = matchedTarget.copy(
                        seriesKey = stableKey,
                        isCompleted = false,
                        movedToDateEpochDay = null,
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
                        seriesKey = stableKey
                    )
                )
            }
        }

        fun planScheduleContinuation(
            sourceSchedule: TaskItem,
            targetDate: LocalDate,
            existingTargetSchedules: List<TaskItem>
        ): ScheduleMovePlan? {
            val targetEpochDay = targetDate.toEpochDay()
            val stableKey = sourceSchedule.seriesKey.ifBlank { UUID.randomUUID().toString() }
            val matchedTarget = findMatchingTargetSchedule(existingTargetSchedules, stableKey, sourceSchedule)

            if (sourceSchedule.subtasks.isEmpty()) {
                if (sourceSchedule.isEffectivelyDone) return null
                val updatedSource = sourceSchedule.copy(
                    seriesKey = stableKey,
                    movedToDateEpochDay = targetEpochDay,
                    isCompleted = true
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
                            hasReminder = false,
                            startMinuteOfDay = sourceSchedule.startMinuteOfDay,
                            endMinuteOfDay = sourceSchedule.endMinuteOfDay,
                            categoryLabel = sourceSchedule.categoryLabel,
                            seriesKey = stableKey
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
                isCompleted = true
            )
            val movedCopies = unresolvedSubs.map { sub ->
                SubTask(
                    id = UUID.randomUUID().toString(),
                    title = sub.title,
                    isCompleted = false,
                    durationMinutes = sub.durationMinutes,
                    movedToDateEpochDay = null
                )
            }

            return if (matchedTarget != null) {
                ScheduleMovePlan(
                    updatedSource = updatedSource,
                    updatedExistingTarget = matchedTarget.copy(
                        seriesKey = stableKey,
                        isCompleted = false,
                        movedToDateEpochDay = null,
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
                        hasReminder = false,
                        startMinuteOfDay = sourceSchedule.startMinuteOfDay,
                        endMinuteOfDay = sourceSchedule.endMinuteOfDay,
                        categoryLabel = sourceSchedule.categoryLabel,
                        seriesKey = stableKey
                    )
                )
            }
        }
    }
}

typealias TaskRepository = PlanRepository
