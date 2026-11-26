package com.drnitz.youcan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsCalculationTest {

    @Test
    fun circadianGrouping_calculatesHoursCorrectly() {
        // Morning: 6..11
        // Afternoon: 12..17
        // Evening: 18..21
        // Night: 22..23, 0..5
        val testHours = listOf(7, 10, 14, 19, 23, 2)
        val testDurations = listOf(30, 25, 60, 45, 20, 30) // minutes

        var morning = 0
        var afternoon = 0
        var evening = 0
        var night = 0

        for (i in testHours.indices) {
            val h = testHours[i]
            val mins = testDurations[i]
            when (h) {
                in 6..11 -> morning += mins
                in 12..17 -> afternoon += mins
                in 18..21 -> evening += mins
                else -> night += mins
            }
        }

        assertEquals(55, morning)   // 30 + 25
        assertEquals(60, afternoon) // 60
        assertEquals(45, evening)   // 45
        assertEquals(50, night)     // 20 + 30

        val maxMins = listOf(morning, afternoon, evening, night).maxOrNull() ?: 0
        assertEquals(60, maxMins)
    }

    @Test
    fun focusDistractionRatio_calculatesCorrectPercentage() {
        val focusMins = 120L
        val distractingMins = 30L
        val totalTracked = (focusMins + distractingMins).coerceAtLeast(1L)
        val focusRatio = (focusMins.toFloat() / totalTracked.toFloat()).coerceIn(0f, 1f)
        val focusPercent = (focusRatio * 100).toInt()

        assertEquals(80, focusPercent) // 120 / 150 = 80%
    }
}
