package com.drnitz.youcan.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.drnitz.youcan.MainActivity
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.repository.ReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val app = context.applicationContext as? YoucanApplication ?: return
            val reminderRepository = ReminderRepository(app, app.database.reminderDao(), app.database.dailyPlanDao())
            val planRepository = com.drnitz.youcan.data.repository.PlanRepository(app, app.database.dailyPlanDao(), app.database.reminderDao())
            val countdownRepository = com.drnitz.youcan.data.repository.CountdownRepository(app, app.database.countdownDao())

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    reminderRepository.rescheduleAllEnabledReminders()
                    planRepository.rescheduleAllReminders()
                    countdownRepository.rescheduleAllCountdowns()
                    com.drnitz.youcan.widget.WidgetUpdateHelper.updateAllNow(app)
                    com.drnitz.youcan.widget.WidgetUpdateHelper.scheduleAllWidgetSync(app)
                    try {
                        val userPrefs = app.preferences.userPreferencesFlow.first()
                        if (userPrefs.appBlockerEnabled &&
                            !userPrefs.blockDuringFocusOnly &&
                            PermissionHelper.hasOverlayPermission(app) &&
                            PermissionHelper.hasUsageStatsPermission(app) &&
                            PermissionHelper.hasNotificationPermission(app)
                        ) {
                            postShieldResumeNotification(app)
                        }
                    } catch (_: Exception) {}
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun postShieldResumeNotification(context: Context) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            SHIELD_BOOT_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, YoucanApplication.CHANNEL_BLOCKER_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Focus Shield Ready")
            .setContentText("Tap to resume app shielding after device restart")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            manager.notify(SHIELD_BOOT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {}
    }

    companion object {
        private const val SHIELD_BOOT_NOTIFICATION_ID = 2004
    }
}
