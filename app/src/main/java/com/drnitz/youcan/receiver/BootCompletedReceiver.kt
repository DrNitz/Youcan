package com.drnitz.youcan.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.drnitz.youcan.YoucanApplication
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
            val reminderRepository = ReminderRepository(app, app.database.reminderDao())
            val planRepository = com.drnitz.youcan.data.repository.PlanRepository(app, app.database.dailyPlanDao())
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
                            com.drnitz.youcan.core.util.PermissionHelper.hasOverlayPermission(context) &&
                            com.drnitz.youcan.core.util.PermissionHelper.hasUsageStatsPermission(context)
                        ) {
                            com.drnitz.youcan.service.blocker.AppBlockerService.start(context)
                        }
                    } catch (_: Exception) {}
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
