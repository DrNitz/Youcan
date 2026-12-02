package com.drnitz.youcan.service.blocker

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.drnitz.youcan.MainActivity
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.MascotRepository
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.TimerPhase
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
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Play-safe foreground monitoring service using UsageStats + Focus Shield overlay.
 * Keeps all PackageManager, Room, File, and UsageStats operations off the main thread.
 */
class AppBlockerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitorJob: Job? = null

    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var usageRepository: UsageRepository
    private val cachedAppNames = ConcurrentHashMap<String, String>()

    @Volatile
    private var homePackages: Set<String> = DEFAULT_HOME_PACKAGES
    @Volatile
    private var cachedBlockedPackages: Set<String> = emptySet()
    @Volatile
    private var cachedUserPreferences: UserPreferences = UserPreferences()
    @Volatile
    private var cachedActiveMascot: MascotItem = MascotRepository.defaultPrebuiltCatMascot()
    @Volatile
    private var cachedSystemAnimatorOff: Boolean = false

    private val isScreenInteractive = MutableStateFlow(true)
    private var powerManager: PowerManager? = null
    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> isScreenInteractive.value = true
                Intent.ACTION_SCREEN_OFF -> isScreenInteractive.value = false
            }
        }
    }
    private var screenReceiverRegistered = false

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

        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive.value = powerManager?.isInteractive != false
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            screenReceiverRegistered = true
        }

        resolveHomePackagesAsync()

        serviceScope.launch(Dispatchers.IO) {
            runCatching { app.mascotRepository.ensurePrebuiltSeeded() }
            cachedSystemAnimatorOff = runCatching {
                Settings.Global.getFloat(
                    contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
        }

        // Reactively cache blocked apps, preferences, and active mascot off the main thread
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
        serviceScope.launch {
            app.mascotRepository.observeActiveMascot().collect { mascot ->
                cachedActiveMascot = mascot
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
            stopSelf()
            return
        }

        startMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        resolveHomePackagesAsync()
        startMonitoring()
        return START_STICKY
    }

    private fun resolveHomePackagesAsync() {
        serviceScope.launch(Dispatchers.IO) {
            val discovered = LinkedHashSet<String>()
            try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                for (info in resolveInfos) {
                    info.activityInfo?.packageName?.let { discovered.add(it) }
                }
            } catch (_: Exception) {}
            if (discovered.isEmpty()) {
                discovered.addAll(DEFAULT_HOME_PACKAGES)
            }
            homePackages = discovered
        }
    }

    private suspend fun resolveAppNameCached(pkg: String): String {
        cachedAppNames[pkg]?.let { return it }
        return withContext(Dispatchers.IO) {
            val resolved = try {
                val info = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(info).toString()
            } catch (_: Exception) {
                pkg
            }
            cachedAppNames[pkg] = resolved
            resolved
        }
    }

    private fun detectForegroundSignal(blockedPackages: Set<String>): Pair<UsageForegroundSignal, String?> {
        val now = System.currentTimeMillis()
        val samples = mutableListOf<AppLifecycleSample>()

        try {
            val events = usageStatsManager.queryEvents(now - 120_000L, now)
            if (events != null) {
                val ev = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev)
                    val pkg = ev.packageName ?: continue
                    when (ev.eventType) {
                        UsageEvents.Event.ACTIVITY_RESUMED,
                        UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                            samples.add(AppLifecycleSample(pkg, AppLifecycleEventType.FOREGROUND, ev.timeStamp))
                        }
                        UsageEvents.Event.ACTIVITY_STOPPED,
                        UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                            samples.add(AppLifecycleSample(pkg, AppLifecycleEventType.BACKGROUND, ev.timeStamp))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AppBlockerService", "queryEvents failed", e)
        }

        val signal = ForegroundAppTracker.analyzeUsageEvents(samples, blockedPackages)

        var fallbackPkg: String? = null
        try {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_BEST,
                now - 600_000L,
                now
            )
            if (!stats.isNullOrEmpty()) {
                val mostRecent = stats.maxByOrNull { it.lastTimeUsed }
                if (mostRecent != null && mostRecent.lastTimeUsed > 0) {
                    fallbackPkg = mostRecent.packageName
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AppBlockerService", "queryUsageStats failed", e)
        }

        return signal to fallbackPkg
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

            var lastBlockedRefreshTime = System.currentTimeMillis()
            var nonBlockedFirstSeenMillis = 0L

            while (isActive) {
                try {
                    val interactive = isScreenInteractive.value && (powerManager?.isInteractive != false)
                    if (!interactive) {
                        nonBlockedFirstSeenMillis = 0L
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                        BlockOverlayManager.hideAwarenessPill()
                        isScreenInteractive.first { it }
                        continue
                    }

                    val now = System.currentTimeMillis()

                    if (now - lastBlockedRefreshTime > 10_000L) {
                        cachedBlockedPackages = usageRepository.getBlockedPackagesSync()
                        lastBlockedRefreshTime = now
                    }

                    val userPrefs = cachedUserPreferences
                    if (!userPrefs.appBlockerEnabled) {
                        nonBlockedFirstSeenMillis = 0L
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                        BlockOverlayManager.hideAwarenessPill()
                        delay(1000L)
                        continue
                    }

                    val snapshot = TimerStateManager.snapshot.value
                    val isTimerFocusing =
                        snapshot.status == TimerStatus.RUNNING &&
                            snapshot.phase == TimerPhase.FOCUS
                    val shouldBlockNow = if (userPrefs.blockDuringFocusOnly) isTimerFocusing else true

                    if (!shouldBlockNow && !userPrefs.floatingBreakTimerEnabled) {
                        nonBlockedFirstSeenMillis = 0L
                        if (BlockOverlayManager.isShowing.value) {
                            BlockOverlayManager.hide()
                        }
                        BlockOverlayManager.hideAwarenessPill()
                        delay(1000L)
                        continue
                    }

                    val (usageSignal, fallbackPkg) = detectForegroundSignal(cachedBlockedPackages)

                    val activeGracePkg = BlockOverlayManager.closeGracePackage
                    if (activeGracePkg != null) {
                        val graceExpired = now >= BlockOverlayManager.closeGraceUntilMillis
                        val closedDuringGrace =
                            usageSignal.activeBlockedPackage != activeGracePkg &&
                                usageSignal.lastBlockedBackgroundTimestamp > BlockOverlayManager.closeGraceStartedAtMillis
                        if (graceExpired || closedDuringGrace) {
                            BlockOverlayManager.clearCloseWindowGrace()
                        }
                    }

                    val visibleForegroundPkg = usageSignal.lastNonChromeForeground ?: fallbackPkg
                    val resolvedVisibleName = visibleForegroundPkg?.let { pkg ->
                        SocialAwarenessTracker.resolveSocialAppLabel(pkg) ?: resolveAppNameCached(pkg)
                    }

                    val blockedPkg = if (shouldBlockNow) {
                        ForegroundAppTracker.resolveVisibleBlockedPackage(
                            usageSignal = usageSignal,
                            fallbackUsagePkg = fallbackPkg,
                            blockedPackages = cachedBlockedPackages,
                            homePackages = homePackages,
                            youcanPackage = packageName,
                            currentBlockedPackage = BlockOverlayManager.currentPackage,
                            isOverlayShowing = BlockOverlayManager.isShowing.value,
                            overlayShownAtMillis = BlockOverlayManager.shownAtEpochMillis,
                            lastExplicitDismissMillis = BlockOverlayManager.lastExplicitDismissEpochMillis,
                            closeGracePackage = BlockOverlayManager.closeGracePackage,
                            closeGraceUntilMillis = BlockOverlayManager.closeGraceUntilMillis,
                            nowMillis = now
                        )
                    } else {
                        null
                    }

                    if (blockedPkg != null) {
                        nonBlockedFirstSeenMillis = 0L
                        if (BlockOverlayManager.isEmergencyPassActive()) {
                            if (BlockOverlayManager.isShowing.value) {
                                BlockOverlayManager.hide()
                            }
                            val blockedAppName = resolveAppNameCached(blockedPkg)
                            BlockOverlayManager.syncForegroundAwareness(
                                context = this@AppBlockerService,
                                foregroundPackage = blockedPkg,
                                foregroundAppName = blockedAppName,
                                shouldShowPill = userPrefs.floatingBreakTimerEnabled,
                                darkThemeOverride = userPrefs.isDarkMode,
                                amoledMode = userPrefs.amoledModeEnabled,
                                pomodoroTheme = userPrefs.pomodoroTheme,
                                themeStyle = userPrefs.themeStyle
                            )
                        } else {
                            BlockOverlayManager.hideAwarenessPill()
                            val appName = resolveAppNameCached(blockedPkg)
                            val quote = if (userPrefs.showQuoteOnBlock) {
                                QuoteProvider.getQuoteForDate()
                            } else {
                                null
                            }
                            val activeMascot = if (userPrefs.showMascotOnBlocker) {
                                cachedActiveMascot
                            } else {
                                null
                            }

                            val persistedAfterBack =
                                BlockOverlayManager.lastExplicitDismissPackage == blockedPkg &&
                                    BlockOverlayManager.lastExplicitDismissEpochMillis > 0L &&
                                    (now - BlockOverlayManager.lastExplicitDismissEpochMillis) in 600L..12_000L &&
                                    usageSignal.lastBlockedBackgroundTimestamp <= BlockOverlayManager.lastExplicitDismissEpochMillis

                            val keepFloatingFlag = persistedAfterBack ||
                                (BlockOverlayManager.isShowing.value && BlockOverlayManager.currentPackage == blockedPkg && persistedAfterBack)

                            BlockOverlayManager.show(
                                context = this@AppBlockerService,
                                packageName = blockedPkg,
                                appName = appName,
                                quoteText = quote?.text ?: "",
                                quoteAuthor = quote?.author ?: "",
                                showQuote = userPrefs.showQuoteOnBlock && quote != null,
                                allowEmergencyPass = userPrefs.emergencyPassEnabled,
                                emergencyPassMinutes = userPrefs.emergencyPassMinutes,
                                floatingBreakTimerEnabled = userPrefs.floatingBreakTimerEnabled,
                                isFloatingWindow = keepFloatingFlag,
                                mascot = activeMascot,
                                darkThemeOverride = userPrefs.isDarkMode,
                                amoledMode = userPrefs.amoledModeEnabled,
                                pomodoroTheme = userPrefs.pomodoroTheme,
                                themeStyle = userPrefs.themeStyle,
                                reducedMotionOverride = userPrefs.reducedMotionOverride || cachedSystemAnimatorOff
                            )
                        }
                    } else {
                        if (usageSignal.activeBlockedPackage == null &&
                            BlockOverlayManager.lastExplicitDismissEpochMillis > 0L &&
                            usageSignal.lastBlockedBackgroundTimestamp > BlockOverlayManager.lastExplicitDismissEpochMillis
                        ) {
                            BlockOverlayManager.clearExplicitDismissTracking()
                        }
                        if (BlockOverlayManager.isShowing.value) {
                            if (nonBlockedFirstSeenMillis == 0L) {
                                nonBlockedFirstSeenMillis = now
                            } else if (now - nonBlockedFirstSeenMillis >= 450L) {
                                nonBlockedFirstSeenMillis = 0L
                                BlockOverlayManager.hide()
                            }
                        } else {
                            nonBlockedFirstSeenMillis = 0L
                        }

                        val trackedSocialVisible =
                            userPrefs.floatingBreakTimerEnabled &&
                                (BlockOverlayManager.isEmergencyPassActive() ||
                                    SocialAwarenessTracker.isTrackedSocialPackage(visibleForegroundPkg))

                        BlockOverlayManager.syncForegroundAwareness(
                            context = this@AppBlockerService,
                            foregroundPackage = visibleForegroundPkg,
                            foregroundAppName = resolvedVisibleName,
                            shouldShowPill = trackedSocialVisible,
                            darkThemeOverride = userPrefs.isDarkMode,
                            amoledMode = userPrefs.amoledModeEnabled,
                            pomodoroTheme = userPrefs.pomodoroTheme,
                            themeStyle = userPrefs.themeStyle
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("AppBlockerService", "Error in monitor loop", e)
                }

                delay(150L)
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
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        monitorJob?.cancel()
        serviceScope.cancel()
        BlockOverlayManager.clearCloseWindowGrace()
        BlockOverlayManager.hideAwarenessPill()
        BlockOverlayManager.hide()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2003
        private val DEFAULT_HOME_PACKAGES = setOf(
            "com.oppo.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher"
        )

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
