package com.drnitz.youcan

import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CountdownModelTest {

    @Test
    fun futureCountdownIsNotExpired() {
        val item = CountdownItem(
            id = 1,
            title = "Final Exam",
            targetEpochMillis = System.currentTimeMillis() + 86400_000L
        )
        assertFalse(item.isExpired)
    }

    @Test
    fun pastCountdownIsExpired() {
        val item = CountdownItem(
            id = 2,
            title = "Past Quiz",
            targetEpochMillis = System.currentTimeMillis() - 1000L
        )
        assertTrue(item.isExpired)
    }

    @Test
    fun countdownItem_defaultOffsetsInclude24hAnd1h() {
        val item = CountdownItem(
            id = 3,
            title = "Physics Midterm",
            targetEpochMillis = System.currentTimeMillis() + 86400_000L
        )
        assertTrue(item.reminderOffsetsMinutes.contains(1440)) // 24 hours
        assertTrue(item.reminderOffsetsMinutes.contains(60))   // 1 hour
    }

    @Test
    fun countdownItem_customOffsets_arePreserved() {
        val item = CountdownItem(
            id = 4,
            title = "Board Exam",
            targetEpochMillis = System.currentTimeMillis() + (7L * 86400_000L),
            reminderOffsetsMinutes = listOf(10080, 4320, 1440, 120)
        )
        assertTrue(item.reminderOffsetsMinutes.contains(10080)) // 7 days
        assertTrue(item.reminderOffsetsMinutes.contains(4320))  // 3 days
        assertTrue(item.reminderOffsetsMinutes.contains(120))   // 2 hours
    }

    @Test
    fun countdownTimeCalculator_computesMonthsDaysHoursCorrectly() {
        val zone = ZoneId.of("UTC")
        val now = LocalDateTime.of(2026, 11, 17, 10, 0, 0)
        val target = LocalDateTime.of(2027, 2, 27, 14, 30, 15)

        val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
        val targetMillis = target.atZone(zone).toInstant().toEpochMilli()

        val remaining = CountdownTimeCalculator.calculate(
            targetEpochMillis = targetMillis,
            currentEpochMillis = nowMillis,
            zoneId = zone
        )

        assertFalse(remaining.isPast)
        assertEquals(3L, remaining.months) // Nov 17 to Feb 17 = 3 months
        assertEquals(10L, remaining.days)   // Feb 17 to Feb 27 = 10 days
        assertEquals(4L, remaining.hours)  // 10:00 to 14:00 = 4 hours
        assertEquals(30L, remaining.minutes)
        assertEquals(15L, remaining.seconds)
        assertEquals("3mo 10d left", remaining.toCompactString())
    }

    @Test
    fun countdownTimeCalculator_pastTargetReturnsExpired() {
        val remaining = CountdownTimeCalculator.calculate(
            targetEpochMillis = 1000L,
            currentEpochMillis = 2000L
        )
        assertTrue(remaining.isPast)
        assertEquals("Passed", remaining.toCompactString())
    }
}
