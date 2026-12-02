package com.drnitz.youcan

import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.domain.model.ScheduleTimeRules
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleRulesAndRevertTest {

    @Test
    fun newScheduleAndReminderPastTimeDetectionMatchesNow() {
        val now = LocalDateTime.of(2026, 12, 1, 14, 30)
        val today = now.toLocalDate()
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        assertTrue(ScheduleTimeRules.isPastForNewSchedule(yesterday, 16 * 60, null, null, now))
        assertTrue(ScheduleTimeRules.isPastForNewSchedule(today, 9 * 60, null, null, now))
        assertTrue(ScheduleTimeRules.isPastForNewSchedule(today, 15 * 60, 10, 0, now))
        assertFalse(ScheduleTimeRules.isPastForNewSchedule(today, 15 * 60, 15, 0, now))
        assertFalse(ScheduleTimeRules.isPastForNewSchedule(tomorrow, 8 * 60, 8, 0, now))

        assertTrue(ScheduleTimeRules.isPastForNewReminder(yesterday, 18, 0, isRecurring = false, now = now))
        assertTrue(ScheduleTimeRules.isPastForNewReminder(today, 14, 0, isRecurring = false, now = now))
        assertFalse(ScheduleTimeRules.isPastForNewReminder(today, 15, 0, isRecurring = false, now = now))
        assertFalse(ScheduleTimeRules.isPastForNewReminder(yesterday, 8, 0, isRecurring = true, now = now))
    }

    @Test
    fun moveRuleDisallowsPastDatesAndPastTimesOnToday() {
        val now = LocalDateTime.of(2026, 12, 1, 14, 30)
        val today = now.toLocalDate()
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        assertFalse(ScheduleTimeRules.canMoveOrRescheduleTo(yesterday, 16 * 60, null, null, now))
        assertFalse(ScheduleTimeRules.canMoveOrRescheduleTo(today, 14 * 60, null, null, now))
        assertFalse(ScheduleTimeRules.canMoveOrRescheduleTo(today, 14 * 60 + 30, null, null, now))
        assertFalse(ScheduleTimeRules.canMoveOrRescheduleTo(today, 16 * 60, 13, 0, now))
        assertTrue(ScheduleTimeRules.canMoveOrRescheduleTo(today, 15 * 60, 15, 0, now))
        assertTrue(ScheduleTimeRules.canMoveOrRescheduleTo(tomorrow, 8 * 60, 8, 0, now))
        assertTrue(ScheduleTimeRules.canMoveOrRescheduleTo(today, null, null, null, now))

        assertTrue(ScheduleTimeRules.needsFutureTimePickForDate(today, 9 * 60, null, null, now))
        assertFalse(ScheduleTimeRules.needsFutureTimePickForDate(today, 16 * 60, null, null, now))
        assertFalse(ScheduleTimeRules.needsFutureTimePickForDate(tomorrow, 9 * 60, null, null, now))
    }

    @Test
    fun standaloneScheduleMoveAndRevertRestoresOriginCleanlyWithFutureOverride() {
        val today = LocalDate.of(2026, 12, 1)
        val tomorrow = today.plusDays(1)
        val original = TaskItem(
            id = 42L,
            date = today,
            task = "Neuroanatomy Review",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 10 * 60,
            hasReminder = true,
            reminderHour = 9,
            reminderMinute = 0,
            seriesKey = "neuro-series"
        )

        val movePlan = PlanRepository.planScheduleContinuation(
            sourceSchedule = original,
            targetDate = tomorrow,
            existingTargetSchedules = emptyList()
        )
        assertNotNull(movePlan)
        val movedSource = movePlan!!.updatedSource
        val tomorrowCopy = movePlan.newTargetToInsert!!.copy(id = 43L)
        assertEquals(tomorrow.toEpochDay(), movedSource.movedToDateEpochDay)
        assertTrue(movedSource.isCompleted)
        assertFalse(movedSource.hasReminder)
        assertEquals(today.toEpochDay(), tomorrowCopy.movedFromDateEpochDay)
        assertTrue(tomorrowCopy.hasReminder)

        // Revert tomorrow -> today with Choice 1A future time override (15:30..16:30)
        val revertPlan = PlanRepository.planScheduleRevert(
            movedSchedule = tomorrowCopy,
            originSchedules = listOf(movedSource),
            overrideStartMinuteOfDay = 15 * 60 + 30,
            overrideEndMinuteOfDay = 16 * 60 + 30,
            hasOverrideTime = true,
            overrideReminderHour = 15,
            overrideReminderMinute = 30
        )
        assertNotNull(revertPlan)
        assertEquals(tomorrowCopy.id, revertPlan!!.targetToDelete?.id)
        assertNotNull(revertPlan.updatedOrigin)
        val restored = revertPlan.updatedOrigin!!
        assertNull(restored.movedToDateEpochDay)
        assertFalse(restored.isCompleted)
        assertEquals(15 * 60 + 30, restored.startMinuteOfDay)
        assertEquals(16 * 60 + 30, restored.endMinuteOfDay)
        assertTrue(restored.hasReminder)
        assertEquals(15, restored.reminderHour)
        assertEquals(30, restored.reminderMinute)
    }

    @Test
    fun revertingSingleMovedSubtaskKeepsNewlyAddedTomorrowSubtasksIntact() {
        val today = LocalDate.of(2026, 12, 1)
        val tomorrow = today.plusDays(1)
        val todaySource = TaskItem(
            id = 10L,
            date = today,
            task = "Clinic Prep",
            seriesKey = "clinic-prep",
            subtasks = listOf(
                SubTask(id = "s1", title = "Read notes", isCompleted = true),
                SubTask(id = "s2", title = "Solve MCQs", isCompleted = false)
            )
        )

        val moveSubPlan = PlanRepository.planSingleSubtaskMove(
            sourceSchedule = todaySource,
            subTaskId = "s2",
            targetDate = tomorrow,
            existingTargetSchedules = emptyList()
        )!!
        val updatedTodaySource = moveSubPlan.updatedSource
        assertTrue(updatedTodaySource.isCompleted)

        val targetInserted = moveSubPlan.newTargetToInsert!!
        val tomorrowTargetWithExtra = targetInserted.copy(
            id = 11L,
            subtasks = targetInserted.subtasks + SubTask(id = "extra", title = "Extra tomorrow task")
        )
        val movedSubId = tomorrowTargetWithExtra.subtasks.first().id

        val revertSubPlan = PlanRepository.planSubTaskRevert(
            movedSchedule = tomorrowTargetWithExtra,
            movedSubTaskId = movedSubId,
            originSchedules = listOf(updatedTodaySource)
        )!!

        // Tomorrow schedule must stay alive with the extra task intact
        assertNull(revertSubPlan.targetToDelete)
        assertNotNull(revertSubPlan.updatedTarget)
        assertEquals(listOf("Extra tomorrow task"), revertSubPlan.updatedTarget!!.subtasks.map { it.title })

        // Today source must unmark s2 and return to unfinished (not completed)
        val restoredToday = revertSubPlan.updatedOrigin!!
        assertFalse(restoredToday.isCompleted)
        val s2 = restoredToday.subtasks.first { it.id == "s2" }
        assertNull(s2.movedToDateEpochDay)
        assertFalse(s2.isCompleted)
    }

    @Test
    fun passedScheduleAndReminderTodayOrPastMarkAsMissedUntilCompleted() {
        val now = LocalDateTime.of(2026, 12, 2, 23, 45)
        val today = now.toLocalDate()
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        // Task at 8:00 AM today with reminder -> Missed at 23:45
        val passedMorningTask = TaskItem(
            id = 1L,
            date = today,
            task = "Morning Anatomy",
            startMinuteOfDay = 8 * 60,
            endMinuteOfDay = 8 * 60 + 30,
            hasReminder = true,
            reminderHour = 8,
            reminderMinute = 0
        )
        assertTrue(ScheduleTimeRules.isTaskMissed(passedMorningTask, now))
        assertTrue(ScheduleTimeRules.isTaskReminderMissed(passedMorningTask, now))

        // Task with only a reminder at 8:00 AM today -> Missed at 23:45
        val passedReminderOnlyTask = TaskItem(
            id = 2L,
            date = today,
            task = "Quick Quiz",
            hasReminder = true,
            reminderHour = 8,
            reminderMinute = 0
        )
        assertTrue(ScheduleTimeRules.isTaskMissed(passedReminderOnlyTask, now))
        assertTrue(ScheduleTimeRules.isTaskReminderMissed(passedReminderOnlyTask, now))

        // Completed task at 8:00 AM today -> NOT missed
        assertFalse(ScheduleTimeRules.isTaskMissed(passedMorningTask.copy(isCompleted = true), now))
        assertFalse(ScheduleTimeRules.isTaskReminderMissed(passedMorningTask.copy(isCompleted = true), now))

        // Unfinished task running right now (23:30..23:55 at 23:45) -> NOT missed yet
        val activeNowTask = TaskItem(
            id = 3L,
            date = today,
            task = "Night Review",
            startMinuteOfDay = 23 * 60 + 30,
            endMinuteOfDay = 23 * 60 + 55
        )
        assertFalse(ScheduleTimeRules.isTaskMissed(activeNowTask, now))

        // Unscheduled anytime task on today stays open; past date becomes Missed
        val anytimeToday = TaskItem(id = 4L, date = today, task = "Anytime Today")
        assertFalse(ScheduleTimeRules.isTaskMissed(anytimeToday, now))
        assertTrue(ScheduleTimeRules.isTaskMissed(anytimeToday.copy(date = yesterday), now))

        // One-off 8:00 AM reminder today -> Missed at 23:45; tomorrow -> NOT missed; completed -> NOT missed
        val oneOffTodayMorning = StudyReminderItem(
            id = 10L,
            title = "8 AM Reminder",
            hour = 8,
            minute = 0,
            daysOfWeek = emptyList(),
            oneOffDate = today,
            isEnabled = true
        )
        assertTrue(ScheduleTimeRules.isReminderMissed(oneOffTodayMorning, now = now))
        assertFalse(ScheduleTimeRules.isReminderMissed(oneOffTodayMorning.copy(isCompleted = true), now = now))
        assertFalse(ScheduleTimeRules.isReminderMissed(oneOffTodayMorning.copy(oneOffDate = tomorrow), now = now))

        // Recurring weekday reminder including Wednesday (2026-12-02) at 8:00 AM -> Missed today
        val wednesday = today.dayOfWeek.value // 3
        val recurringTodayMorning = StudyReminderItem(
            id = 11L,
            title = "Weekday Drill",
            hour = 8,
            minute = 0,
            daysOfWeek = listOf(wednesday),
            isEnabled = true
        )
        assertTrue(ScheduleTimeRules.isReminderMissed(recurringTodayMorning, now = now, referenceDate = today))
        assertFalse(ScheduleTimeRules.isReminderMissed(recurringTodayMorning.copy(isEnabled = false), now = now, referenceDate = today))
    }
}
