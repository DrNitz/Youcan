package com.drnitz.youcan.service.blocker

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max

/**
 * Mode for the draggable floating awareness pill over distracting/social apps.
 */
enum class FloatingAwarenessMode {
    HIDDEN,
    BREAK_COUNTDOWN,
    SOCIAL_SESSION
}

data class FloatingAwarenessSnapshot(
    val mode: FloatingAwarenessMode = FloatingAwarenessMode.HIDDEN,
    val packageName: String = "",
    val appName: String = "",
    val shortBadge: String = "",
    val startedAtMillis: Long = 0L,
    val untilEpochMillis: Long = 0L,
    val totalDurationSeconds: Int = 0,
    val breakPassesToday: Int = 0,
    val totalBreakSecondsToday: Int = 0,
    val appOpenCountToday: Int = 0,
    val totalSocialSecondsToday: Int = 0
) {
    fun remainingBreakSeconds(nowMillis: Long): Int {
        if (mode != FloatingAwarenessMode.BREAK_COUNTDOWN) return 0
        return max(0L, (untilEpochMillis - nowMillis + 999L) / 1000L).toInt()
    }

    fun sessionElapsedSeconds(nowMillis: Long): Int {
        if (startedAtMillis <= 0L) return 0
        return max(0L, (nowMillis - startedAtMillis) / 1000L).toInt()
    }
}

/**
 * Play-safe UsageStats-driven tracker for Focus Shield break passes (1–5m) and
 * social media session awareness across Instagram, X (Twitter), Facebook, Threads, and TikTok.
 */
class SocialAwarenessTracker {

    private var statsEpochDay: Long = LocalDate.now().toEpochDay()
    private var breakPassesUsedToday: Int = 0
    private var totalBreakSecondsGrantedToday: Int = 0

    private var activeBreakPackage: String? = null
    private var activeBreakAppName: String? = null
    private var activeBreakStartedAtMillis: Long = 0L
    private var activeBreakUntilMillis: Long = 0L
    private var activeBreakDurationSeconds: Int = 0

    private var activeSocialPackage: String? = null
    private var activeSocialStartedAtMillis: Long = 0L
    private var lastSampleMillis: Long = 0L
    private val socialOpensToday = mutableMapOf<String, Int>()
    private val socialElapsedMillisToday = mutableMapOf<String, Long>()

    private fun rollDayIfNeeded(nowEpochDay: Long) {
        if (nowEpochDay != statsEpochDay) {
            statsEpochDay = nowEpochDay
            breakPassesUsedToday = 0
            totalBreakSecondsGrantedToday = 0
            socialOpensToday.clear()
            socialElapsedMillisToday.clear()
            activeSocialStartedAtMillis = if (activeSocialPackage != null) lastSampleMillis else 0L
        }
    }

    fun startBreakPass(
        packageName: String,
        appName: String,
        durationSeconds: Int,
        nowMillis: Long = System.currentTimeMillis(),
        epochDay: Long = LocalDate.now().toEpochDay()
    ): FloatingAwarenessSnapshot {
        rollDayIfNeeded(epochDay)
        val safeDuration = durationSeconds.coerceAtLeast(1)
        breakPassesUsedToday += 1
        totalBreakSecondsGrantedToday += safeDuration
        activeBreakPackage = packageName
        activeBreakAppName = appName.ifBlank { resolveSocialAppLabel(packageName) ?: "Break" }
        activeBreakStartedAtMillis = nowMillis
        activeBreakUntilMillis = nowMillis + safeDuration * 1000L
        activeBreakDurationSeconds = safeDuration
        return snapshot(nowMillis, epochDay)
    }

    fun endBreakPass(
        nowMillis: Long = System.currentTimeMillis(),
        epochDay: Long = LocalDate.now().toEpochDay()
    ): FloatingAwarenessSnapshot {
        rollDayIfNeeded(epochDay)
        activeBreakPackage = null
        activeBreakAppName = null
        activeBreakStartedAtMillis = 0L
        activeBreakUntilMillis = 0L
        activeBreakDurationSeconds = 0
        return snapshot(nowMillis, epochDay)
    }

    fun isBreakPassActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return activeBreakUntilMillis > 0L && nowMillis < activeBreakUntilMillis
    }

    fun updateForegroundApp(
        foregroundPackage: String?,
        foregroundAppName: String?,
        nowMillis: Long = System.currentTimeMillis(),
        epochDay: Long = LocalDate.now().toEpochDay()
    ): FloatingAwarenessSnapshot {
        rollDayIfNeeded(epochDay)

        if (lastSampleMillis > 0L && activeSocialPackage != null) {
            val delta = (nowMillis - lastSampleMillis).coerceIn(0L, 5_000L)
            socialElapsedMillisToday[activeSocialPackage!!] =
                (socialElapsedMillisToday[activeSocialPackage!!] ?: 0L) + delta
        }
        lastSampleMillis = nowMillis

        if (activeBreakUntilMillis > 0L && nowMillis >= activeBreakUntilMillis) {
            endBreakPass(nowMillis, epochDay)
        }

        val resolvedTrackedPkg = foregroundPackage?.takeIf { isTrackedSocialPackage(it) }
        if (resolvedTrackedPkg != null) {
            if (activeSocialPackage != resolvedTrackedPkg) {
                activeSocialPackage = resolvedTrackedPkg
                activeSocialStartedAtMillis = nowMillis
                socialOpensToday[resolvedTrackedPkg] = (socialOpensToday[resolvedTrackedPkg] ?: 0) + 1
            }
        } else if (foregroundPackage != null && !ForegroundAppTracker.isTransientSystemChrome(foregroundPackage)) {
            activeSocialPackage = null
            activeSocialStartedAtMillis = 0L
        }

        val currentSnap = snapshot(nowMillis, epochDay, foregroundAppName)
        SocialAwarenessStore.publish(currentSnap)
        return currentSnap
    }

    fun snapshot(
        nowMillis: Long = System.currentTimeMillis(),
        epochDay: Long = LocalDate.now().toEpochDay(),
        socialDisplayNameOverride: String? = null
    ): FloatingAwarenessSnapshot {
        rollDayIfNeeded(epochDay)
        if (isBreakPassActive(nowMillis)) {
            val pkg = activeBreakPackage.orEmpty()
            val name = activeBreakAppName ?: resolveSocialAppLabel(pkg) ?: "Break"
            val openCount = socialOpensToday[pkg] ?: 0
            val totalSecs = ((socialElapsedMillisToday[pkg] ?: 0L) / 1000L).toInt()
            return FloatingAwarenessSnapshot(
                mode = FloatingAwarenessMode.BREAK_COUNTDOWN,
                packageName = pkg,
                appName = name,
                shortBadge = resolveShortBadge(pkg, name),
                startedAtMillis = activeBreakStartedAtMillis,
                untilEpochMillis = activeBreakUntilMillis,
                totalDurationSeconds = activeBreakDurationSeconds,
                breakPassesToday = breakPassesUsedToday,
                totalBreakSecondsToday = totalBreakSecondsGrantedToday,
                appOpenCountToday = openCount,
                totalSocialSecondsToday = totalSecs
            )
        }

        val socialPkg = activeSocialPackage
        if (socialPkg != null) {
            val label = socialDisplayNameOverride?.takeIf { it.isNotBlank() }
                ?: resolveSocialAppLabel(socialPkg)
                ?: socialPkg
            val openCount = socialOpensToday[socialPkg] ?: 1
            val totalSecs = ((socialElapsedMillisToday[socialPkg] ?: 0L) / 1000L).toInt()
            return FloatingAwarenessSnapshot(
                mode = FloatingAwarenessMode.SOCIAL_SESSION,
                packageName = socialPkg,
                appName = label,
                shortBadge = resolveShortBadge(socialPkg, label),
                startedAtMillis = activeSocialStartedAtMillis,
                untilEpochMillis = 0L,
                totalDurationSeconds = 0,
                breakPassesToday = breakPassesUsedToday,
                totalBreakSecondsToday = totalBreakSecondsGrantedToday,
                appOpenCountToday = openCount,
                totalSocialSecondsToday = totalSecs
            )
        }

        return FloatingAwarenessSnapshot(
            mode = FloatingAwarenessMode.HIDDEN,
            breakPassesToday = breakPassesUsedToday,
            totalBreakSecondsToday = totalBreakSecondsGrantedToday
        )
    }

    companion object {
        private val SOCIAL_APPS = linkedMapOf(
            "com.instagram.android" to ("Instagram" to "IG"),
            "com.zhiliaoapp.musically" to ("TikTok" to "TT"),
            "com.ss.android.ugc.trill" to ("TikTok" to "TT"),
            "com.twitter.android" to ("X" to "X"),
            "com.facebook.katana" to ("Facebook" to "FB"),
            "com.instagram.barcelona" to ("Threads" to "TH")
        )

        fun isTrackedSocialPackage(packageName: String?): Boolean {
            if (packageName.isNullOrBlank()) return false
            val lower = packageName.lowercase(Locale.ROOT)
            return SOCIAL_APPS.containsKey(lower) ||
                lower.contains("instagram") ||
                lower.contains("twitter") ||
                lower.contains("zhiliaoapp.musically") ||
                lower.contains("ugc.trill") ||
                lower == "com.facebook.katana" ||
                lower == "com.instagram.barcelona"
        }

        fun resolveSocialAppLabel(packageName: String?): String? {
            if (packageName.isNullOrBlank()) return null
            val lower = packageName.lowercase(Locale.ROOT)
            SOCIAL_APPS[lower]?.let { return it.first }
            return when {
                lower.contains("barcelona") -> "Threads"
                lower.contains("instagram") -> "Instagram"
                lower.contains("musically") || lower.contains("trill") -> "TikTok"
                lower.contains("twitter") -> "X"
                lower.contains("facebook.katana") -> "Facebook"
                else -> null
            }
        }

        fun resolveShortBadge(packageName: String, fallbackName: String): String {
            val lower = packageName.lowercase(Locale.ROOT)
            SOCIAL_APPS[lower]?.let { return it.second }
            if (lower.contains("barcelona")) return "TH"
            if (lower.contains("instagram")) return "IG"
            if (lower.contains("musically") || lower.contains("trill")) return "TT"
            if (lower.contains("twitter")) return "X"
            if (lower.contains("facebook")) return "FB"
            return fallbackName.trim()
                .split(' ')
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "APP" }
        }

        fun formatMmSs(totalSeconds: Int): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val m = safe / 60
            val s = safe % 60
            return String.format(Locale.getDefault(), "%02d:%02d", m, s)
        }
    }
}

object SocialAwarenessStore {
    private val _snapshot = MutableStateFlow(FloatingAwarenessSnapshot())
    val snapshot: StateFlow<FloatingAwarenessSnapshot> = _snapshot.asStateFlow()

    fun publish(value: FloatingAwarenessSnapshot) {
        _snapshot.value = value
    }

    fun reset() {
        _snapshot.value = FloatingAwarenessSnapshot()
    }
}
