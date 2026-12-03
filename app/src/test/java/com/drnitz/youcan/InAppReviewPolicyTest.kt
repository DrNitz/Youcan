package com.drnitz.youcan

import com.drnitz.youcan.core.util.InAppReviewHelper
import com.drnitz.youcan.data.preferences.UserPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppReviewPolicyTest {

    private val dayMillis = 86_400_000L

    @Test
    fun `requires at least 1 day and 1 completed session`() {
        val now = 10_000_000_000L
        val prefsLessThan1Day = UserPreferences(
            reviewFirstSeenMillis = now - (dayMillis - 60_000L)
        )
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(prefsLessThan1Day, completedSessionsCount = 1, nowMillis = now))

        val prefsAt1DayNoSession = UserPreferences(
            reviewFirstSeenMillis = now - dayMillis
        )
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(prefsAt1DayNoSession, completedSessionsCount = 0, nowMillis = now))
        assertTrue(InAppReviewHelper.shouldShowReviewPrompt(prefsAt1DayNoSession, completedSessionsCount = 1, nowMillis = now))
    }

    @Test
    fun `never shows again after user already rated`() {
        val now = 10_000_000_000L
        val ratedPrefs = UserPreferences(
            reviewPromptState = InAppReviewHelper.STATE_RATED,
            reviewFirstSeenMillis = now - 30 * dayMillis,
            reviewLastPromptMillis = now - 30 * dayMillis
        )
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(ratedPrefs, completedSessionsCount = 25, nowMillis = now))
    }

    @Test
    fun `remind me later snoozes for 7 days`() {
        val now = 10_000_000_000L
        val tooSoon = UserPreferences(
            reviewPromptState = InAppReviewHelper.STATE_REMIND_LATER,
            reviewFirstSeenMillis = now - 10 * dayMillis,
            reviewLastPromptMillis = now - 6 * dayMillis
        )
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(tooSoon, completedSessionsCount = 3, nowMillis = now))

        val after7Days = tooSoon.copy(reviewLastPromptMillis = now - 7 * dayMillis)
        assertTrue(InAppReviewHelper.shouldShowReviewPrompt(after7Days, completedSessionsCount = 3, nowMillis = now))
    }

    @Test
    fun `not now snoozes 30 days and permanently stops after 2 dismissals`() {
        val now = 10_000_000_000L
        val firstDismissalSoon = UserPreferences(
            reviewPromptState = InAppReviewHelper.STATE_NOT_NOW,
            reviewFirstSeenMillis = now - 40 * dayMillis,
            reviewLastPromptMillis = now - 29 * dayMillis,
            reviewNotNowCount = 1
        )
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(firstDismissalSoon, completedSessionsCount = 5, nowMillis = now))

        val firstDismissalAfter30Days = firstDismissalSoon.copy(reviewLastPromptMillis = now - 30 * dayMillis)
        assertTrue(InAppReviewHelper.shouldShowReviewPrompt(firstDismissalAfter30Days, completedSessionsCount = 5, nowMillis = now))

        val secondDismissal = firstDismissalAfter30Days.copy(reviewNotNowCount = 2)
        assertFalse(InAppReviewHelper.shouldShowReviewPrompt(secondDismissal, completedSessionsCount = 5, nowMillis = now))
    }
}
