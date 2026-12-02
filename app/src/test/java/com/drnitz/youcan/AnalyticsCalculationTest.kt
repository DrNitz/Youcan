package com.drnitz.youcan

import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.ui.analytics.formatBreakDuration
import com.drnitz.youcan.ui.analytics.summarizeBreakPasses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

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

    @Test
    fun breakPassSummary_aggregatesCountsDurationsAndApps() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 12, 3)
        val todayNoon = today.atTime(12, 0).toInstant(zone).toEpochMilli()
        val yesterdayNoon = today.minusDays(1).atTime(12, 0).toInstant(zone).toEpochMilli()

        val passes = listOf(
            BreakPassEntity(
                id = 1L,
                packageName = "com.instagram.android",
                appName = "Instagram",
                startedAtMillis = todayNoon,
                endedAtMillis = todayNoon + 120_000L,
                grantedSeconds = 120,
                actualSeconds = 120
            ),
            BreakPassEntity(
                id = 2L,
                packageName = "com.instagram.android",
                appName = "Instagram",
                startedAtMillis = todayNoon + 600_000L,
                endedAtMillis = todayNoon + 690_000L,
                grantedSeconds = 300,
                actualSeconds = 90,
                endedEarly = true
            ),
            BreakPassEntity(
                id = 3L,
                packageName = "com.zhiliaoapp.musically",
                appName = "TikTok",
                startedAtMillis = yesterdayNoon,
                endedAtMillis = yesterdayNoon + 300_000L,
                grantedSeconds = 300,
                actualSeconds = 300
            )
        )

        val summary = summarizeBreakPasses(passes, today = today, zone = zone)
        assertEquals(2, summary.todayBreaksCount)
        assertEquals(210, summary.todayBreakSeconds)
        assertEquals(3, summary.totalBreaksCount)
        assertEquals(510, summary.totalBreakSeconds)
        assertEquals(170, summary.averageBreakSeconds)

        assertEquals(2, summary.appBreakdowns.size)
        // Sorted by totalSeconds desc -> TikTok (300s) then Instagram (210s)
        assertEquals("TikTok", summary.appBreakdowns[0].appName)
        assertEquals(1, summary.appBreakdowns[0].breakCount)
        assertEquals(300, summary.appBreakdowns[0].totalSeconds)
        assertEquals("Instagram", summary.appBreakdowns[1].appName)
        assertEquals(2, summary.appBreakdowns[1].breakCount)
        assertEquals(210, summary.appBreakdowns[1].totalSeconds)

        assertEquals("1m 30s", formatBreakDuration(90))
        assertEquals("5m", formatBreakDuration(300))
        assertEquals("1h 1m", formatBreakDuration(3660))
    }
}
