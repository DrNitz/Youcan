package com.drnitz.youcan

import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskAndQuoteTest {

    @Test
    fun taskReminderFormatted_correctForMorningAndAfternoon() {
        val morningTask = TaskItem(
            task = "Read pathology",
            hasReminder = true,
            reminderHour = 9,
            reminderMinute = 5
        )
        assertEquals("9:05 AM", morningTask.reminderFormatted)

        val afternoonTask = TaskItem(
            task = "Review anatomy",
            hasReminder = true,
            reminderHour = 14,
            reminderMinute = 30
        )
        assertEquals("2:30 PM", afternoonTask.reminderFormatted)

        val midnightTask = TaskItem(
            task = "Late review",
            hasReminder = true,
            reminderHour = 0,
            reminderMinute = 15
        )
        assertEquals("12:15 AM", midnightTask.reminderFormatted)

        val noonTask = TaskItem(
            task = "Noon session",
            hasReminder = true,
            reminderHour = 12,
            reminderMinute = 0
        )
        assertEquals("12:00 PM", noonTask.reminderFormatted)
    }

    @Test
    fun taskItem_priorityAndSubtasks_workCorrectly() {
        val sub1 = com.drnitz.youcan.domain.model.SubTask(title = "Read intro", isCompleted = true)
        val sub2 = com.drnitz.youcan.domain.model.SubTask(title = "Do practice problems", isCompleted = false)

        val task = TaskItem(
            task = "Calculus Problem Set",
            priority = com.drnitz.youcan.domain.model.TaskPriority.URGENT,
            estimatedMinutes = 45,
            subtasks = listOf(sub1, sub2)
        )

        assertEquals("Calculus Problem Set", task.task)
        assertEquals(com.drnitz.youcan.domain.model.TaskPriority.URGENT, task.priority)
        assertEquals(45, task.estimatedMinutes)
        assertEquals(2, task.subtasks.size)
        assertEquals(1, task.subtasks.count { it.isCompleted })

        assertEquals(com.drnitz.youcan.domain.model.TaskPriority.LOW, com.drnitz.youcan.domain.model.TaskPriority.fromString("LOW"))
        assertEquals(com.drnitz.youcan.domain.model.TaskPriority.HIGH, com.drnitz.youcan.domain.model.TaskPriority.fromString("high"))
        assertEquals(com.drnitz.youcan.domain.model.TaskPriority.MEDIUM, com.drnitz.youcan.domain.model.TaskPriority.fromString("unknown_val"))
    }

    @Test
    fun taskWithoutReminder_returnsNull() {
        val taskWithoutReminder = TaskItem(
            task = "Study physics",
            hasReminder = false,
            reminderHour = 9,
            reminderMinute = 0
        )
        assertNull(taskWithoutReminder.reminderFormatted)
    }

    @Test
    fun quoteProvider_returnsValidQuotesAndCyclesSafely() {
        assertTrue(QuoteProvider.quotes.isNotEmpty())

        val quote = QuoteProvider.getQuoteForDate(LocalDate.now())
        assertNotNull(quote.text)
        assertTrue(quote.text.isNotBlank())
        assertNotNull(quote.author)
        assertTrue(quote.author.isNotBlank())

        val q0 = QuoteProvider.getQuoteByIndex(0)
        val qNext = QuoteProvider.getQuoteByIndex(QuoteProvider.quotes.size)
        assertEquals(q0, qNext)

        val qNegative = QuoteProvider.getQuoteByIndex(-1)
        assertEquals(QuoteProvider.quotes.last(), qNegative)
    }

    @Test
    fun quoteProvider_allEightCategoriesHaveAtLeast100QuotesWithValidAuthors() {
        val allCategories = com.drnitz.youcan.domain.model.QuoteCategory.entries
        assertEquals(8, allCategories.size)

        var totalQuotes = 0

        for (category in allCategories) {
            val quotes = QuoteProvider.getQuotesForCategory(category)
            assertTrue("Category $category must have at least 100 quotes, found ${quotes.size}", quotes.size >= 100)
            totalQuotes += quotes.size

            for ((index, quote) in quotes.withIndex()) {
                assertTrue("Quote #$index in $category has blank text", quote.text.isNotBlank())
                assertTrue("Quote #$index in $category has blank author", quote.author.isNotBlank())
                assertTrue(
                    "Quote #$index in $category has placeholder author '${quote.author}'",
                    !quote.author.equals("Anonymous", ignoreCase = true) &&
                    !quote.author.equals("Unknown", ignoreCase = true)
                )
                assertEquals("Quote #$index in $category has mismatched category", category, quote.category)
            }

            // Verify safe cycling and date lookup for this category
            val quoteForToday = QuoteProvider.getQuoteForDate(LocalDate.now(), category)
            assertNotNull(quoteForToday)
            assertEquals(category, quoteForToday.category)

            val qStart = QuoteProvider.getQuoteByIndex(0, category)
            val qCycled = QuoteProvider.getQuoteByIndex(quotes.size, category)
            assertEquals(qStart, qCycled)

            val qNegativeCat = QuoteProvider.getQuoteByIndex(-1, category)
            assertEquals(quotes.last(), qNegativeCat)
        }

        assertTrue("Expected at least 800 total quotes across 8 categories, found $totalQuotes", totalQuotes >= 800)
        assertEquals(totalQuotes, QuoteProvider.quotes.size)
    }

    @Test
    fun quoteCategory_fromId_resolvesProperly() {
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.MEDICAL, com.drnitz.youcan.domain.model.QuoteCategory.fromId("medical"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.STUDENTS, com.drnitz.youcan.domain.model.QuoteCategory.fromId("students"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.MOTIVATIONAL, com.drnitz.youcan.domain.model.QuoteCategory.fromId("motivational"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.HAPPY, com.drnitz.youcan.domain.model.QuoteCategory.fromId("happy"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.CALMING, com.drnitz.youcan.domain.model.QuoteCategory.fromId("calming"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.ENGINEERING, com.drnitz.youcan.domain.model.QuoteCategory.fromId("engineering"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.COMPUTER_SCIENCE, com.drnitz.youcan.domain.model.QuoteCategory.fromId("computer_science"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.GENERAL, com.drnitz.youcan.domain.model.QuoteCategory.fromId("general"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.GENERAL, com.drnitz.youcan.domain.model.QuoteCategory.fromId("unknown_xyz"))
        assertEquals(com.drnitz.youcan.domain.model.QuoteCategory.GENERAL, com.drnitz.youcan.domain.model.QuoteCategory.fromId(null))
    }

    @Test
    fun appDestination_timerRenamedToFocus() {
        assertEquals("Focus", AppDestination.TIMER.title)
        assertEquals("AppIcons.Timer", AppDestination.TIMER.icon.name)
    }

    @Test
    fun floatingOverlayService_initialRunningStateIsFalse() {
        org.junit.Assert.assertFalse(com.drnitz.youcan.service.overlay.FloatingOverlayService.isRunning())
        org.junit.Assert.assertFalse(com.drnitz.youcan.service.overlay.FloatingOverlayService.isServiceRunning.value)
    }

    @Test
    fun hourlyUsageStat_andEntities_instantiateProperly() {
        val stat = com.drnitz.youcan.domain.model.HourlyUsageStat(
            hour = 14,
            focusMinutes = 45,
            distractingMinutes = 10
        )
        assertEquals(14, stat.hour)
        assertEquals(45, stat.focusMinutes)
        assertEquals(10, stat.distractingMinutes)

        val favQuote = com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity(
            quoteText = "Stay hungry, stay foolish.",
            author = "Steve Jobs",
            category = "COMPUTER_SCIENCE"
        )
        assertEquals("Stay hungry, stay foolish.", favQuote.quoteText)
        assertEquals("Steve Jobs", favQuote.author)

        val mantra = com.drnitz.youcan.data.local.entity.UserMantraEntity(
            text = "Master your focus, master your destiny.",
            isActive = true
        )
        assertEquals("Master your focus, master your destiny.", mantra.text)
        assertTrue(mantra.isActive)
    }
}
