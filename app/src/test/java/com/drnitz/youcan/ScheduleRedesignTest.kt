package com.drnitz.youcan

import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleRedesignTest {

    @Test
    fun fractionalCompletionMatchesDoneAndTotalSubtasks() {
        val twoTaskHalf = TaskItem(
            id = 1L,
            task = "Morning Block",
            subtasks = listOf(
                SubTask(id = "a", title = "Part A", isCompleted = true, durationMinutes = 30),
                SubTask(id = "b", title = "Part B", isCompleted = false, durationMinutes = 30)
            )
        )
        assertEquals(0.5f, twoTaskHalf.completionFraction, 0.001f)
        assertEquals(50, twoTaskHalf.completionPercent)
        assertFalse(twoTaskHalf.isEffectivelyDone)

        val fourTaskThreeDone = TaskItem(
            id = 2L,
            task = "Deep Sprint",
            subtasks = listOf(
                SubTask(id = "1", title = "One", isCompleted = true),
                SubTask(id = "2", title = "Two", isCompleted = true),
                SubTask(id = "3", title = "Three", isCompleted = true),
                SubTask(id = "4", title = "Four", isCompleted = false)
            )
        )
        assertEquals(0.75f, fourTaskThreeDone.completionFraction, 0.001f)
        assertEquals(75, fourTaskThreeDone.completionPercent)
        assertFalse(fourTaskThreeDone.isEffectivelyDone)

        val standalonePending = TaskItem(id = 3L, task = "Gym Session", isCompleted = false)
        assertEquals(0f, standalonePending.completionFraction, 0.001f)
        val standaloneDone = standalonePending.copy(isCompleted = true)
        assertEquals(1f, standaloneDone.completionFraction, 0.001f)
        assertTrue(standaloneDone.isEffectivelyDone)
    }

    @Test
    fun movingSingleTaskStrikesTodayMarksDoneIfOthersCompleteAndMergesIntoSameTomorrowSchedule() {
        val today = LocalDate.of(2026, 11, 26)
        val tomorrow = today.plusDays(1)
        val sourceSchedule = TaskItem(
            id = 10L,
            date = today,
            task = "Morning Block",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 10 * 60,
            seriesKey = "series-morning",
            subtasks = listOf(
                SubTask(id = "t1", title = "Section A", isCompleted = true, durationMinutes = 30),
                SubTask(id = "t2", title = "Section B", isCompleted = false, durationMinutes = 30),
                SubTask(id = "t3", title = "Section C", isCompleted = false, durationMinutes = 20)
            )
        )

        // Move t2 -> tomorrow (creates matching schedule on tomorrow)
        val firstMove = PlanRepository.planSingleSubtaskMove(
            sourceSchedule = sourceSchedule,
            subTaskId = "t2",
            targetDate = tomorrow,
            existingTargetSchedules = emptyList()
        )
        assertNotNull(firstMove)
        val afterFirstSource = firstMove!!.updatedSource
        assertEquals(3, afterFirstSource.subtasks.size) // Not removed from today
        assertEquals(tomorrow.toEpochDay(), afterFirstSource.subtasks[1].movedToDateEpochDay)
        assertFalse(afterFirstSource.isCompleted) // t3 is still pending today
        assertNotNull(firstMove.newTargetToInsert)

        // Move t3 -> tomorrow (must merge into the SAME tomorrow schedule, no duplicate schedule!)
        val secondMove = PlanRepository.planSingleSubtaskMove(
            sourceSchedule = afterFirstSource,
            subTaskId = "t3",
            targetDate = tomorrow,
            existingTargetSchedules = listOf(firstMove.newTargetToInsert!!)
        )
        assertNotNull(secondMove)
        assertTrue(secondMove!!.updatedSource.isCompleted) // t1 done + t2 moved + t3 moved -> Today fully resolved!
        assertEquals(100, secondMove.updatedSource.completionPercent)
        assertNull(secondMove.newTargetToInsert)
        assertNotNull(secondMove.updatedExistingTarget)
        assertEquals(2, secondMove.updatedExistingTarget!!.subtasks.size)
        assertEquals(listOf("Section B", "Section C"), secondMove.updatedExistingTarget.subtasks.map { it.title })
    }

    @Test
    fun serializeAndParseSubtasksPreserveDurationAndMovedDateAcrossPastAndFutureDates() {
        val movedDate = LocalDate.of(2027, 1, 15)
        val originDate = LocalDate.of(2026, 12, 1)
        val subs = listOf(
            SubTask(id = "s1", title = "Reading", isCompleted = false, durationMinutes = 30, movedToDateEpochDay = movedDate.toEpochDay(), movedFromDateEpochDay = originDate.toEpochDay()),
            SubTask(id = "s2", title = "Notes", isCompleted = true, durationMinutes = 15, movedToDateEpochDay = null)
        )
        val json = PlanRepository.serializeSubtasks(subs)
        val parsed = PlanRepository.parseSubtasks(json)
        assertEquals(2, parsed.size)
        assertEquals(30, parsed[0].durationMinutes)
        assertEquals(movedDate.toEpochDay(), parsed[0].movedToDateEpochDay)
        assertEquals(originDate.toEpochDay(), parsed[0].movedFromDateEpochDay)
        assertTrue(parsed[0].isResolved)
        assertEquals(15, parsed[1].durationMinutes)
        assertNull(parsed[1].movedToDateEpochDay)
        assertTrue(parsed[1].isCompleted)
    }
}
