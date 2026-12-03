package com.drnitz.youcan

import android.content.SharedPreferences
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.voice.VoiceCommandHandler
import com.drnitz.youcan.widget.QuoteSourceMode
import com.drnitz.youcan.widget.WidgetHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetLogicTest {

    @Test
    fun `countdown crossing midnight in 11 hours displays exact hours remaining`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 11, 26)
        // Today at 22:00 vs Tomorrow at 09:00 (11 hours remaining)
        val nowMillis = LocalDateTime.of(2026, 11, 26, 22, 0).atZone(zone).toInstant().toEpochMilli()
        val tomorrow9AmMillis = LocalDateTime.of(2026, 11, 27, 9, 0)
            .atZone(zone).toInstant().toEpochMilli()

        val days = WidgetHelpers.calculateCalendarDaysRemaining(tomorrow9AmMillis, today, zone)
        assertEquals(1L, days)
        assertEquals("11h 0m", WidgetHelpers.formatCountdownBadge(tomorrow9AmMillis, today, zone, nowMillis))
    }

    @Test
    fun `countdown same day shows hours and minutes and omits trailing separator when subject is blank`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 11, 26)
        val nowMillis = LocalDateTime.of(2026, 11, 26, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val targetMillis = LocalDateTime.of(2026, 11, 26, 16, 30).atZone(zone).toInstant().toEpochMilli()

        val entity = ExamCountdownEntity(
            id = 1,
            title = "Quiz",
            subject = "",
            targetEpochMillis = targetMillis,
            createdAtEpochMillis = nowMillis - 86_400_000L
        )

        assertEquals("6h 30m", WidgetHelpers.formatCountdownBadge(targetMillis, today, zone, nowMillis))
        val subtitle = WidgetHelpers.formatCountdownSubtitle(entity, nowMillis, today, zone)
        assertEquals("TODAY", subtitle)
    }

    @Test
    fun `countdown subtitle includes days and hours accurately`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 11, 26)
        val nowMillis = LocalDateTime.of(2026, 11, 26, 12, 30).atZone(zone).toInstant().toEpochMilli()
        val targetMillis = LocalDateTime.of(2026, 11, 30, 9, 0).atZone(zone).toInstant().toEpochMilli()

        val entity = ExamCountdownEntity(
            id = 2,
            title = "Final Exam",
            subject = "Physics",
            targetEpochMillis = targetMillis,
            createdAtEpochMillis = nowMillis
        )

        // 3 days, 20 hours remaining -> "3d 20h"
        assertEquals("3d 20h", WidgetHelpers.formatCountdownBadge(targetMillis, today, zone, nowMillis))
        assertEquals("Nov 30 • Physics", WidgetHelpers.formatCountdownSubtitle(entity, nowMillis, today, zone))
    }

    @Test
    fun `tasks prioritization puts pending tasks before completed tasks`() {
        val tasks = listOf(
            DailyPlanEntity(id = 1, dateEpochDay = 100, task = "Completed A", isCompleted = true),
            DailyPlanEntity(id = 2, dateEpochDay = 100, task = "Pending B", isCompleted = false),
            DailyPlanEntity(id = 3, dateEpochDay = 100, task = "Completed C", isCompleted = true),
            DailyPlanEntity(id = 4, dateEpochDay = 100, task = "Pending D", isCompleted = false)
        )

        val prioritized = WidgetHelpers.prioritizeTasksForWidget(tasks)
        assertEquals(listOf("Pending B", "Pending D", "Completed A", "Completed C"), prioritized.map { it.task })
    }

    @Test
    fun `reminders prioritization puts enabled reminders first`() {
        val reminders = listOf(
            StudyReminderEntity(id = 1, title = "Off Evening", hour = 20, minute = 0, daysOfWeek = "1,2", isEnabled = false),
            StudyReminderEntity(id = 2, title = "On Noon", hour = 12, minute = 0, daysOfWeek = "1,2", isEnabled = true),
            StudyReminderEntity(id = 3, title = "On Morning", hour = 7, minute = 30, daysOfWeek = "1,2", isEnabled = true)
        )

        val prioritized = WidgetHelpers.prioritizeRemindersForWidget(reminders)
        assertEquals(listOf("On Morning", "On Noon", "Off Evening"), prioritized.map { it.title })
    }

    @Test
    fun `deep links route reminder tab and quick-add dialogs accurately`() {
        assertTrue(VoiceCommandHandler.parseUri("youcan://reminders") is VoiceCommandHandler.VoiceAction.OpenReminders)
        assertTrue(VoiceCommandHandler.parseUri("youcan://reminders/add") is VoiceCommandHandler.VoiceAction.AddReminder)
        assertTrue(VoiceCommandHandler.parseUri("youcan://tasks") is VoiceCommandHandler.VoiceAction.OpenTasks)
        assertTrue(VoiceCommandHandler.parseUri("youcan://tasks/add") is VoiceCommandHandler.VoiceAction.AddTask)
        assertTrue(VoiceCommandHandler.parseUri("youcan://countdowns/add") is VoiceCommandHandler.VoiceAction.AddCountdown)
    }

    @Test
    fun `quote index resolution isolates invalid negative appWidgetId and respects valid id`() {
        val mapSp = InMemorySharedPrefs(
            mapOf(
                "quote_index_-1" to 99,
                "quote_index_12" to 4,
                "quote_index_glance_12" to 7
            )
        )
        assertEquals(4, WidgetHelpers.resolveQuoteIndex(mapSp, 12, "glance_12", totalQuotes = 20))
        assertEquals(7, WidgetHelpers.resolveQuoteIndex(mapSp, -1, "glance_12", totalQuotes = 20))
    }

    @Test
    fun `quote pool filters by category and prepends active mantras`() {
        val mantras = listOf(
            UserMantraEntity(id = 1, text = "Stay steady", isActive = true)
        )
        val pool = WidgetHelpers.buildQuotePool(QuoteCategory.CALMING, mantras)
        val baseCalming = QuoteProvider.getQuotesForCategory(QuoteCategory.CALMING)
        assertEquals(baseCalming.size + 1, pool.size)
        assertEquals("Stay steady", pool.first().text)
        assertEquals("Personal Mantra", pool.first().author)
    }

    @Test
    fun `synced quote index matches category and day and resets when category or day changes`() {
        val today = LocalDate.of(2026, 11, 26)
        val mapSp = InMemorySharedPrefs(
            mapOf(
                "quote_sync_epoch_day" to today.toEpochDay(),
                "quote_sync_category" to QuoteCategory.GENERAL.id,
                "quote_sync_index" to 5
            )
        )
        assertEquals(5, WidgetHelpers.resolveSyncedQuoteIndex(mapSp, QuoteCategory.GENERAL, 20, today))
        val differentCatFallback = WidgetHelpers.resolveDefaultQuoteIndex(20, today)
        assertEquals(differentCatFallback, WidgetHelpers.resolveSyncedQuoteIndex(mapSp, QuoteCategory.MEDICAL, 20, today))
        val nextDay = today.plusDays(1)
        assertEquals(
            WidgetHelpers.resolveDefaultQuoteIndex(20, nextDay),
            WidgetHelpers.resolveSyncedQuoteIndex(mapSp, QuoteCategory.GENERAL, 20, nextDay)
        )
    }

    @Test
    fun `weekly day minutes aggregates sessions monday through sunday cleanly`() {
        val zone = ZoneId.of("UTC")
        // Thursday Dec 3, 2026 -> Monday is Nov 30
        val thursday = LocalDate.of(2026, 12, 3)
        val monStart = LocalDate.of(2026, 11, 30).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val thuStart = thursday.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val lastWeekStart = LocalDate.of(2026, 11, 29).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

        val sessions = listOf(
            com.drnitz.youcan.data.local.entity.FocusSessionEntity(
                startTime = monStart,
                endTime = monStart + 1800_000L,
                durationSeconds = 1800,
                subject = "Study",
                isCompleted = true
            ),
            com.drnitz.youcan.data.local.entity.FocusSessionEntity(
                startTime = thuStart,
                endTime = thuStart + 2700_000L,
                durationSeconds = 2700,
                subject = "Study",
                isCompleted = true
            ),
            com.drnitz.youcan.data.local.entity.FocusSessionEntity(
                startTime = lastWeekStart,
                endTime = lastWeekStart + 3600_000L,
                durationSeconds = 3600,
                subject = "Study",
                isCompleted = true
            )
        )

        val buckets = WidgetHelpers.computeWeeklyDayMinutes(sessions, thursday, zone)
        assertEquals(listOf(30, 0, 0, 45, 0, 0, 0), buckets)
    }

    @Test
    fun `quote pool supports favorites only and falls back when favorites empty`() {
        val favorites = listOf(
            FavoriteQuoteEntity(id = 1, quoteText = "Do the work.", author = "Marcus", category = "MEDICAL"),
            FavoriteQuoteEntity(id = 2, quoteText = "Keep breathing.", author = "Seneca", category = "CALMING")
        )
        val favOnlyPool = WidgetHelpers.buildQuotePool(
            category = QuoteCategory.GENERAL,
            activeMantras = listOf(UserMantraEntity(id = 1, text = "My custom quote", isActive = true)),
            favoriteQuotes = favorites,
            sourceMode = QuoteSourceMode.FAVORITES_ONLY
        )
        assertEquals(2, favOnlyPool.size)
        assertEquals("Do the work.", favOnlyPool[0].text)
        assertEquals(QuoteCategory.MEDICAL, favOnlyPool[0].category)

        val emptyFavFallback = WidgetHelpers.buildQuotePool(
            category = QuoteCategory.GENERAL,
            activeMantras = emptyList(),
            favoriteQuotes = emptyList(),
            sourceMode = QuoteSourceMode.FAVORITES_ONLY
        )
        assertEquals(QuoteProvider.getQuotesForCategory(QuoteCategory.GENERAL).size, emptyFavFallback.size)
    }

    @Test
    fun `quote pool supports multiple custom quotes only and falls back when none active`() {
        val mantras = listOf(
            UserMantraEntity(id = 1, text = "First custom focus line", isActive = true),
            UserMantraEntity(id = 2, text = "Second custom focus line", isActive = true)
        )
        val customOnly = WidgetHelpers.buildQuotePool(
            category = QuoteCategory.GENERAL,
            activeMantras = mantras,
            sourceMode = QuoteSourceMode.CUSTOM_ONLY
        )
        assertEquals(2, customOnly.size)
        assertEquals("First custom focus line", customOnly[0].text)
        assertEquals("Second custom focus line", customOnly[1].text)

        val emptyCustomFallback = WidgetHelpers.buildQuotePool(
            category = QuoteCategory.CALMING,
            activeMantras = emptyList(),
            sourceMode = QuoteSourceMode.CUSTOM_ONLY
        )
        assertEquals(QuoteProvider.getQuotesForCategory(QuoteCategory.CALMING).size, emptyCustomFallback.size)
    }

    @Test
    fun `parseBulkCustomQuotes parses multi-line numbered and bulleted entries cleanly`() {
        val raw = """
            1. Focus on the next single question.
            - Breathe before opening the paper.
            
            * Trust your spaced repetition.
            Focus on the next single question.
            4) Rest is part of retention.
        """.trimIndent()
        val parsed = WidgetHelpers.parseBulkCustomQuotes(raw)
        assertEquals(
            listOf(
                "Focus on the next single question.",
                "Breathe before opening the paper.",
                "Trust your spaced repetition.",
                "Rest is part of retention."
            ),
            parsed
        )
    }

    @Test
    fun `resolveQuoteSourceMode parses saved preferences with safe ALL default`() {
        assertEquals(
            QuoteSourceMode.FAVORITES_ONLY,
            WidgetHelpers.resolveQuoteSourceMode(InMemorySharedPrefs(mapOf("quote_source_mode" to "FAVORITES_ONLY")))
        )
        assertEquals(
            QuoteSourceMode.CUSTOM_ONLY,
            WidgetHelpers.resolveQuoteSourceMode(InMemorySharedPrefs(mapOf("quote_source_mode" to "CUSTOM_ONLY")))
        )
        assertEquals(
            QuoteSourceMode.ALL,
            WidgetHelpers.resolveQuoteSourceMode(InMemorySharedPrefs(mapOf("quote_source_mode" to "UNKNOWN")))
        )
        assertEquals(
            QuoteSourceMode.ALL,
            WidgetHelpers.resolveQuoteSourceMode(InMemorySharedPrefs(emptyMap()))
        )
    }

    @Test
    fun `computeCountdownMetrics matches real countdown days and updates as time advances`() {
        val zone = ZoneId.of("UTC")
        val day1Now = LocalDate.of(2026, 12, 1).atTime(6, 0).atZone(zone).toInstant().toEpochMilli()
        val target = LocalDate.of(2026, 12, 13).atTime(0, 0).atZone(zone).toInstant().toEpochMilli()
        val countdown = com.drnitz.youcan.data.local.entity.ExamCountdownEntity(
            id = 1,
            title = "USMLE Step 1",
            subject = "Medicine",
            targetEpochMillis = target,
            createdAtEpochMillis = day1Now - 10L * 86_400_000L,
            startEpochMillis = day1Now - 5L * 86_400_000L
        )

        val m1 = WidgetHelpers.computeCountdownMetrics(
            countdown = countdown,
            nowMillis = day1Now,
            today = LocalDate.of(2026, 12, 1),
            zoneId = zone
        )
        val real1 = com.drnitz.youcan.domain.model.CountdownTimeCalculator.calculate(target, day1Now, zone)
        assertEquals(real1.totalSeconds / 86400L, m1.daysLeft)
        assertEquals("11", m1.bigValueText)
        assertEquals("DAYS", m1.unitLabel)
        assertEquals("11d", m1.concentricTopText)
        assertEquals("DEC 13", m1.headerDateText)

        // Advance 24 hours -> daysLeft decrements cleanly to 10
        val day2Now = day1Now + 86_400_000L
        val m2 = WidgetHelpers.computeCountdownMetrics(
            countdown = countdown,
            nowMillis = day2Now,
            today = LocalDate.of(2026, 12, 2),
            zoneId = zone
        )
        val real2 = com.drnitz.youcan.domain.model.CountdownTimeCalculator.calculate(target, day2Now, zone)
        assertEquals(real2.totalSeconds / 86400L, m2.daysLeft)
        assertEquals("10", m2.bigValueText)
        assertTrue(m2.progress > m1.progress)
    }

    private class InMemorySharedPrefs(private val data: Map<String, Any>) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }
}
