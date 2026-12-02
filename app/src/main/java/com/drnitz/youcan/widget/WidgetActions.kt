package com.drnitz.youcan.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.data.preferences.UserPreferences
import kotlinx.coroutines.flow.firstOrNull

val TaskIdActionKey = ActionParameters.Key<Long>("task_id")
val ReminderIdActionKey = ActionParameters.Key<Long>("reminder_id")
val MinutesActionKey = ActionParameters.Key<Int>("minutes")
val GlanceKeyActionKey = ActionParameters.Key<String>("glance_key")
val AppWidgetIdActionKey = ActionParameters.Key<Int>("app_widget_id")
val UriActionKey = ActionParameters.Key<String>("deep_link_uri")

class OpenDeepLinkActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val uriStr = parameters[UriActionKey] ?: "youcan://home"
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(uriStr)).apply {
            setClass(context, com.drnitz.youcan.MainActivity::class.java)
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }
}

class ToggleTaskActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TaskIdActionKey] ?: return
        val app = context.applicationContext as? YoucanApplication ?: return
        val repo = com.drnitz.youcan.data.repository.PlanRepository(context, app.database.dailyPlanDao(), app.database.reminderDao())
        repo.togglePlanCompletion(taskId)
        WidgetUpdateHelper.updateWidgetsNow(
            context,
            TasksGlanceWidget(),
            DashboardGlanceWidget(),
            YoucanGlanceWidget()
        )
    }
}

class ToggleReminderActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val reminderId = parameters[ReminderIdActionKey] ?: return
        val app = context.applicationContext as? YoucanApplication ?: return
        val repo = com.drnitz.youcan.data.repository.ReminderRepository(context, app.database.reminderDao(), app.database.dailyPlanDao())
        repo.toggleReminder(reminderId)
        WidgetUpdateHelper.updateWidgetsNow(
            context,
            RemindersGlanceWidget(),
            DashboardGlanceWidget(),
            YoucanGlanceWidget()
        )
    }
}

class CycleQuoteActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? YoucanApplication
        val userPrefs = app?.preferences?.userPreferencesFlow?.firstOrNull() ?: UserPreferences()
        val sourceMode = WidgetHelpers.getQuoteSourceMode(context)
        val activeMantras = runCatching {
            app?.database?.userMantraDao()?.getAllMantrasSync()?.filter { it.isActive } ?: emptyList()
        }.getOrDefault(emptyList())
        val favoriteQuotes = if (sourceMode == QuoteSourceMode.FAVORITES_ONLY) {
            runCatching { app?.database?.favoriteQuoteDao()?.getAllFavoritesSync() ?: emptyList() }.getOrDefault(emptyList())
        } else emptyList()
        val pool = WidgetHelpers.buildQuotePool(
            category = userPrefs.quoteCategory,
            activeMantras = activeMantras,
            favoriteQuotes = favoriteQuotes,
            sourceMode = sourceMode
        )
        WidgetHelpers.advanceSyncedQuoteIndex(
            context = context,
            category = userPrefs.quoteCategory,
            totalQuotes = pool.size
        )
        WidgetUpdateHelper.updateWidgetsNow(
            context,
            QuoteGlanceWidget(),
            DashboardGlanceWidget(),
            YoucanGlanceWidget()
        )
    }
}

class CycleCountdownActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val glanceKey = parameters[GlanceKeyActionKey] ?: glanceId.toString()
        val appWidgetId = parameters[AppWidgetIdActionKey]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
        val sp = context.getSharedPreferences("youcan_widget_prefs", Context.MODE_PRIVATE)
        val app = context.applicationContext as? YoucanApplication
        val count = try {
            app?.database?.countdownDao()?.getAllUpcomingCountdownsSync(System.currentTimeMillis())?.size ?: 0
        } catch (_: Exception) {
            0
        }
        val currentIndex = WidgetHelpers.resolveCountdownIndex(sp, appWidgetId, glanceKey, count)
        val nextIndex = if (count > 0) (currentIndex + 1) % count else 0
        val editor = sp.edit().putInt("countdown_index_$glanceKey", nextIndex)
        if (appWidgetId > 0) {
            editor.putInt("countdown_index_$appWidgetId", nextIndex)
        }
        editor.apply()
        WidgetUpdateHelper.updateWidgetsNow(
            context,
            CountdownGlanceWidget(),
            DashboardGlanceWidget(),
            YoucanGlanceWidget()
        )
    }
}

class RefreshAllWidgetsActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetHelpers.recordSyncTimestamp(context)
        WidgetUpdateHelper.updateAllNow(context)
        WidgetUpdateHelper.scheduleAllWidgetSync(context)
    }
}

class QuickLogStreakActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? YoucanApplication ?: return
        val minutes = parameters[MinutesActionKey] ?: 30
        val now = System.currentTimeMillis()
        val durationSeconds = minutes * 60
        try {
            app.database.sessionDao().insertSession(
                com.drnitz.youcan.data.local.entity.FocusSessionEntity(
                    startTime = now - (durationSeconds * 1000L),
                    endTime = now,
                    durationSeconds = durationSeconds,
                    subject = "General Study",
                    note = "Quick logged +${minutes}m from widget",
                    isCompleted = true,
                    isManual = true
                )
            )
            WidgetUpdateHelper.updateWidgetsNow(
                context,
                StreakGlanceWidget(),
                AnalyticsGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        } catch (_: Exception) {
        }
    }
}
