package com.drnitz.youcan.service.blocker

/**
 * Normalized Android UsageEvents lifecycle sample for deterministic multi-window & resize tracking.
 */
enum class AppLifecycleEventType {
    FOREGROUND,
    BACKGROUND
}

data class AppLifecycleSample(
    val packageName: String,
    val eventType: AppLifecycleEventType,
    val timestampMillis: Long
)

data class UsageForegroundSignal(
    val activeBlockedPackage: String?,
    val lastBlockedForegroundTimestamp: Long,
    val lastBlockedBackgroundTimestamp: Long,
    val lastNonChromeForeground: String?,
    val lastNonChromeTimestamp: Long,
    val sawOnlyTransientChrome: Boolean
)

/**
 * Pure UsageStats-based foreground resolver preventing Focus Shield bypasses and flashing loops
 * during rapid app resizing, tablet taskbar interactions, freeform drags, and split-screen focus changes.
 */
object ForegroundAppTracker {

    private const val EXPLICIT_DISMISS_COOLDOWN_MS = 850L

    private val transientChromePackages = setOf(
        "com.android.systemui",
        "com.coloros.recents",
        "com.coloros.safecenter",
        "com.android.wm.shell",
        "com.google.android.apps.nexuslauncher.recents"
    )

    fun isTransientSystemChrome(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        return pkg in transientChromePackages ||
            pkg.contains(".systemui") ||
            pkg.contains(".recents") ||
            pkg.contains(".wm.shell")
    }

    fun analyzeUsageEvents(
        events: List<AppLifecycleSample>,
        blockedPackages: Set<String>
    ): UsageForegroundSignal {
        val activePackages = LinkedHashSet<String>()
        var lastBlockedTs = 0L
        var lastBlockedBgTs = 0L
        var lastNonChrome: String? = null
        var lastNonChromeTs = 0L
        var sawEvent = false
        var sawNonChrome = false

        for (sample in events) {
            sawEvent = true
            val pkg = sample.packageName
            when (sample.eventType) {
                AppLifecycleEventType.FOREGROUND -> {
                    activePackages.remove(pkg)
                    activePackages.add(pkg)
                    if (pkg in blockedPackages && sample.timestampMillis > lastBlockedTs) {
                        lastBlockedTs = sample.timestampMillis
                    }
                    if (!isTransientSystemChrome(pkg)) {
                        lastNonChrome = pkg
                        lastNonChromeTs = sample.timestampMillis
                        sawNonChrome = true
                    }
                }
                AppLifecycleEventType.BACKGROUND -> {
                    activePackages.remove(pkg)
                    if (pkg in blockedPackages && sample.timestampMillis > lastBlockedBgTs) {
                        lastBlockedBgTs = sample.timestampMillis
                    }
                }
            }
        }

        val activeBlocked = activePackages.lastOrNull { it in blockedPackages }
        return UsageForegroundSignal(
            activeBlockedPackage = activeBlocked,
            lastBlockedForegroundTimestamp = lastBlockedTs,
            lastBlockedBackgroundTimestamp = lastBlockedBgTs,
            lastNonChromeForeground = lastNonChrome,
            lastNonChromeTimestamp = lastNonChromeTs,
            sawOnlyTransientChrome = sawEvent && !sawNonChrome
        )
    }

    /**
     * Resolves which blocked package (if any) requires Focus Shield lock using UsageEvents +
     * fallback UsageStats, separating start detection from overlay release for zero-flash stability
     * and honoring unobstructed 5-second close-window grace passes for freeform windows.
     */
    fun resolveVisibleBlockedPackage(
        usageSignal: UsageForegroundSignal,
        fallbackUsagePkg: String?,
        blockedPackages: Set<String>,
        homePackages: Set<String>,
        youcanPackage: String,
        currentBlockedPackage: String?,
        isOverlayShowing: Boolean = false,
        overlayShownAtMillis: Long = 0L,
        lastExplicitDismissMillis: Long = 0L,
        closeGracePackage: String? = null,
        closeGraceUntilMillis: Long = 0L,
        nowMillis: Long
    ): String? {
        val lastReal = usageSignal.lastNonChromeForeground
        val isHomeOrSelfFocused = lastReal != null && (lastReal == youcanPackage || lastReal in homePackages)

        // Allow touching the floating window's [X] close button during an active 5s close grace
        if (closeGracePackage != null && nowMillis < closeGraceUntilMillis) {
            val otherBlocked = usageSignal.activeBlockedPackage?.takeIf { it != closeGracePackage }
            if (otherBlocked != null) return otherBlocked
            if (lastReal != null && lastReal in blockedPackages && lastReal != closeGracePackage) {
                return lastReal
            }
            return null
        }

        if (lastExplicitDismissMillis > 0L &&
            (nowMillis - lastExplicitDismissMillis) in 0L until EXPLICIT_DISMISS_COOLDOWN_MS &&
            usageSignal.lastBlockedForegroundTimestamp <= lastExplicitDismissMillis
        ) {
            return null
        }

        if (isOverlayShowing) {
            if (isHomeOrSelfFocused &&
                usageSignal.lastNonChromeTimestamp > overlayShownAtMillis &&
                (nowMillis - usageSignal.lastNonChromeTimestamp) >= 350L
            ) {
                return null
            }

            if (usageSignal.activeBlockedPackage != null) {
                return usageSignal.activeBlockedPackage
            }

            val blockedRecentlyStopped = lastReal != null &&
                lastReal !in blockedPackages &&
                usageSignal.lastNonChromeTimestamp > overlayShownAtMillis
            if (blockedRecentlyStopped) {
                return null
            }

            return currentBlockedPackage?.takeIf { it in blockedPackages }
        }

        if (usageSignal.activeBlockedPackage != null) {
            if (isHomeOrSelfFocused && (nowMillis - usageSignal.lastNonChromeTimestamp) >= 800L) {
                return null
            }
            return usageSignal.activeBlockedPackage
        }

        if (lastReal != null && lastReal in blockedPackages) {
            return lastReal
        }

        if (lastReal == null && fallbackUsagePkg != null && fallbackUsagePkg in blockedPackages) {
            return fallbackUsagePkg
        }

        return null
    }
}
