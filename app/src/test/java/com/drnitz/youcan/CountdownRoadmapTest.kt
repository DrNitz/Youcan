package com.drnitz.youcan

import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import com.drnitz.youcan.domain.model.CountdownRoadmapEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CountdownRoadmapTest {

    private val zone = ZoneId.of("UTC")
    private val startDay = LocalDate.of(2026, 11, 1)
    private val startMillis = startDay.atStartOfDay(zone).toInstant().toEpochMilli()
    private val targetMillis = startDay.plusDays(13).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

    private val samplePhases = listOf(
        CountdownPhaseItem(orderIndex = 0, title = "Anatomy", durationDays = 7),
        CountdownPhaseItem(orderIndex = 1, title = "Physiology", durationDays = 2),
        CountdownPhaseItem(orderIndex = 2, title = "Pathology", durationDays = 4)
    )

    @Test
    fun `resolveActivePhase maps multi-phase day offsets cleanly`() {
        assertNull(CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, emptyList(), startDay, zone))

        val day1 = CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, samplePhases, startDay, zone)
        assertNotNull(day1)
        assertEquals("Anatomy", day1!!.phase.title)
        assertEquals(1, day1.dayInPhase)

        val day7 = CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, samplePhases, startDay.plusDays(6), zone)
        assertEquals("Anatomy", day7!!.phase.title)
        assertEquals(7, day7.dayInPhase)

        val day8 = CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, samplePhases, startDay.plusDays(7), zone)
        assertEquals("Physiology", day8!!.phase.title)
        assertEquals(1, day8.dayInPhase)

        val day10 = CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, samplePhases, startDay.plusDays(9), zone)
        assertEquals("Pathology", day10!!.phase.title)
        assertEquals(1, day10.dayInPhase)
    }

    @Test
    fun `strict Option A credits sessions matching active phase and ignores unrelated subjects`() {
        val countdown = CountdownItem(
            id = 1L,
            title = "Medical Boards",
            targetEpochMillis = targetMillis,
            subject = "Medicine",
            createdAtEpochMillis = startMillis,
            dailyTargetMinutes = 240,
            startEpochMillis = startMillis,
            phases = samplePhases
        )

        val day2 = startDay.plusDays(1) // Active phase: Anatomy
        val activeDay2 = CountdownRoadmapEngine.resolveActivePhase(startMillis, targetMillis, samplePhases, day2, zone)

        val day2Start = LocalDateTime.of(2026, 11, 2, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(
            FocusSessionEntity(startTime = day2Start, endTime = day2Start + 3600_000L, durationSeconds = 7200, subject = "anatomy"),
            FocusSessionEntity(startTime = day2Start, endTime = day2Start + 1800_000L, durationSeconds = 3600, subject = "Physiology"),
            FocusSessionEntity(startTime = day2Start, endTime = day2Start + 1800_000L, durationSeconds = 1800, subject = "Coding")
        )

        val mins = CountdownRoadmapEngine.calculateFocusedMinutesForDate(countdown, activeDay2, sessions, day2, zone)
        assertEquals(120, mins)
    }

    @Test
    fun `rebalancePhases preserves minimum 1 day per phase and sums exactly to window`() {
        val rebalanced = CountdownRoadmapEngine.rebalancePhases(samplePhases, totalAvailableDays = 26)
        assertEquals(3, rebalanced.size)
        assertEquals(26, rebalanced.sumOf { it.durationDays })
        assertEquals(listOf(14, 4, 8), rebalanced.map { it.durationDays })
    }

    @Test
    fun `calculateTotalFocusedMinutes tracks sessions across phases inside window`() {
        val countdown = CountdownItem(
            id = 2L,
            title = "Marathon Prep",
            targetEpochMillis = targetMillis,
            createdAtEpochMillis = startMillis,
            dailyTargetMinutes = 90,
            startEpochMillis = startMillis,
            phases = listOf(
                CountdownPhaseItem(orderIndex = 0, title = "Endurance", durationDays = 7),
                CountdownPhaseItem(orderIndex = 1, title = "Taper", durationDays = 6)
            )
        )
        val inWindow1 = LocalDateTime.of(2026, 11, 3, 7, 0).atZone(zone).toInstant().toEpochMilli()
        val inWindow2 = LocalDateTime.of(2026, 11, 10, 7, 0).atZone(zone).toInstant().toEpochMilli()
        val outOfWindow = LocalDateTime.of(2026, 10, 20, 7, 0).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(
            FocusSessionEntity(startTime = inWindow1, endTime = inWindow1 + 3600_000L, durationSeconds = 3600, subject = "Endurance"),
            FocusSessionEntity(startTime = inWindow2, endTime = inWindow2 + 1800_000L, durationSeconds = 1800, subject = "Taper"),
            FocusSessionEntity(startTime = inWindow2, endTime = inWindow2 + 1800_000L, durationSeconds = 3600, subject = "Unrelated"),
            FocusSessionEntity(startTime = outOfWindow, endTime = outOfWindow + 3600_000L, durationSeconds = 3600, subject = "Endurance")
        )
        assertEquals(90, CountdownRoadmapEngine.calculateTotalFocusedMinutes(countdown, sessions, zone))
    }

    @Test
    fun `formatDurationShort formats minutes cleanly`() {
        assertEquals("0m", CountdownRoadmapEngine.formatDurationShort(0))
        assertEquals("45m", CountdownRoadmapEngine.formatDurationShort(45))
        assertEquals("4h", CountdownRoadmapEngine.formatDurationShort(240))
        assertEquals("2h 15m", CountdownRoadmapEngine.formatDurationShort(135))
    }
}
