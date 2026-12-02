package com.drnitz.youcan

import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.service.blocker.FloatingAwarenessMode
import com.drnitz.youcan.service.blocker.SocialAwarenessTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialAwarenessTrackerTest {

    @Test
    fun breakPassLifecycleCountsDownAndExpiresCleanly() {
        val tracker = SocialAwarenessTracker()
        val day = 20_425L
        val t0 = 1_000_000L

        val started = tracker.startBreakPass(
            packageName = "com.instagram.android",
            appName = "Instagram",
            durationSeconds = 120,
            nowMillis = t0,
            epochDay = day
        )
        assertEquals(FloatingAwarenessMode.BREAK_COUNTDOWN, started.mode)
        assertEquals("IG", started.shortBadge)
        assertEquals(1, started.breakPassesToday)
        assertEquals(120, started.totalBreakSecondsToday)
        assertEquals(120, started.remainingBreakSeconds(t0))
        assertEquals(75, started.remainingBreakSeconds(t0 + 45_000L))
        assertTrue(tracker.isBreakPassActive(t0 + 119_000L))

        // Transition past 120s while user switched to Home -> break pass clears automatically
        val expired = tracker.updateForegroundApp(
            foregroundPackage = "com.android.launcher3",
            foregroundAppName = "Launcher",
            nowMillis = t0 + 120_500L,
            epochDay = day
        )
        assertFalse(tracker.isBreakPassActive(t0 + 120_500L))
        assertEquals(FloatingAwarenessMode.HIDDEN, expired.mode)
        assertEquals(1, expired.breakPassesToday)

        // Grant another 5-minute pass and manually end early
        val second = tracker.startBreakPass(
            packageName = "com.zhiliaoapp.musically",
            appName = "TikTok",
            durationSeconds = 300,
            nowMillis = t0 + 130_000L,
            epochDay = day
        )
        assertEquals("TT", second.shortBadge)
        assertEquals(2, second.breakPassesToday)
        assertEquals(420, second.totalBreakSecondsToday)

        val cancelled = tracker.endBreakPass(nowMillis = t0 + 140_000L, epochDay = day)
        assertEquals(FloatingAwarenessMode.HIDDEN, cancelled.mode)
        assertEquals(2, cancelled.breakPassesToday)
    }

    @Test
    fun tracksFiveSocialAppsAcrossTransientChromeAndResetsAtMidnight() {
        val tracker = SocialAwarenessTracker()
        val day1 = 20_425L
        val t0 = 2_000_000L

        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.instagram.android"))
        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.zhiliaoapp.musically"))
        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.ss.android.ugc.trill"))
        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.twitter.android"))
        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.facebook.katana"))
        assertTrue(SocialAwarenessTracker.isTrackedSocialPackage("com.instagram.barcelona"))
        assertFalse(SocialAwarenessTracker.isTrackedSocialPackage("com.android.calculator2"))

        val s1 = tracker.updateForegroundApp("com.twitter.android", "X", t0, day1)
        assertEquals(FloatingAwarenessMode.SOCIAL_SESSION, s1.mode)
        assertEquals("X", s1.shortBadge)
        assertEquals(1, s1.appOpenCountToday)

        // Shade / recents flicker must NOT inflate open count or reset session timer
        val shade = tracker.updateForegroundApp("com.android.systemui", "System UI", t0 + 4_000L, day1)
        assertEquals(FloatingAwarenessMode.SOCIAL_SESSION, shade.mode)
        val backInX = tracker.updateForegroundApp("com.twitter.android", "X", t0 + 8_000L, day1)
        assertEquals(1, backInX.appOpenCountToday)
        assertEquals(8, backInX.sessionElapsedSeconds(t0 + 8_000L))

        // Leaving to non-social app hides pill; returning increments open count to 2
        val left = tracker.updateForegroundApp("com.drnitz.youcan", "Youcan", t0 + 12_000L, day1)
        assertEquals(FloatingAwarenessMode.HIDDEN, left.mode)
        val reopened = tracker.updateForegroundApp("com.twitter.android", "X", t0 + 20_000L, day1)
        assertEquals(2, reopened.appOpenCountToday)

        // Next day resets counters cleanly
        val day2 = day1 + 1
        val nextDay = tracker.updateForegroundApp("com.instagram.barcelona", "Threads", t0 + 86_400_000L, day2)
        assertEquals(FloatingAwarenessMode.SOCIAL_SESSION, nextDay.mode)
        assertEquals("TH", nextDay.shortBadge)
        assertEquals(1, nextDay.appOpenCountToday)
        assertEquals(0, nextDay.breakPassesToday)
    }

    @Test
    fun formatMmSsAndDefaultPrefAreValid() {
        assertEquals("00:00", SocialAwarenessTracker.formatMmSs(0))
        assertEquals("01:05", SocialAwarenessTracker.formatMmSs(65))
        assertEquals("05:00", SocialAwarenessTracker.formatMmSs(300))
        assertTrue(UserPreferences().floatingBreakTimerEnabled)
    }
}
