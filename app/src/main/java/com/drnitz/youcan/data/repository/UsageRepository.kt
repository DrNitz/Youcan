package com.drnitz.youcan.data.repository

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.dao.DistractingAppDao
import com.drnitz.youcan.data.local.entity.DistractingAppEntity
import com.drnitz.youcan.domain.model.AppUsageCategory
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.BlockedAppItem
import com.drnitz.youcan.domain.model.DistractionPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class UsageRepository(
    private val context: Context,
    private val distractingAppDao: DistractingAppDao,
    private val sessionRepository: SessionRepository
) {
    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val packageManager = context.packageManager

    val distractingApps: Flow<List<DistractingAppEntity>> = distractingAppDao.getAllApps()

    suspend fun setAppCategory(packageName: String, appName: String, category: AppUsageCategory) {
        distractingAppDao.insertOrUpdate(
            DistractingAppEntity(
                packageName = packageName,
                appName = appName,
                isDistracting = category == AppUsageCategory.DISTRACTING,
                isProductive = category == AppUsageCategory.PRODUCTIVE
            )
        )
        com.drnitz.youcan.widget.WidgetUpdateHelper.updateUsageWidgets(context)
    }

    suspend fun setDistracting(packageName: String, appName: String, isDistracting: Boolean) {
        setAppCategory(
            packageName = packageName,
            appName = appName,
            category = if (isDistracting) AppUsageCategory.DISTRACTING else AppUsageCategory.NEUTRAL
        )
    }

    suspend fun getUsageForDay(date: LocalDate): List<AppUsageInfo> = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context) || usageStatsManager == null) {
            return@withContext emptyList()
        }

        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startMillis,
            endMillis
        ) ?: return@withContext emptyList()

        val distractingMap = distractingAppDao.getAllAppsSync().associateBy { it.packageName }
        val sessions = sessionRepository.getSessionsBetweenSync(startMillis, endMillis)

        // Calculate real foreground session-overlap via UsageEvents
        val appInSessionOverlap = mutableMapOf<String, Long>()
        if (sessions.isNotEmpty()) {
            val usageEvents = usageStatsManager.queryEvents(startMillis, endMillis)
            val currentForegroundStarts = mutableMapOf<String, Long>()
            val event = UsageEvents.Event()

            while (usageEvents != null && usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val time = event.timeStamp
                val type = event.eventType

                val isForeground = type == UsageEvents.Event.ACTIVITY_RESUMED ||
                        type == UsageEvents.Event.MOVE_TO_FOREGROUND
                val isBackground = type == UsageEvents.Event.ACTIVITY_PAUSED ||
                        type == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                        type == UsageEvents.Event.ACTIVITY_STOPPED

                if (isForeground) {
                    currentForegroundStarts[pkg] = time
                } else if (isBackground) {
                    val start = currentForegroundStarts.remove(pkg)
                    if (start != null && time > start) {
                        for (session in sessions) {
                            val overlapStart = maxOf(start, session.startTime)
                            val overlapEnd = minOf(time, session.endTime)
                            if (overlapEnd > overlapStart) {
                                val overlap = overlapEnd - overlapStart
                                appInSessionOverlap[pkg] = (appInSessionOverlap[pkg] ?: 0L) + overlap
                            }
                        }
                    }
                }
            }

            // Close any still-open foreground intervals at the query end
            val queryCloseTime = minOf(System.currentTimeMillis(), endMillis)
            for ((pkg, start) in currentForegroundStarts) {
                if (queryCloseTime > start) {
                    for (session in sessions) {
                        val overlapStart = maxOf(start, session.startTime)
                        val overlapEnd = minOf(queryCloseTime, session.endTime)
                        if (overlapEnd > overlapStart) {
                            val overlap = overlapEnd - overlapStart
                            appInSessionOverlap[pkg] = (appInSessionOverlap[pkg] ?: 0L) + overlap
                        }
                    }
                }
            }
        }

        // Aggregate multiple stats intervals by package name to eliminate duplicates (common on ColorOS/Oppo/Xiaomi)
        val aggregatedStats = mutableMapOf<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            val time = stat.totalTimeInForeground
            if (time > 0) {
                aggregatedStats[pkg] = (aggregatedStats[pkg] ?: 0L) + time
            }
        }

        val resultList = mutableListOf<AppUsageInfo>()

        for ((pkg, totalTime) in aggregatedStats) {
            if (totalTime < 60_000) continue // Skip under 1 minute

            // Skip system UI or self
            if (pkg == context.packageName || pkg == "com.android.systemui") continue

            val resolvedLabel = resolveReadableAppName(pkg)

            val entry = distractingMap[pkg]
            val isDistracting = entry?.isDistracting ?: false
            val isProductive = !isDistracting && (entry?.isProductive ?: false)

            val inSession = (appInSessionOverlap[pkg] ?: 0L).coerceAtMost(totalTime)
            val outSession = (totalTime - inSession).coerceAtLeast(0L)

            resultList.add(
                AppUsageInfo(
                    packageName = pkg,
                    appName = resolvedLabel,
                    totalTimeMillis = totalTime,
                    inSessionTimeMillis = inSession,
                    outSessionTimeMillis = outSession,
                    isDistracting = isDistracting,
                    isProductive = isProductive
                )
            )
        }

        resultList.sortedByDescending { it.totalTimeMillis }
    }

    /**
     * Resolves a human-readable app label via PackageManager with a clean fallback when
     * Android package visibility hides a non-launcher or uninstalled package.
     */
    private fun resolveReadableAppName(packageName: String): String {
        val rawLabel = try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString().trim()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
        return if (!rawLabel.isNullOrBlank() && rawLabel != packageName) {
            rawLabel
        } else {
            formatReadablePackageName(packageName)
        }
    }

    /**
     * Returns 24 hourly buckets (minutes in foreground) for a single package on [date].
     */
    suspend fun getAppHourlyBreakdown(
        packageName: String,
        date: LocalDate = LocalDate.now()
    ): List<Int> = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context) || usageStatsManager == null) {
            return@withContext List(24) { 0 }
        }
        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = minOf(
            System.currentTimeMillis(),
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        )
        if (endMillis <= startMillis) return@withContext List(24) { 0 }

        val hourlyMillis = LongArray(24)
        val usageEvents = usageStatsManager.queryEvents(startMillis, endMillis)
        val event = UsageEvents.Event()
        var fgStart: Long? = null

        fun recordInterval(intervalStart: Long, intervalEnd: Long) {
            for (h in 0..23) {
                val hStart = startMillis + (h * 3600_000L)
                val hEnd = hStart + 3600_000L
                val overlap = minOf(intervalEnd, hEnd) - maxOf(intervalStart, hStart)
                if (overlap > 0L) {
                    hourlyMillis[h] += overlap
                }
            }
        }

        while (usageEvents != null && usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.packageName != packageName) continue
            val time = event.timeStamp
            val type = event.eventType

            val isForeground = type == UsageEvents.Event.ACTIVITY_RESUMED ||
                type == UsageEvents.Event.MOVE_TO_FOREGROUND
            val isBackground = type == UsageEvents.Event.ACTIVITY_PAUSED ||
                type == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                type == UsageEvents.Event.ACTIVITY_STOPPED

            if (isForeground && fgStart == null) {
                fgStart = time
            } else if (isBackground && fgStart != null) {
                if (time > fgStart) recordInterval(fgStart, time)
                fgStart = null
            }
        }
        fgStart?.let { openStart ->
            if (endMillis > openStart) recordInterval(openStart, endMillis)
        }

        (0..23).map { h -> (hourlyMillis[h] / 60_000L).toInt().coerceIn(0, 60) }
    }

    suspend fun getTodayFocusMinutes(date: LocalDate = LocalDate.now()): Long = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val sessions = sessionRepository.getSessionsBetweenSync(startMillis, endMillis)
        sessions.sumOf { (it.durationSeconds / 60).toLong() }
    }

    suspend fun getHourlyStats(date: LocalDate = LocalDate.now()): List<com.drnitz.youcan.domain.model.HourlyUsageStat> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val sessions = sessionRepository.getSessionsBetweenSync(startMillis, endMillis)
        val trackedApps = distractingAppDao.getAllAppsSync().associateBy { it.packageName }

        val hourlyFocus = IntArray(24)
        val hourlyDistracting = IntArray(24)
        val hourlyProductive = IntArray(24)

        // 1. Calculate hourly focus from stored sessions
        for (session in sessions) {
            for (h in 0..23) {
                val hStart = startMillis + (h * 3600_000L)
                val hEnd = hStart + 3600_000L
                val overlap = minOf(session.endTime, hEnd) - maxOf(session.startTime, hStart)
                if (overlap > 0) {
                    hourlyFocus[h] += (overlap / 60_000L).toInt()
                }
            }
        }

        // 2. Calculate hourly distracting & productive app usage from UsageEvents if available
        if (usageStatsManager != null && PermissionHelper.hasUsageStatsPermission(context) && trackedApps.isNotEmpty()) {
            val usageEvents = usageStatsManager.queryEvents(startMillis, endMillis)
            val event = UsageEvents.Event()
            val fgStarts = mutableMapOf<String, Long>()

            while (usageEvents != null && usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val tracked = trackedApps[pkg] ?: continue
                if (!tracked.isDistracting && !tracked.isProductive) continue
                val time = event.timeStamp
                val type = event.eventType

                val isForeground = type == UsageEvents.Event.ACTIVITY_RESUMED ||
                        type == UsageEvents.Event.MOVE_TO_FOREGROUND
                val isBackground = type == UsageEvents.Event.ACTIVITY_PAUSED ||
                        type == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                        type == UsageEvents.Event.ACTIVITY_STOPPED

                if (isForeground) {
                    fgStarts[pkg] = time
                } else if (isBackground) {
                    val s = fgStarts.remove(pkg)
                    if (s != null && time > s) {
                        val targetBucket = if (tracked.isDistracting) hourlyDistracting else hourlyProductive
                        for (h in 0..23) {
                            val hStart = startMillis + (h * 3600_000L)
                            val hEnd = hStart + 3600_000L
                            val overlap = minOf(time, hEnd) - maxOf(s, hStart)
                            if (overlap > 0) {
                                targetBucket[h] += (overlap / 60_000L).toInt()
                            }
                        }
                    }
                }
            }
        }

        (0..23).map { h ->
            com.drnitz.youcan.domain.model.HourlyUsageStat(
                hour = h,
                focusMinutes = hourlyFocus[h].coerceIn(0, 60),
                distractingMinutes = hourlyDistracting[h].coerceIn(0, 60),
                productiveAppMinutes = hourlyProductive[h].coerceIn(0, 60)
            )
        }
    }

    suspend fun applyCommonDistractionPresets() = withContext(Dispatchers.IO) {
        val keywords = listOf(
            "youtube", "instagram", "tiktok", "facebook", "twitter", "x.corp",
            "reddit", "netflix", "twitch", "snapchat", "pinterest", "discord",
            "roblox", "candycrush", "pubg", "game", "browser", "chrome"
        )
        val existingMap = distractingAppDao.getAllAppsSync().associateBy { it.packageName }
        val installedApps = try {
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        } catch (_: Exception) {
            emptyList()
        }

        for (app in installedApps) {
            val pkg = app.packageName.lowercase()
            if (pkg == context.packageName || pkg == "com.android.systemui") continue
            if (existingMap[app.packageName]?.isProductive == true) continue
            val matches = keywords.any { pkg.contains(it) }
            if (matches) {
                val label = resolveReadableAppName(app.packageName)
                distractingAppDao.insertOrUpdate(
                    DistractingAppEntity(
                        packageName = app.packageName,
                        appName = label,
                        isDistracting = true,
                        isProductive = false
                    )
                )
            }
        }
        com.drnitz.youcan.widget.WidgetUpdateHelper.updateUsageWidgets(context)
    }

    suspend fun getBlockedPackagesSync(): Set<String> = withContext(Dispatchers.IO) {
        distractingAppDao.getAllAppsSync()
            .filter { it.isDistracting }
            .map { it.packageName }
            .toSet()
    }

    suspend fun isPackageBlocked(packageName: String): Boolean = withContext(Dispatchers.IO) {
        distractingAppDao.isDistracting(packageName) == true
    }

    suspend fun applyDistractionPreset(preset: DistractionPreset, enable: Boolean) = withContext(Dispatchers.IO) {
        val existingMap = distractingAppDao.getAllAppsSync().associateBy { it.packageName }
        val launchableApps = getInstalledLaunchableApps()
        for (app in launchableApps) {
            val pkg = app.packageName.lowercase()
            val matches = preset.keywords.any { pkg.contains(it) }
            if (matches) {
                val keepProductive = if (enable) false else (existingMap[app.packageName]?.isProductive ?: false)
                distractingAppDao.insertOrUpdate(
                    DistractingAppEntity(
                        packageName = app.packageName,
                        appName = app.appName,
                        isDistracting = enable,
                        isProductive = keepProductive
                    )
                )
            }
        }
        com.drnitz.youcan.widget.WidgetUpdateHelper.updateUsageWidgets(context)
    }

    suspend fun getInstalledLaunchableApps(): List<BlockedAppItem> = withContext(Dispatchers.IO) {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            packageManager.queryIntentActivities(intent, 0)
        } catch (_: Exception) {
            emptyList()
        }

        val distractingMap = distractingAppDao.getAllAppsSync().associateBy { it.packageName }

        val list = mutableListOf<BlockedAppItem>()
        val seenPackages = mutableSetOf<String>()

        for (resolveInfo in resolveInfos) {
            val pkg = resolveInfo.activityInfo.packageName
            if (pkg == context.packageName || pkg == "com.android.systemui" || !seenPackages.add(pkg)) {
                continue
            }
            val appName = try {
                resolveInfo.loadLabel(packageManager).toString()
            } catch (_: Exception) {
                pkg
            }
            val pkgLower = pkg.lowercase()
            val preset = DistractionPreset.entries.firstOrNull { p ->
                p.keywords.any { pkgLower.contains(it) }
            }
            val isBlocked = distractingMap[pkg]?.isDistracting ?: false

            list.add(
                BlockedAppItem(
                    packageName = pkg,
                    appName = appName,
                    isBlocked = isBlocked,
                    preset = preset
                )
            )
        }
        list.sortedWith(compareByDescending<BlockedAppItem> { it.isBlocked }.thenBy { it.appName.lowercase() })
    }

    companion object {
        private val GENERIC_PACKAGE_TOKENS = setOf(
            "com", "org", "net", "io", "co", "me", "dev", "app", "apps",
            "android", "client", "mobile", "phone", "release", "prod"
        )
        private val GENERIC_SUFFIX_TOKENS = setOf("android", "app", "client", "mobile", "lite", "music")
        private val KNOWN_BRAND_FIXES = mapOf(
            "youtube" to "YouTube",
            "whatsapp" to "WhatsApp",
            "tiktok" to "TikTok",
            "trill" to "TikTok",
            "musically" to "TikTok",
            "instagram" to "Instagram",
            "facebook" to "Facebook",
            "katana" to "Facebook",
            "orca" to "Messenger",
            "gm" to "Gmail",
            "talk" to "Google Meet",
            "vending" to "Play Store",
            "chrome" to "Chrome",
            "spotify" to "Spotify",
            "reddit" to "Reddit",
            "discord" to "Discord",
            "netflix" to "Netflix",
            "mediaclient" to "Netflix",
            "snapchat" to "Snapchat",
            "twitter" to "X (Twitter)"
        )

        /**
         * Turns an unresolved Android package identifier (e.g. `com.google.android.youtube`)
         * into a clean title-cased display name when launcher metadata is unavailable.
         */
        fun formatReadablePackageName(packageName: String): String {
            val rawParts = packageName.split('.').filter { it.isNotBlank() }
            if (rawParts.isEmpty()) return packageName

            val tailLower = rawParts.last().lowercase()
            KNOWN_BRAND_FIXES[tailLower]?.let { return it }

            rawParts.asReversed().forEach { token ->
                KNOWN_BRAND_FIXES[token.lowercase()]?.let { return it }
            }

            val meaningful = rawParts.filterNot { it.lowercase() in GENERIC_PACKAGE_TOKENS }
            val chosenRaw = when {
                meaningful.isNotEmpty() -> {
                    val lastMeaningful = meaningful.last()
                    if (meaningful.size >= 2 && lastMeaningful.lowercase() in GENERIC_SUFFIX_TOKENS) {
                        meaningful[meaningful.size - 2]
                    } else {
                        lastMeaningful
                    }
                }
                else -> rawParts.last()
            }

            KNOWN_BRAND_FIXES[chosenRaw.lowercase()]?.let { return it }

            return chosenRaw
                .split('_', '-')
                .filter { it.isNotBlank() }
                .joinToString(" ") { segment ->
                    segment.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                    }
                }
                .ifBlank { packageName }
        }
    }
}
