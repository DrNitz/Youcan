package com.drnitz.youcan.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.drnitz.youcan.receiver.WidgetSyncReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

object WidgetUpdateHelper {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val MIDNIGHT_REQUEST_CODE = 94021
    private const val HOURLY_REQUEST_CODE = 94022
    private const val PERIODIC_WORK_NAME = "youcan_widget_periodic_sync"
    private val nonceCounter = AtomicLong(1L)

    val SYNC_TICK_KEY = longPreferencesKey("widget_sync_tick")
    val syncVersion = MutableStateFlow(0L)

    private suspend fun safeUpdate(appContext: Context, widget: GlanceAppWidget) {
        try {
            val glanceManager = GlanceAppWidgetManager(appContext)
            val glanceIds = glanceManager.getGlanceIds(widget.javaClass)
            if (glanceIds.isEmpty()) return
            // Use wall-clock time + monotonic counter so SYNC_TICK_KEY never collides across process restarts.
            val candidateTick = maxOf(System.currentTimeMillis(), nonceCounter.incrementAndGet())
            for (glanceId in glanceIds) {
                try {
                    updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                        val prev = prefs[SYNC_TICK_KEY] ?: 0L
                        prefs.toMutablePreferences().apply {
                            this[SYNC_TICK_KEY] = maxOf(prev + 1L, candidateTick)
                        }
                    }
                    widget.update(appContext, glanceId)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun updateWidgetsNow(context: Context, vararg widgets: GlanceAppWidget) {
        val appContext = context.applicationContext
        syncVersion.value = syncVersion.value + 1L
        coroutineScope {
            widgets.map { widget ->
                async(Dispatchers.IO) {
                    safeUpdate(appContext, widget)
                }
            }.awaitAll()
        }
    }

    suspend fun updateAllNow(context: Context) {
        updateWidgetsNow(
            context,
            YoucanGlanceWidget(),
            TasksGlanceWidget(),
            CountdownGlanceWidget(),
            StreakGlanceWidget(),
            RemindersGlanceWidget(),
            DashboardGlanceWidget(),
            AnalyticsGlanceWidget(),
            QuoteGlanceWidget(),
            UsageGlanceWidget()
        )
    }

    fun updateTaskWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                TasksGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateCountdownWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                CountdownGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateReminderWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                RemindersGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateStreakWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                StreakGlanceWidget(),
                AnalyticsGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateAnalyticsWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                AnalyticsGlanceWidget(),
                StreakGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateUsageWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                UsageGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateQuoteWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateWidgetsNow(
                appContext,
                QuoteGlanceWidget(),
                DashboardGlanceWidget(),
                YoucanGlanceWidget()
            )
        }
    }

    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateAllNow(appContext)
        }
    }

    fun scheduleMidnightRefresh(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextMidnightMillis = LocalDate.now()
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 5_000L

        val intent = Intent(appContext, WidgetSyncReceiver::class.java).apply {
            action = WidgetSyncReceiver.ACTION_MIDNIGHT_REFRESH
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrInexactAlarm(alarmManager, nextMidnightMillis, pendingIntent)
    }

    fun scheduleHourlyRefresh(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextHourMillis = ZonedDateTime.now(ZoneId.systemDefault())
            .truncatedTo(ChronoUnit.HOURS)
            .plusHours(1)
            .toInstant()
            .toEpochMilli() + 2_000L

        val intent = Intent(appContext, WidgetSyncReceiver::class.java).apply {
            action = WidgetSyncReceiver.ACTION_HOURLY_REFRESH
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            HOURLY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrInexactAlarm(alarmManager, nextHourMillis, pendingIntent)
    }

    private fun scheduleExactOrInexactAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            when {
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    }
                }
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
                else -> {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            }
        } catch (_: SecurityException) {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun ensurePeriodicWorkScheduled(context: Context) {
        try {
            val appContext = context.applicationContext
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Exception) {
        }
    }

    fun scheduleAllWidgetSync(context: Context) {
        scheduleHourlyRefresh(context)
        scheduleMidnightRefresh(context)
        ensurePeriodicWorkScheduled(context)
    }

    fun cleanupWidgetPrefs(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val sp = context.getSharedPreferences("youcan_widget_prefs", Context.MODE_PRIVATE)
        val editor = sp.edit()
        for (appWidgetId in appWidgetIds) {
            if (appWidgetId <= 0) continue
            editor.remove("widget_${appWidgetId}_layout_mode")
            editor.remove("widget_${appWidgetId}_comp1")
            editor.remove("widget_${appWidgetId}_comp2")
            editor.remove("widget_${appWidgetId}_theme")
            editor.remove("widget_${appWidgetId}_countdown_style")
            editor.remove("widget_${appWidgetId}_schedule_style")
            editor.remove("widget_${appWidgetId}_quote_style")
            editor.remove("widget_${appWidgetId}_transparency")
            editor.remove("quote_index_$appWidgetId")
            editor.remove("countdown_index_$appWidgetId")
        }
        editor.apply()
    }
}
