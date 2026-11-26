package com.drnitz.youcan

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.drnitz.youcan.core.sound.SoundEffectManager
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.service.blocker.AppBlockerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class YoucanApplication : Application() {

    lateinit var database: YoucanDatabase
        private set

    lateinit var preferences: AppPreferences
        private set

    lateinit var soundEffectManager: SoundEffectManager
        private set

    lateinit var ambientAudioEngine: com.drnitz.youcan.core.sound.AmbientAudioEngine
        private set

    lateinit var backupRepository: com.drnitz.youcan.data.repository.BackupRepository
        private set

    lateinit var voiceModelManager: com.drnitz.youcan.core.ai.VoiceModelManager
        private set

    lateinit var liveWallpaperManager: com.drnitz.youcan.core.backgrounds.LiveWallpaperManager
        private set

    lateinit var mascotModelManager: com.drnitz.youcan.core.ai.MascotModelManager
        private set

    lateinit var mascotRepository: com.drnitz.youcan.data.repository.MascotRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = YoucanDatabase.getInstance(this)
        preferences = AppPreferences(this)
        soundEffectManager = SoundEffectManager(this)
        ambientAudioEngine = com.drnitz.youcan.core.sound.AmbientAudioEngine()
        backupRepository = com.drnitz.youcan.data.repository.BackupRepository(database)
        voiceModelManager = com.drnitz.youcan.core.ai.VoiceModelManager(this, preferences)
        liveWallpaperManager = com.drnitz.youcan.core.backgrounds.LiveWallpaperManager(this, preferences)
        mascotModelManager = com.drnitz.youcan.core.ai.MascotModelManager(this)
        mascotRepository = com.drnitz.youcan.data.repository.MascotRepository(
            this,
            database.mascotDao(),
            preferences
        )
        com.drnitz.youcan.service.timer.TimerStateManager.init(this)
        com.drnitz.youcan.widget.WidgetUpdateHelper.scheduleAllWidgetSync(this)

        createNotificationChannels()

        // Ensure prebuilt mascot is seeded and auto-start distraction shield if enabled
        CoroutineScope(Dispatchers.Default).launch {
            try {
                mascotRepository.ensurePrebuiltSeeded()
                preferences.applyBlockerDefaultsMigrationIfNeeded()
                val userPrefs = preferences.userPreferencesFlow.first()
                if (userPrefs.appBlockerEnabled &&
                    PermissionHelper.hasOverlayPermission(this@YoucanApplication) &&
                    PermissionHelper.hasUsageStatsPermission(this@YoucanApplication)
                ) {
                    AppBlockerService.start(this@YoucanApplication)
                }
            } catch (_: Exception) {}
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Focus Timer Channel
            val timerChannel = NotificationChannel(
                CHANNEL_TIMER_ID,
                getString(R.string.channel_timer_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_timer_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }

            // Phase End Alert Channel
            val alertChannel = NotificationChannel(
                CHANNEL_ALERT_ID,
                "Timer Phase Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a focus or break interval completes"
                enableVibration(true)
            }

            // Study Reminders Channel
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS_ID,
                getString(R.string.channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_reminders_desc)
                enableVibration(true)
            }

            // Overlay Service Channel
            val overlayChannel = NotificationChannel(
                CHANNEL_OVERLAY_ID,
                getString(R.string.channel_overlay_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = getString(R.string.channel_overlay_desc)
                setShowBadge(false)
            }

            // Distraction Blocker Channel
            val blockerChannel = NotificationChannel(
                CHANNEL_BLOCKER_ID,
                "Distraction Blocker Shield",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Monitors foreground apps to block distracting apps during study"
                setShowBadge(false)
            }

            notificationManager.createNotificationChannels(
                listOf(timerChannel, alertChannel, reminderChannel, overlayChannel, blockerChannel)
            )
        }
    }

    companion object {
        const val CHANNEL_TIMER_ID = "youcan_timer_channel"
        const val CHANNEL_ALERT_ID = "youcan_alert_channel"
        const val CHANNEL_REMINDERS_ID = "youcan_reminders_channel"
        const val CHANNEL_OVERLAY_ID = "youcan_overlay_channel"
        const val CHANNEL_BLOCKER_ID = "youcan_blocker_channel"

        lateinit var instance: YoucanApplication
            private set
    }
}
