package com.drnitz.youcan

import com.drnitz.youcan.service.blocker.AppLifecycleEventType
import com.drnitz.youcan.service.blocker.AppLifecycleSample
import com.drnitz.youcan.service.blocker.ForegroundAppTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundAppTrackerTest {

    private val blocked = setOf("com.facebook.katana", "com.instagram.android")
    private val homes = setOf("com.android.launcher3", "com.zui.launcher")
    private val youcanPkg = "com.drnitz.youcan"

    @Test
    fun rapidResizeAndSystemUiHandlesKeepBlockedAppActive() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.android.systemui", AppLifecycleEventType.FOREGROUND, 1200L),
                AppLifecycleSample("com.android.wm.shell", AppLifecycleEventType.FOREGROUND, 1300L)
            ),
            blockedPackages = blocked
        )

        val resolved = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.facebook.katana",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = "com.facebook.katana",
            isOverlayShowing = true,
            overlayShownAtMillis = 1050L,
            nowMillis = 1500L
        )
        assertEquals("com.facebook.katana", resolved)
    }

    @Test
    fun splitScreenOtherAppDoesNotDropUnstoppedBlockedApp() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.example.notes", AppLifecycleEventType.FOREGROUND, 2000L)
            ),
            blockedPackages = blocked
        )

        val resolved = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.example.notes",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = "com.facebook.katana",
            isOverlayShowing = true,
            overlayShownAtMillis = 1050L,
            nowMillis = 2500L
        )
        assertEquals("com.facebook.katana", resolved)
    }

    @Test
    fun backgroundStoppedBlockedAppReleasesCleanly() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.BACKGROUND, 1500L),
                AppLifecycleSample("com.android.launcher3", AppLifecycleEventType.FOREGROUND, 1550L)
            ),
            blockedPackages = blocked
        )

        val resolved = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.android.launcher3",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = "com.facebook.katana",
            isOverlayShowing = true,
            overlayShownAtMillis = 1050L,
            nowMillis = 2000L
        )
        assertNull(resolved)
    }

    @Test
    fun fallbackUsageStatsDetectsLongStayBlockedAppWithoutRecentEvents() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.android.systemui", AppLifecycleEventType.FOREGROUND, 9000L)
            ),
            blockedPackages = blocked
        )

        val resolved = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.facebook.katana",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = null,
            isOverlayShowing = false,
            nowMillis = 9200L
        )
        assertEquals("com.facebook.katana", resolved)
    }

    @Test
    fun explicitHomeSwitchAfterOverlayShownReleasesCleanly() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.BACKGROUND, 3000L),
                AppLifecycleSample("com.zui.launcher", AppLifecycleEventType.FOREGROUND, 3050L)
            ),
            blockedPackages = blocked
        )

        val resolved = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.zui.launcher",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = "com.facebook.katana",
            isOverlayShowing = true,
            overlayShownAtMillis = 1050L,
            nowMillis = 3450L
        )
        assertNull(resolved)
    }

    @Test
    fun explicitDismissCooldownPreventsOneFrameReflashUntilFreshBlockedLaunch() {
        val staleSignal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L)
            ),
            blockedPackages = blocked
        )

        val duringTransition = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = staleSignal,
            fallbackUsagePkg = "com.facebook.katana",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = null,
            isOverlayShowing = false,
            lastExplicitDismissMillis = 5000L,
            nowMillis = 5200L
        )
        assertNull(duringTransition)

        val relaunchedSignal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.facebook.katana", AppLifecycleEventType.FOREGROUND, 5300L)
            ),
            blockedPackages = blocked
        )
        val relaunched = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = relaunchedSignal,
            fallbackUsagePkg = "com.facebook.katana",
            blockedPackages = blocked,
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = null,
            isOverlayShowing = false,
            lastExplicitDismissMillis = 5000L,
            nowMillis = 5350L
        )
        assertEquals("com.facebook.katana", relaunched)
    }

    @Test
    fun closeWindowGraceIgnoresTouchOnFloatingWindowForFiveSeconds() {
        val signal = ForegroundAppTracker.analyzeUsageEvents(
            events = listOf(
                AppLifecycleSample("com.twitter.android", AppLifecycleEventType.FOREGROUND, 1000L),
                AppLifecycleSample("com.twitter.android", AppLifecycleEventType.FOREGROUND, 2100L)
            ),
            blockedPackages = blocked + "com.twitter.android"
        )

        val duringGrace = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.twitter.android",
            blockedPackages = blocked + "com.twitter.android",
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = null,
            isOverlayShowing = false,
            closeGracePackage = "com.twitter.android",
            closeGraceUntilMillis = 7000L,
            nowMillis = 2500L
        )
        assertNull(duringGrace)

        val afterGraceWithoutClosing = ForegroundAppTracker.resolveVisibleBlockedPackage(
            usageSignal = signal,
            fallbackUsagePkg = "com.twitter.android",
            blockedPackages = blocked + "com.twitter.android",
            homePackages = homes,
            youcanPackage = youcanPkg,
            currentBlockedPackage = null,
            isOverlayShowing = false,
            closeGracePackage = "com.twitter.android",
            closeGraceUntilMillis = 7000L,
            nowMillis = 7200L
        )
        assertEquals("com.twitter.android", afterGraceWithoutClosing)
    }
}
