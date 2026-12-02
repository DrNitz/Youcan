package com.drnitz.youcan.domain.model

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Pure validation & smart-default helpers for Schedule, Task, and Reminder date/time rules.
 */
object ScheduleTimeRules {

    /**
     * Checks whether adding a new schedule/task with [date], optional [startMinuteOfDay],
     * or optional reminder ([reminderHour], [reminderMinute]) lands in the past relative to [now].
     */
    fun isPastForNewSchedule(
        date: LocalDate,
        startMinuteOfDay: Int?,
        reminderHour: Int?,
        reminderMinute: Int?,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val today = now.toLocalDate()
        if (date.isBefore(today)) return true
        if (date.isAfter(today)) return false

        val nowMinute = now.hour * 60 + now.minute
        if (startMinuteOfDay != null && startMinuteOfDay < nowMinute) return true
        if (reminderHour != null && reminderMinute != null) {
            if (reminderHour * 60 + reminderMinute < nowMinute) return true
        }
        return false
    }

    /**
     * Checks whether adding a new reminder for [oneOffDate] (or repeating today/tomorrow)
     * at ([hour], [minute]) targets a past date/time relative to [now].
     * For repeating reminders ([isRecurring] = true), dates don't apply so this returns false.
     */
    fun isPastForNewReminder(
        oneOffDate: LocalDate?,
        hour: Int,
        minute: Int,
        isRecurring: Boolean,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        if (isRecurring || oneOffDate == null) return false
        val today = now.toLocalDate()
        if (oneOffDate.isBefore(today)) return true
        if (oneOffDate.isAfter(today)) return false
        val nowMinute = now.hour * 60 + now.minute
        return (hour * 60 + minute) < nowMinute
    }

    /**
     * Enforces the strict move/reschedule rule: existing schedules, tasks, and reminders
     * can ONLY be moved to today (strictly future time) or future dates, never to past dates or past times.
     */
    fun canMoveOrRescheduleTo(
        targetDate: LocalDate,
        startMinuteOfDay: Int? = null,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val today = now.toLocalDate()
        if (targetDate.isBefore(today)) return false
        if (targetDate.isAfter(today)) return true

        val nowMinute = now.hour * 60 + now.minute
        if (startMinuteOfDay != null && startMinuteOfDay <= nowMinute) return false
        if (reminderHour != null && reminderMinute != null) {
            if (reminderHour * 60 + reminderMinute <= nowMinute) return false
        }
        return true
    }

    /**
     * Returns true if [targetDate] is Today and the item's existing time/reminder has already passed,
     * requiring the user to pick a future time slot before reverting back to Today (Option 1A).
     */
    fun needsFutureTimePickForDate(
        targetDate: LocalDate,
        startMinuteOfDay: Int?,
        reminderHour: Int?,
        reminderMinute: Int?,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val today = now.toLocalDate()
        if (targetDate != today) return false
        val nowMinute = now.hour * 60 + now.minute
        val startPassed = startMinuteOfDay != null && startMinuteOfDay <= nowMinute
        val reminderPassed = reminderHour != null && reminderMinute != null &&
            (reminderHour * 60 + reminderMinute) <= nowMinute
        return startPassed || reminderPassed
    }

    /**
     * Suggests a safe upcoming (startMinuteOfDay, endMinuteOfDay) pair on [now] so newly opened
     * dialogs don't default to a stale past hour (e.g. 9:00 AM).
     */
    fun defaultFutureTimeWindow(
        now: LocalDateTime = LocalDateTime.now(),
        durationMinutes: Int = 60
    ): Pair<Int, Int> {
        val nowMinute = now.hour * 60 + now.minute
        val roundedNextHalfHour = ((nowMinute / 30) + 1) * 30
        val maxStart = 23 * 60 + 58
        val startMinute = if (roundedNextHalfHour <= maxStart) {
            roundedNextHalfHour
        } else {
            (nowMinute + 1).coerceAtMost(maxStart)
        }
        val endMinute = (startMinute + durationMinutes.coerceAtLeast(15)).coerceAtMost(23 * 60 + 59)
        return startMinute to endMinute
    }

    /**
     * Returns true when an unfinished [task] has exceeded its scheduled date/time relative to [now]
     * without being completed or moved to another date.
     *
     * Note: While inside an active `[startMinuteOfDay, endMinuteOfDay]` block today, the task is
     * currently running (not yet missed) and flips to missed once `now` passes `endMinuteOfDay`.
     */
    fun isTaskMissed(
        task: TaskItem,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        if (task.isEffectivelyDone) return false
        val today = now.toLocalDate()
        if (task.date.isBefore(today)) return true
        if (task.date.isAfter(today)) return false

        val nowMinute = now.hour * 60 + now.minute
        val deadlineMinute = task.endMinuteOfDay
            ?: task.startMinuteOfDay
            ?: if (task.hasReminder && task.reminderHour != null && task.reminderMinute != null) {
                task.reminderHour * 60 + task.reminderMinute
            } else {
                null
            }
        return deadlineMinute != null && nowMinute > deadlineMinute
    }

    /**
     * Returns true when an unfinished [task] has an active reminder whose scheduled time on
     * `task.date` has already passed relative to [now].
     */
    fun isTaskReminderMissed(
        task: TaskItem,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        if (task.isEffectivelyDone || !task.hasReminder || task.reminderHour == null || task.reminderMinute == null) {
            return false
        }
        val today = now.toLocalDate()
        if (task.date.isBefore(today)) return true
        if (task.date.isAfter(today)) return false
        val nowMinute = now.hour * 60 + now.minute
        return nowMinute > (task.reminderHour * 60 + task.reminderMinute)
    }

    /**
     * Returns true when an uncompleted [reminder] for [referenceDate] has already passed its
     * scheduled time relative to [now].
     */
    fun isReminderMissed(
        reminder: StudyReminderItem,
        now: LocalDateTime = LocalDateTime.now(),
        referenceDate: LocalDate = now.toLocalDate()
    ): Boolean {
        if (reminder.isCompleted) return false
        val today = now.toLocalDate()
        val nowMinute = now.hour * 60 + now.minute
        val reminderMinute = reminder.hour * 60 + reminder.minute

        if (reminder.daysOfWeek.isEmpty()) {
            val targetDate = reminder.oneOffDate ?: referenceDate
            if (targetDate.isBefore(today)) return true
            if (targetDate.isAfter(today)) return false
            return nowMinute > reminderMinute
        }

        if (!reminder.isEnabled || referenceDate.isAfter(today)) return false
        if (!reminder.daysOfWeek.contains(referenceDate.dayOfWeek.value)) return false
        if (referenceDate.isBefore(today)) return true
        return nowMinute > reminderMinute
    }
}
