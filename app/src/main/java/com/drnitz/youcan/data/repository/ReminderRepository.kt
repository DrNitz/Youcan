package com.drnitz.youcan.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.drnitz.youcan.data.local.dao.DailyPlanDao
import com.drnitz.youcan.data.local.dao.ReminderDao
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.receiver.ExactAlarmReceiver
import com.drnitz.youcan.widget.WidgetUpdateHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRepository(
    private val context: Context,
    private val reminderDao: ReminderDao,
    private val dailyPlanDao: DailyPlanDao? = null
) {
    val allReminders: Flow<List<StudyReminderItem>> = reminderDao.getAllReminders().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun addReminder(
        title: String,
        hour: Int,
        minute: Int,
        daysOfWeek: List<Int>,
        oneOffDate: LocalDate? = null,
        linkedPlanId: Long? = null,
        isCompleted: Boolean = false
    ): Long {
        val entity = StudyReminderEntity(
            title = title,
            hour = hour,
            minute = minute,
            daysOfWeek = daysOfWeek.joinToString(","),
            oneOffDateEpochDay = oneOffDate?.toEpochDay(),
            isEnabled = !isCompleted,
            linkedPlanId = linkedPlanId,
            isCompleted = isCompleted
        )
        val id = reminderDao.insertReminder(entity)
        val savedItem = entity.copy(id = id).toDomain()
        if (!savedItem.isCompleted) {
            scheduleAlarm(savedItem)
        }
        WidgetUpdateHelper.updateReminderWidgets(context)
        return id
    }

    suspend fun updateReminder(item: StudyReminderItem) {
        val normalized = if (item.isCompleted) item.copy(isEnabled = false) else item
        reminderDao.updateReminder(normalized.toEntity())
        if (normalized.isEnabled && !normalized.isCompleted) {
            scheduleAlarm(normalized)
        } else {
            cancelAlarm(normalized)
        }
        syncLinkedPlanFromReminder(normalized)
        WidgetUpdateHelper.updateAll(context)
    }

    /**
     * Reschedules a reminder's time (and optional one-off date), enforcing the future-time rule.
     * Returns true if applied, false if rejected as a past date/time move.
     */
    suspend fun rescheduleReminder(
        item: StudyReminderItem,
        hour: Int,
        minute: Int,
        oneOffDate: LocalDate? = item.oneOffDate,
        daysOfWeek: List<Int> = item.daysOfWeek,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val checkDate = oneOffDate
        if (checkDate != null && daysOfWeek.isEmpty() &&
            !ScheduleTimeRules.canMoveOrRescheduleTo(
                targetDate = checkDate,
                reminderHour = hour,
                reminderMinute = minute,
                now = now
            )
        ) {
            return false
        }
        if (checkDate == null && daysOfWeek.isEmpty() &&
            !ScheduleTimeRules.canMoveOrRescheduleTo(
                targetDate = now.toLocalDate(),
                reminderHour = hour,
                reminderMinute = minute,
                now = now
            )
        ) {
            return false
        }

        val updated = item.copy(
            hour = hour,
            minute = minute,
            oneOffDate = oneOffDate,
            daysOfWeek = daysOfWeek
        )
        updateReminder(updated)
        return true
    }

    suspend fun toggleReminder(id: Long) {
        val entity = reminderDao.getReminderById(id) ?: return
        val nextEnabled = !entity.isEnabled
        val updated = entity.copy(
            isEnabled = nextEnabled,
            isCompleted = if (nextEnabled) false else entity.isCompleted
        )
        reminderDao.updateReminder(updated)
        val domain = updated.toDomain()
        if (updated.isEnabled && !updated.isCompleted) {
            scheduleAlarm(domain)
        } else {
            cancelAlarm(domain)
        }
        if (nextEnabled && entity.isCompleted) {
            syncLinkedPlanCompletion(entity.linkedPlanId, completed = false)
        }
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun toggleCompletion(item: StudyReminderItem) {
        toggleCompletion(item.id)
    }

    suspend fun toggleCompletion(id: Long) {
        val entity = reminderDao.getReminderById(id) ?: return
        val nextCompleted = !entity.isCompleted
        val updated = entity.copy(
            isCompleted = nextCompleted,
            isEnabled = !nextCompleted
        )
        reminderDao.updateReminder(updated)
        val domain = updated.toDomain()
        if (updated.isEnabled && !updated.isCompleted) {
            scheduleAlarm(domain)
        } else {
            cancelAlarm(domain)
        }
        syncLinkedPlanCompletion(entity.linkedPlanId, completed = nextCompleted)
        WidgetUpdateHelper.updateAll(context)
    }

    suspend fun deleteReminder(item: StudyReminderItem) {
        cancelAlarm(item)
        reminderDao.deleteReminder(item.toEntity())
        val planId = item.linkedPlanId
        if (planId != null && dailyPlanDao != null) {
            val plan = dailyPlanDao.getPlanById(planId)
            if (plan != null) {
                dailyPlanDao.updatePlan(
                    plan.copy(
                        hasReminder = false,
                        reminderHour = null,
                        reminderMinute = null,
                        linkedReminderId = null
                    )
                )
            }
        }
        WidgetUpdateHelper.updateAll(context)
    }

    private suspend fun syncLinkedPlanFromReminder(reminder: StudyReminderItem) {
        val planId = reminder.linkedPlanId ?: return
        val dao = dailyPlanDao ?: return
        val plan = dao.getPlanById(planId) ?: return
        dao.updatePlan(
            plan.copy(
                hasReminder = true,
                reminderHour = reminder.hour,
                reminderMinute = reminder.minute,
                isCompleted = reminder.isCompleted,
                linkedReminderId = reminder.id
            )
        )
    }

    private suspend fun syncLinkedPlanCompletion(planId: Long?, completed: Boolean) {
        if (planId == null || dailyPlanDao == null) return
        val plan = dailyPlanDao.getPlanById(planId) ?: return
        val existingSubtasks = PlanRepository.parseSubtasks(plan.subtasksJson)
        val updatedSubtasks = if (existingSubtasks.isEmpty()) {
            existingSubtasks
        } else {
            existingSubtasks.map { sub ->
                if (sub.movedToDateEpochDay != null) sub else sub.copy(isCompleted = completed)
            }
        }
        val effectiveDone = if (updatedSubtasks.isNotEmpty()) {
            updatedSubtasks.all { it.isResolved }
        } else {
            completed
        }
        dailyPlanDao.updatePlan(
            plan.copy(
                isCompleted = effectiveDone,
                subtasksJson = PlanRepository.serializeSubtasks(updatedSubtasks)
            )
        )
    }

    suspend fun rescheduleAllEnabledReminders() {
        val enabled = reminderDao.getEnabledRemindersSync()
        for (entity in enabled) {
            if (!entity.isCompleted) {
                scheduleAlarm(entity.toDomain())
            }
        }
    }

    suspend fun rescheduleRecurringReminderAfterFire(id: Long) {
        val entity = reminderDao.getReminderById(id) ?: return
        val domain = entity.toDomain()
        if (!domain.isEnabled || domain.isCompleted || domain.daysOfWeek.isEmpty()) return
        scheduleAlarm(domain, minFutureMillis = System.currentTimeMillis() + 65_000L)
    }

    fun scheduleAlarm(item: StudyReminderItem, minFutureMillis: Long = System.currentTimeMillis()) {
        scheduleReminderAlarm(context, item, minFutureMillis)
    }

    fun cancelAlarm(item: StudyReminderItem) {
        cancelReminderAlarm(context, item.id)
    }

    private fun StudyReminderEntity.toDomain(): StudyReminderItem {
        val days = daysOfWeek.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        val oneOff = oneOffDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        return StudyReminderItem(
            id = id,
            title = title,
            hour = hour,
            minute = minute,
            daysOfWeek = days,
            oneOffDate = oneOff,
            isEnabled = isEnabled,
            linkedPlanId = linkedPlanId,
            isCompleted = isCompleted
        )
    }

    private fun StudyReminderItem.toEntity(): StudyReminderEntity {
        return StudyReminderEntity(
            id = id,
            title = title,
            hour = hour,
            minute = minute,
            daysOfWeek = daysOfWeek.joinToString(","),
            oneOffDateEpochDay = oneOffDate?.toEpochDay(),
            isEnabled = isEnabled,
            linkedPlanId = linkedPlanId,
            isCompleted = isCompleted
        )
    }

    companion object {
        fun scheduleReminderAlarm(
            context: Context,
            item: StudyReminderItem,
            minFutureMillis: Long = System.currentTimeMillis()
        ) {
            if (!item.isEnabled || item.isCompleted) return
            val nextTriggerMillis = calculateNextTriggerMillis(item, minFutureMillis) ?: return
            val requestCode = ExactAlarmReceiver.reminderRequestCode(item.id)
            val intent = Intent(context, ExactAlarmReceiver::class.java).apply {
                putExtra(ExactAlarmReceiver.EXTRA_REMINDER_ID, item.id)
                putExtra(ExactAlarmReceiver.EXTRA_LINKED_PLAN_ID, item.linkedPlanId ?: 0L)
                putExtra(ExactAlarmReceiver.EXTRA_REMINDER_TITLE, item.title)
                putExtra(ExactAlarmReceiver.EXTRA_ALARM_TYPE, ExactAlarmReceiver.TYPE_REMINDER)
                putExtra(ExactAlarmReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        nextTriggerMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        nextTriggerMillis,
                        pendingIntent
                    )
                }
            } catch (_: SecurityException) {
                // Degrade gracefully if exact alarm permission was revoked by user
            }
        }

        fun cancelReminderAlarm(context: Context, reminderId: Long) {
            val intent = Intent(context, ExactAlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                ExactAlarmReceiver.reminderRequestCode(reminderId),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        internal fun calculateNextTriggerMillis(
            item: StudyReminderItem,
            minFutureMillis: Long = System.currentTimeMillis()
        ): Long? {
            val now = LocalDateTime.now()
            val zone = ZoneId.systemDefault()
            val thresholdMillis = maxOf(System.currentTimeMillis(), minFutureMillis)

            if (item.oneOffDate != null) {
                val triggerMillis = item.oneOffDate.atTime(item.hour, item.minute)
                    .atZone(zone).toInstant().toEpochMilli()
                if (triggerMillis > thresholdMillis) {
                    return triggerMillis
                }
                return null
            }

            if (item.daysOfWeek.isEmpty()) {
                // One-off for today or tomorrow
                var triggerTime = now.toLocalDate().atTime(item.hour, item.minute)
                var triggerMillis = triggerTime.atZone(zone).toInstant().toEpochMilli()
                if (triggerMillis <= thresholdMillis) {
                    triggerTime = triggerTime.plusDays(1)
                    triggerMillis = triggerTime.atZone(zone).toInstant().toEpochMilli()
                }
                return triggerMillis
            }

            // Recurring weekly on specific days
            val targetDays = item.daysOfWeek.map { DayOfWeek.of(it) }.toSet()
            var checkDate = now.toLocalDate()
            for (i in 0..7) {
                if (targetDays.contains(checkDate.dayOfWeek)) {
                    val candidateMillis = checkDate.atTime(item.hour, item.minute)
                        .atZone(zone).toInstant().toEpochMilli()
                    if (candidateMillis > thresholdMillis) {
                        return candidateMillis
                    }
                }
                checkDate = checkDate.plusDays(1)
            }
            return null
        }
    }
}
