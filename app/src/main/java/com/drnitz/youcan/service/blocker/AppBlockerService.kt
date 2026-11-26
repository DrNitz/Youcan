package com.drnitz.youcan.service.blocker

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.drnitz.youcan.MainActivity
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.timer.TimerStateManager
import com.drnitz.youcan.ui.blocker.BlockOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground monitoring service that detects when distracting apps are opened
 * and triggers the Youcan Focus Shield overlay.
 */
class AppBlockerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitorJob: Job? = null

    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var usageRepository: UsageRepository
    private val homePackages = mutableSetOf<String>()

    @Volatile
    private var cachedBlockedPackages: Set<String> = emptySet()
    @Volatile
    private var cachedUserPreferences: UserPreferences = UserPreferences()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isServiceRunning.value = true

        val usageMgr = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        if (usageMgr == null || !PermissionHelper.hasUsageStatsPermission(this) || !PermissionHelper.hasOverlayPermission(this)) {
            stopSelf()
            return
        }
        usageStatsManager = usageMgr

        val app = application as YoucanApplication
        val db = YoucanDatabase.getInstance(this)
        val sessionRepo = SessionRepository(db.sessionDao())
        usageRepository = UsageRepository(this, db.distractingAppDao(), sessionRepo)

        resolveHomePackages()

        // Reactively observe blocked apps and user preferences without polling delays
        serviceScope.launch {
            usageRepository.distractingApps.collect { list ->
                cachedBlockedPackages = list.filter { it.isDistracting }.map { it.packageName }.toSet()
            }
        }
        serviceScope.launch {
            app.preferences.userPreferencesFlow.collect { prefs ->
                cachedUserPreferences = prefs
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            android.util.Log.e("AppBlockerService", "Failed to start foreground", e)
        }

        startMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        resolveHomePackages()
        startMonitoring()
        return START_STICKY
    }

    private fun resolveHomePackages() {
        homePackages.clear()
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (info in resolveInfos) {
                info.activityInfo?.packageName?.let { homePackages.add(it) }
            }
        } catch (_: Exception) {}
        if (homePackages.isEmpty()) {
            homePackages.add("com.oppo.launcher")
            homePackages.add("com.android.launcher3")
            homePackages.add("com.google.android.apps.nexuslauncher")
        }
    }

    private fun isSafePackage(pkg: String?): Boolean {
        if (pkg == null) return false
        return pkg == packageName ||
                pkg == "com.android.systemui" ||
                pkg == "com.coloros.recents" ||
                pkg == "com.coloros.safecenter" ||
                pkg.startsWith("com.android.settings") ||
                homePackages.contains(pkg)
    }

    private fun detectForegroundPackage(): String? {
        val now = System.currentTimeMillis()

        // 1. Check UsageEvents in a generous 45-second rolling window
        try {
            val events = usageStatsManager.queryEvents(now - 45_000L, now)
            if (events != null) {
                val ev = UsageEvents.Event()
                var latestTime = -1L
                var latestPkg: String? = null
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev)
                    val type = ev.eventType
                    if (type == UsageEvents.Event.ACTIVITY_RESUMED || type == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                        if (ev.timeStamp >= latestTime) {
                            latestTime = ev.timeStamp
                            latestPkg = ev.packageName
                        }
                    }
                }
                if (latestPkg != null) {
                    return latestPkg
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AppBlockerService", "queryEvents failed", e)
        }

        // 2. Fallback: queryUsageStats for recently active apps
        try {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_BEST,
                now - 600_000L,
                now
            )
            if (!stats.isNullOrEmpty()) {
                val mostRecent = stats.maxByOrNull { it.lastTimeUsed }
                if (mostRecent != null && mostRecent.lastTimeUsed > 0) {
                    return mostRecent.packageName
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AppBlockerService", "queryUsageStats failed", e)
        }

        return null
    }

    private fun startMonitoring() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            val app = application as YoucanApplication
            app.preferences.applyBlockerDefaultsMigrationIfNeeded()

            if (cachedBlockedPackages.isEmpty()) {
                cachedBlockedPackages = usageRepository.getBlockedPackagesSync()
            }
            cachedUserPreferences = app.preferences.userPreferencesFlow.first()

            var currentForegroundPackage: String? = null
            var lastBlockedRefreshTime = System.currentTimeMillis()

            // Initial query to find whatever package is currently in foreground
            currentForegroundPackage = detectForegroundPackage()

            while (isActive) {
                try {
                    val now = System.currentTimeMillis()

                    // Ensure blocked packages cache is refreshed from database periodically
                    if (now - lastBlockedRefreshTime > 10_000L) {
                        cachedBlockedPackages = usageRepository.getBlockedPackagesSync()
                        lastBlockedRefreshTime = now
                    }

                    val userPrefs = cachedUserPreferences
                    if (!userPrefs.appBlockerEnabled) {
                        // User disabled blocker
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                        delay(600)
                        continue
                    }

                    // Check if blocking should be active right now
                    val snapshot = TimerStateManager.snapshot.value
                    val isTimerFocusing = snapshot.status == TimerStatus.RUNNING && snapshot.phase == com.drnitz.youcan.domain.model.TimerPhase.FOCUS
                    val shouldBlockNow = if (userPrefs.blockDuringFocusOnly) {
                        isTimerFocusing
                    } else {
                        true
                    }

                    if (!shouldBlockNow) {
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                        delay(500)
                        continue
                    }

                    // Detect foreground package using 45s rolling window with UsageStats fallback
                    val detectedPkg = detectForegroundPackage()
                    if (detectedPkg != null) {
                        currentForegroundPackage = detectedPkg
                    }

                    val fgPkg = currentForegroundPackage
                    if (fgPkg == null || isSafePackage(fgPkg)) {
                        // Safe app or home launcher active
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                    } else if (cachedBlockedPackages.contains(fgPkg)) {
                        // Distracting app is in foreground!
                        if (BlockOverlayManager.isEmergencyPassActive()) {
                            if (BlockOverlayManager.isShowing.value) {
                                BlockOverlayManager.hide()
                            }
                        } else {
                            val appName = try {
                                val info = packageManager.getApplicationInfo(fgPkg, 0)
                                packageManager.getApplicationLabel(info).toString()
                            } catch (_: Exception) {
                                fgPkg
                            }

                            val quote = if (userPrefs.showQuoteOnBlock) {
                                QuoteProvider.getQuoteForDate()
                            } else {
                                null
                            }

                            val activeMascot = if (userPrefs.showMascotOnBlocker) {
                                runCatching { app.mascotRepository.getActiveMascotSync() }.getOrNull()
                            } else {
                                null
                            }

                            BlockOverlayManager.show(
                                context = this@AppBlockerService,
                                packageName = fgPkg,
                                appName = appName,
                                quoteText = quote?.text ?: "Focus on your goals, not on temporary distractions.",
                                quoteAuthor = quote?.author ?: "Youcan",
                                allowEmergencyPass = userPrefs.emergencyPassEnabled,
                                mascot = activeMascot
                            )
                        }
                    } else {
                        // An allowed third-party app (e.g. study notes / calculator)
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("AppBlockerService", "Error in monitor loop", e)
                }

                delay(250)
            }
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, YoucanApplication.CHANNEL_BLOCKER_ID)
            .setContentTitle("Focus Shield Active")
            .setContentText("Shielding you from distracting apps during study")
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        _isServiceRunning.value = false
        monitorJob?.cancel()
        serviceScope.cancel()
        BlockOverlayManager.hide()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2002

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, AppBlockerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AppBlockerService::class.java)
            context.stopService(intent)
            BlockOverlayManager.hide()
        }
    }
}
