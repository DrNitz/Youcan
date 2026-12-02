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
import kotlinx.coroutines.launch

class ExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        val linkedPlanId = intent.getLongExtra(EXTRA_LINKED_PLAN_ID, 0L)
        val title = intent.getStringExtra(EXTRA_REMINDER_TITLE) ?: "Scheduled Study Session"
        val isCountdownLegacy = intent.getBooleanExtra(EXTRA_IS_COUNTDOWN, false)
        val alarmType = intent.getStringExtra(EXTRA_ALARM_TYPE)
            ?: if (isCountdownLegacy) TYPE_COUNTDOWN else TYPE_REMINDER

        val destinationUri = when (alarmType) {
            TYPE_COUNTDOWN -> "youcan://countdowns"
            TYPE_TASK -> "youcan://tasks"
            else -> if (linkedPlanId > 0L) "youcan://tasks" else "youcan://reminders/$reminderId"
        }
        val channelTitle = when (alarmType) {
            TYPE_COUNTDOWN -> "Exam & Deadline Alert"
            TYPE_TASK -> "Task Reminder"
            else -> "Study Reminder"
        }

        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            when (alarmType) {
                TYPE_COUNTDOWN -> countdownRequestCode(reminderId, 0)
                TYPE_TASK -> taskRequestCode(reminderId)
                else -> reminderRequestCode(reminderId)
            }
        )

        if (PermissionHelper.hasNotificationPermission(context)) {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = android.net.Uri.parse(destinationUri)
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, YoucanApplication.CHANNEL_REMINDERS_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(channelTitle)
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                notificationManager?.notify(notificationId, notification)
            } catch (_: SecurityException) {
                // Notification permission revoked by user
            }
        }

        if (alarmType == TYPE_REMINDER && reminderId > 0L) {
            val app = context.applicationContext as? YoucanApplication ?: return
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    ReminderRepository(app, app.database.reminderDao())
                        .rescheduleRecurringReminderAfterFire(reminderId)
                } catch (_: Exception) {
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_LINKED_PLAN_ID = "linked_plan_id"
        const val EXTRA_REMINDER_TITLE = "reminder_title"
        const val EXTRA_IS_COUNTDOWN = "is_countdown"
        const val EXTRA_ALARM_TYPE = "alarm_type"
        const val EXTRA_NOTIFICATION_ID = "notification_id"

        const val TYPE_REMINDER = "reminder"
        const val TYPE_TASK = "task"
        const val TYPE_COUNTDOWN = "countdown"

        fun reminderRequestCode(id: Long): Int =
            10_000 + ((id and 0x7FFF_FFFFL) % 80_000L).toInt()

        fun taskRequestCode(id: Long): Int =
            100_000 + ((id and 0x7FFF_FFFFL) % 80_000L).toInt()

        fun countdownRequestCode(itemId: Long, offsetMinutes: Int): Int {
            val hash = "${itemId}_${offsetMinutes}".hashCode() and 0x7FFF_FFFF
            return 200_000 + (hash % 1_800_000)
        }
    }
}
