package com.drnitz.youcan

import com.drnitz.youcan.core.ai.AgendaSnapshotFormatter
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.domain.model.DailyAgendaSnapshot
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AgendaSnapshotFormatterTest {

    private val testDate = LocalDate.of(2026, 11, 25)
    private val morning = LocalTime.of(9, 30)

    @Test
    fun testEmptyDay() {
        val snapshot = DailyAgendaSnapshot(
            date = testDate,
            pendingTasks = emptyList(),
            completedTasks = emptyList(),
            activeReminders = emptyList(),
            nearestCountdown = null,
            allCountdowns = emptyList(),
            currentStreak = 0,
            todayFocusMinutes = 0
        )

        val spoken = AgendaSnapshotFormatter.toSpokenSummary(snapshot, morning)
        assertTrue(spoken.contains("Good morning!"))
        assertTrue(spoken.contains("You have no tasks scheduled for today."))

        val markdown = AgendaSnapshotFormatter.toStructuredMarkdown(snapshot)
        assertTrue(markdown.contains("Tasks: 0 pending, 0 completed"))
    }

    @Test
    fun testBusyDayWithHighPriorityTask() {
        val pending = listOf(
            DailyPlanEntity(id = 1, dateEpochDay = testDate.toEpochDay(), task = "Anatomy Revision", priority = "HIGH"),
            DailyPlanEntity(id = 2, dateEpochDay = testDate.toEpochDay(), task = "Physics Problem Set", priority = "MEDIUM")
        )
        val completed = listOf(
            DailyPlanEntity(id = 3, dateEpochDay = testDate.toEpochDay(), task = "Morning Jog", isCompleted = true)
        )
        val reminders = listOf(
            StudyReminderEntity(id = 1, title = "Library Study", hour = 14, minute = 0)
        )
        val targetMillis = testDate.plusDays(78).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val countdown = ExamCountdownEntity(id = 1, title = "Finals", targetEpochMillis = targetMillis)

        val snapshot = DailyAgendaSnapshot(
            date = testDate,
            pendingTasks = pending,
            completedTasks = completed,
            activeReminders = reminders,
            nearestCountdown = countdown,
            allCountdowns = listOf(countdown),
            currentStreak = 5,
            todayFocusMinutes = 45
        )

        val spoken = AgendaSnapshotFormatter.toSpokenSummary(snapshot, morning)
        assertTrue(spoken.contains("Good morning!"))
        assertTrue(spoken.contains("2 pending tasks"))
        assertTrue(spoken.contains("notably Anatomy Revision, which is high priority"))
        assertTrue(spoken.contains("finished 1 tasks so far"))
        assertTrue(spoken.contains("Library Study"))
        assertTrue(spoken.contains("Finals, is in 78 days"))
        assertTrue(spoken.contains("45 minutes of focus today"))
        assertTrue(spoken.contains("5-day streak"))
    }

    @Test
    fun testSingleCountdownReadout() {
        val targetMillis = testDate.plusDays(10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val countdown = ExamCountdownEntity(id = 1, title = "Finals", targetEpochMillis = targetMillis)

        val spoken = AgendaSnapshotFormatter.toSpokenCountdown(countdown)
        assertTrue(spoken.contains("Finals"))
        assertTrue(spoken.contains("days left until Finals"))

        val notFoundSpecific = AgendaSnapshotFormatter.toSpokenCountdown(null, "Chemistry")
        assertTrue(notFoundSpecific.contains("Chemistry"))
    }
}
