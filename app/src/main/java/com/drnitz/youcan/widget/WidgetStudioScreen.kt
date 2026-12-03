package com.drnitz.youcan.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.designsystem.CompactCardShape
import com.drnitz.youcan.core.designsystem.StandardCardShape
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.data.repository.ReminderRepository
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.StreakData
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class WidgetPreset(
    val id: String,
    val name: String,
    val description: String,
    val icon: ImageVector,
    val mode: WidgetLayoutMode,
    val comp1: WidgetComponent,
    val comp2: WidgetComponent,
    val recommendedTheme: WidgetBackgroundTheme,
    val recommendedAlpha: Float = 0.96f
)

val WIDGET_PRESETS = listOf(
    WidgetPreset(
        id = "focus_dashboard",
        name = "Matte Bento Split",
        description = "Tasks & Goal Arc (Dark Bento)",
        icon = Icons.Rounded.Dashboard,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.MATTE_BENTO,
        recommendedAlpha = 0.98f
    ),
    WidgetPreset(
        id = "weekly_bars_analytics",
        name = "Weekly Bars",
        description = "7-Day Mon-Sun Pill Chart",
        icon = Icons.Rounded.BarChart,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.ANALYTICS,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.MATTE_BENTO,
        recommendedAlpha = 0.98f
    ),
    WidgetPreset(
        id = "paper_light_tasks",
        name = "Soft Paper Light",
        description = "Light Bento Tasks Checklist",
        icon = Icons.Rounded.CheckCircle,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.WARM_LIGHT_BENTO,
        recommendedAlpha = 0.98f
    ),
    WidgetPreset(
        id = "digital_balance",
        name = "App Cluster Usage",
        description = "Screen Time & Top Apps",
        icon = Icons.Rounded.PhoneAndroid,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.USAGE,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.CHARCOAL,
        recommendedAlpha = 0.96f
    ),
    WidgetPreset(
        id = "milestones_streaks",
        name = "Retro Countdown",
        description = "Calendar Countdown & Streak",
        icon = Icons.Rounded.Event,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.COUNTDOWN,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.NAVY,
        recommendedAlpha = 0.95f
    ),
    WidgetPreset(
        id = "mindful_milestone",
        name = "Wisdom & Countdown",
        description = "Quotes & Exam Milestone",
        icon = Icons.Rounded.Lightbulb,
        mode = WidgetLayoutMode.COMBO_VERTICAL,
        comp1 = WidgetComponent.QUOTE,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.WARM_EARTH,
        recommendedAlpha = 0.95f
    ),
    WidgetPreset(
        id = "frosted_focus",
        name = "Frosted Agenda",
        description = "Translucent Tasks & Deadlines",
        icon = Icons.Rounded.Tune,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.FROSTED_GLASS,
        recommendedAlpha = 0.70f
    ),
    WidgetPreset(
        id = "pure_streak",
        name = "AMOLED Arc",
        description = "Pitch Black Goal Dial",
        icon = Icons.Rounded.LocalFireDepartment,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.STREAK,
        comp2 = WidgetComponent.TASKS,
        recommendedTheme = WidgetBackgroundTheme.AMOLED,
        recommendedAlpha = 1.0f
    ),
    WidgetPreset(
        id = "study_reminders",
        name = "Study Reminders",
        description = "Quick ON/OFF Alarms",
        icon = Icons.Rounded.NotificationsActive,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.REMINDERS,
        comp2 = WidgetComponent.TASKS,
        recommendedTheme = WidgetBackgroundTheme.FOREST,
        recommendedAlpha = 0.95f
    )
)

fun componentIcon(comp: WidgetComponent): ImageVector = when (comp) {
    WidgetComponent.TASKS -> Icons.Rounded.CheckCircle
    WidgetComponent.REMINDERS -> Icons.Rounded.NotificationsActive
    WidgetComponent.COUNTDOWN -> Icons.Rounded.Event
    WidgetComponent.STREAK -> Icons.Rounded.LocalFireDepartment
    WidgetComponent.QUOTE -> Icons.Rounded.FormatQuote
    WidgetComponent.USAGE -> Icons.Rounded.PhoneAndroid
    WidgetComponent.ANALYTICS -> Icons.Rounded.BarChart
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStudioScreen(
    appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    isConfigActivity: Boolean = false,
    onBack: (() -> Unit)? = null,
    onSavedAndPlaced: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val app = remember(context) { context.applicationContext as? YoucanApplication }
    val db = app?.database
    val sp = remember { context.getSharedPreferences("youcan_widget_prefs", Context.MODE_PRIVATE) }
    val validWidgetId = appWidgetId > 0

    val receiverClassName = remember(appWidgetId) {
        if (validWidgetId) {
            runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className }.getOrNull()
        } else null
    }
    val widgetBinding = remember(receiverClassName) {
        WidgetHelpers.glanceWidgetForReceiverClass(receiverClassName)
    }
    val lockedPresetComp = remember(receiverClassName) {
        when (receiverClassName) {
            TasksWidgetReceiver::class.java.name -> WidgetComponent.TASKS
            RemindersWidgetReceiver::class.java.name -> WidgetComponent.REMINDERS
            CountdownWidgetReceiver::class.java.name -> WidgetComponent.COUNTDOWN
            StreakWidgetReceiver::class.java.name -> WidgetComponent.STREAK
            AnalyticsWidgetReceiver::class.java.name -> WidgetComponent.ANALYTICS
            QuoteWidgetReceiver::class.java.name -> WidgetComponent.QUOTE
            UsageWidgetReceiver::class.java.name -> WidgetComponent.USAGE
            else -> null
        }
    }

    val initialLayoutMode = remember {
        when {
            widgetBinding.isPreset -> WidgetLayoutMode.SINGLE
            receiverClassName == DashboardWidgetReceiver::class.java.name -> {
                val key = if (validWidgetId) "widget_${appWidgetId}_layout_mode" else "widget_layout_mode"
                val saved = sp.getString(key, null) ?: sp.getString("widget_layout_mode", WidgetLayoutMode.COMBO_HORIZONTAL.name)
                runCatching { WidgetLayoutMode.valueOf(saved ?: WidgetLayoutMode.COMBO_HORIZONTAL.name) }
                    .getOrDefault(WidgetLayoutMode.COMBO_HORIZONTAL)
            }
            else -> {
                val key = if (validWidgetId) "widget_${appWidgetId}_layout_mode" else "widget_layout_mode"
                val saved = sp.getString(key, null) ?: sp.getString("widget_layout_mode", WidgetLayoutMode.SINGLE.name)
                runCatching { WidgetLayoutMode.valueOf(saved ?: WidgetLayoutMode.SINGLE.name) }.getOrDefault(WidgetLayoutMode.SINGLE)
            }
        }
    }

    val initialComp1 = remember {
        lockedPresetComp ?: run {
            val key = if (validWidgetId) "widget_${appWidgetId}_comp1" else "widget_comp1"
            val saved = sp.getString(key, null) ?: sp.getString("widget_comp1", null) ?: sp.getString("widget_type", WidgetComponent.TASKS.name)
            runCatching { WidgetComponent.valueOf(saved ?: WidgetComponent.TASKS.name) }.getOrDefault(WidgetComponent.TASKS)
        }
    }

    val initialComp2 = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_comp2" else "widget_comp2"
        val fallback = if (receiverClassName == DashboardWidgetReceiver::class.java.name) WidgetComponent.STREAK.name else WidgetComponent.COUNTDOWN.name
        val saved = sp.getString(key, null) ?: sp.getString("widget_comp2", fallback)
        runCatching { WidgetComponent.valueOf(saved ?: fallback) }.getOrDefault(WidgetComponent.STREAK)
    }

    val initialTheme = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_theme" else "widget_theme"
        val saved = sp.getString(key, null) ?: sp.getString("widget_theme", null)
        if (saved != null) {
            runCatching { WidgetBackgroundTheme.valueOf(saved) }.getOrDefault(WidgetBackgroundTheme.MATTE_BENTO)
        } else if (sp.getBoolean("widget_amoled", false)) {
            WidgetBackgroundTheme.AMOLED
        } else {
            WidgetBackgroundTheme.MATTE_BENTO
        }
    }

    val initialAlpha = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_transparency" else "widget_transparency"
        sp.getFloat(key, sp.getFloat("widget_transparency", initialTheme.defaultAlpha)).coerceIn(0.25f, 1.0f)
    }

    val initialCountdownStyle = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_countdown_style" else "widget_countdown_style"
        val saved = sp.getString(key, null) ?: sp.getString("widget_countdown_style", null)
        runCatching { CountdownWidgetStyle.valueOf(saved ?: CountdownWidgetStyle.RETRO_CALENDAR.name) }
            .getOrDefault(CountdownWidgetStyle.RETRO_CALENDAR)
    }

    val initialScheduleStyle = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_schedule_style" else "widget_schedule_style"
        val saved = sp.getString(key, null) ?: sp.getString("widget_schedule_style", null)
        runCatching { ScheduleWidgetStyle.valueOf(saved ?: ScheduleWidgetStyle.TIMELINE_AXIS.name) }
            .getOrDefault(ScheduleWidgetStyle.TIMELINE_AXIS)
    }

    val initialQuoteStyle = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_quote_style" else "widget_quote_style"
        val saved = sp.getString(key, null) ?: sp.getString("widget_quote_style", null)
        runCatching { QuoteWidgetStyle.valueOf(saved ?: QuoteWidgetStyle.EDITORIAL_CARD.name) }
            .getOrDefault(QuoteWidgetStyle.EDITORIAL_CARD)
    }

    var layoutModeName by rememberSaveable { mutableStateOf(initialLayoutMode.name) }
    var comp1Name by rememberSaveable { mutableStateOf(initialComp1.name) }
    var comp2Name by rememberSaveable { mutableStateOf(initialComp2.name) }
    var selectedThemeName by rememberSaveable { mutableStateOf(initialTheme.name) }
    var countdownStyleName by rememberSaveable { mutableStateOf(initialCountdownStyle.name) }
    var scheduleStyleName by rememberSaveable { mutableStateOf(initialScheduleStyle.name) }
    var quoteStyleName by rememberSaveable { mutableStateOf(initialQuoteStyle.name) }
    var transparency by rememberSaveable { mutableFloatStateOf(initialAlpha) }
    var useSampleData by rememberSaveable { mutableStateOf(false) }

    val layoutMode = WidgetLayoutMode.entries.firstOrNull { it.name == layoutModeName } ?: initialLayoutMode
    val comp1 = WidgetComponent.entries.firstOrNull { it.name == comp1Name } ?: initialComp1
    val comp2 = WidgetComponent.entries.firstOrNull { it.name == comp2Name } ?: initialComp2
    val selectedTheme = WidgetBackgroundTheme.entries.firstOrNull { it.name == selectedThemeName } ?: initialTheme
    val countdownStyle = CountdownWidgetStyle.entries.firstOrNull { it.name == countdownStyleName } ?: initialCountdownStyle
    val scheduleStyle = ScheduleWidgetStyle.entries.firstOrNull { it.name == scheduleStyleName } ?: initialScheduleStyle
    val quoteStyle = QuoteWidgetStyle.entries.firstOrNull { it.name == quoteStyleName } ?: initialQuoteStyle

    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val weekStartMillis = remember(today) {
        today.minusDays(today.dayOfWeek.value.toLong() - 1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val userPrefs by remember(app) {
        app?.preferences?.userPreferencesFlow ?: flowOf(UserPreferences())
    }.collectAsStateWithLifecycle(initialValue = UserPreferences())

    val liveTasks by remember(db, today) {
        db?.dailyPlanDao()?.getPlansForDay(today.toEpochDay()) ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val liveReminders by remember(db) {
        db?.reminderDao()?.getAllReminders() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val allCountdowns by remember(db) {
        db?.countdownDao()?.getAllCountdowns() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val upcomingLiveCountdowns = remember(allCountdowns) {
        val now = System.currentTimeMillis()
        allCountdowns.filter { it.targetEpochMillis >= now }.sortedBy { it.targetEpochMillis }
    }

    val liveStreakData by remember(db, userPrefs.dailyStudyGoalMinutes) {
        if (db != null) {
            StreakRepository(db.sessionDao(), db.streakFreezeDao()).observeStreakData(userPrefs.dailyStudyGoalMinutes)
        } else {
            flowOf(StreakData())
        }
    }.collectAsStateWithLifecycle(initialValue = StreakData())

    val weekSessions by remember(db, weekStartMillis) {
        db?.sessionDao()?.getSessionsBetween(weekStartMillis, Long.MAX_VALUE) ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val allMantras by remember(db) {
        db?.userMantraDao()?.getAllMantras() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val allFavorites by remember(db) {
        db?.favoriteQuoteDao()?.getAllFavorites() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val activeMantras = remember(allMantras) { allMantras.filter { it.isActive } }
    val quoteSyncRev by WidgetHelpers.syncedQuoteRevision.collectAsStateWithLifecycle()
    val quoteSourceMode = remember(quoteSyncRev) { WidgetHelpers.getQuoteSourceMode(context) }
    val liveQuotePool = remember(userPrefs.quoteCategory, activeMantras, allFavorites, quoteSourceMode) {
        WidgetHelpers.buildQuotePool(
            category = userPrefs.quoteCategory,
            activeMantras = activeMantras,
            favoriteQuotes = allFavorites,
            sourceMode = quoteSourceMode
        )
    }
    val liveQuoteIndex = remember(userPrefs.quoteCategory, liveQuotePool.size, quoteSyncRev) {
        WidgetHelpers.getSyncedQuoteIndex(
            context = context,
            category = userPrefs.quoteCategory,
            totalQuotes = liveQuotePool.size,
            today = today
        )
    }

    var hasUsagePermission by remember { mutableStateOf(PermissionHelper.hasUsageStatsPermission(context)) }
    var liveUsageMins by remember { mutableStateOf(0L) }
    var liveTopDistractingApp by remember { mutableStateOf("") }
    var liveTopApps by remember { mutableStateOf<List<AppUsageInfo>>(emptyList()) }

    LaunchedEffect(db, today, comp1, comp2, useSampleData) {
        if (!useSampleData && db != null && (comp1 == WidgetComponent.USAGE || comp2 == WidgetComponent.USAGE)) {
            val granted = PermissionHelper.hasUsageStatsPermission(context)
            hasUsagePermission = granted
            if (granted) {
                runCatching {
                    val list = UsageRepository(context, db.distractingAppDao(), SessionRepository(db.sessionDao()))
                        .getUsageForDay(today)
                    liveUsageMins = list.sumOf { it.totalTimeMillis } / 60_000L
                    liveTopDistractingApp = list.firstOrNull { it.isDistracting }?.appName ?: ""
                    liveTopApps = list.sortedByDescending { it.totalTimeMillis }.take(4)
                }
            }
        }
    }

    val previewCountdownIndex = remember(appWidgetId, upcomingLiveCountdowns.size) {
        WidgetHelpers.resolveCountdownIndex(sp, appWidgetId, "", upcomingLiveCountdowns.size)
    }

    val livePreviewState = remember(
        liveTasks,
        liveReminders,
        upcomingLiveCountdowns,
        previewCountdownIndex,
        liveStreakData,
        weekSessions,
        hasUsagePermission,
        liveUsageMins,
        liveTopDistractingApp,
        liveTopApps,
        userPrefs.quoteCategory,
        liveQuotePool,
        liveQuoteIndex
    ) {
        LivePreviewState(
            tasks = WidgetHelpers.prioritizeTasksForWidget(liveTasks),
            reminders = WidgetHelpers.prioritizeRemindersForWidget(liveReminders),
            countdowns = upcomingLiveCountdowns,
            countdownIndex = previewCountdownIndex,
            streakData = liveStreakData,
            weekTotalMinutes = weekSessions.sumOf { it.durationSeconds } / 60,
            weekCompletedCount = weekSessions.count { it.isCompleted },
            weeklyDayMinutes = WidgetHelpers.computeWeeklyDayMinutes(weekSessions, today, zone),
            hasUsagePermission = hasUsagePermission,
            usageTotalMins = liveUsageMins,
            topDistractingApp = liveTopDistractingApp,
            topApps = liveTopApps,
            quoteCategory = userPrefs.quoteCategory,
            quotePool = liveQuotePool,
            quoteIndex = liveQuoteIndex
        )
    }

    fun saveConfiguration(andPin: Boolean = false) {
        val editor = sp.edit()
        if (validWidgetId) {
            editor.putString("widget_${appWidgetId}_theme", selectedTheme.name)
            editor.putFloat("widget_${appWidgetId}_transparency", transparency)
            editor.putString("widget_${appWidgetId}_countdown_style", countdownStyle.name)
            editor.putString("widget_${appWidgetId}_schedule_style", scheduleStyle.name)
            editor.putString("widget_${appWidgetId}_quote_style", quoteStyle.name)
            if (!widgetBinding.isPreset) {
                editor.putString("widget_${appWidgetId}_layout_mode", layoutMode.name)
                editor.putString("widget_${appWidgetId}_comp1", comp1.name)
                editor.putString("widget_${appWidgetId}_comp2", comp2.name)
            }
        }

        if (!widgetBinding.isPreset) {
            editor.putString("widget_layout_mode", layoutMode.name)
            editor.putString("widget_comp1", comp1.name)
            editor.putString("widget_comp2", comp2.name)
            editor.putString("widget_type", comp1.name)
        }
        editor.putString("widget_theme", selectedTheme.name)
        editor.putString("widget_countdown_style", countdownStyle.name)
        editor.putString("widget_schedule_style", scheduleStyle.name)
        editor.putString("widget_quote_style", quoteStyle.name)
        editor.putFloat("widget_transparency", transparency)
        editor.putBoolean("widget_amoled", selectedTheme == WidgetBackgroundTheme.AMOLED)
        if (!validWidgetId) {
            // Global Widget Studio save: clear stale per-widget style/theme overrides so placed widgets reflect the new theme/countdown style.
            val styleSuffixes = listOf("_theme", "_countdown_style", "_schedule_style", "_quote_style", "_transparency")
            for (prefKey in sp.all.keys) {
                if (prefKey.startsWith("widget_") && styleSuffixes.any { prefKey.endsWith(it) } &&
                    prefKey !in setOf("widget_theme", "widget_countdown_style", "widget_schedule_style", "widget_quote_style", "widget_transparency")
                ) {
                    editor.remove(prefKey)
                }
            }
        }
        editor.apply()

        coroutineScope.launch {
            if (validWidgetId) {
                runCatching {
                    val glanceManager = GlanceAppWidgetManager(context)
                    val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                    val glanceEdit = sp.edit()
                        .putString("widget_${glanceId}_theme", selectedTheme.name)
                        .putString("widget_${glanceId}_countdown_style", countdownStyle.name)
                        .putString("widget_${glanceId}_schedule_style", scheduleStyle.name)
                        .putString("widget_${glanceId}_quote_style", quoteStyle.name)
                        .putFloat("widget_${glanceId}_transparency", transparency)
                    if (!widgetBinding.isPreset) {
                        glanceEdit
                            .putString("widget_${glanceId}_layout_mode", layoutMode.name)
                            .putString("widget_${glanceId}_comp1", comp1.name)
                            .putString("widget_${glanceId}_comp2", comp2.name)
                    }
                    glanceEdit.apply()
                }
            }

            WidgetUpdateHelper.updateAllNow(context)
            WidgetUpdateHelper.scheduleAllWidgetSync(context)

            if (andPin) {
                val receiverClass = when {
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.TASKS -> TasksWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.REMINDERS -> RemindersWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.COUNTDOWN -> CountdownWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.STREAK -> StreakWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.ANALYTICS -> AnalyticsWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.QUOTE -> QuoteWidgetReceiver::class.java
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.USAGE -> UsageWidgetReceiver::class.java
                    layoutMode != WidgetLayoutMode.SINGLE -> DashboardWidgetReceiver::class.java
                    else -> YoucanWidgetReceiver::class.java
                }
                val widgetName = when {
                    layoutMode == WidgetLayoutMode.SINGLE -> comp1.displayName
                    else -> "Daily Dashboard"
                }
                WidgetPinningHelper.pinWidget(context, receiverClass, widgetName)
            } else {
                Toast.makeText(context, "Widget style synced", Toast.LENGTH_SHORT).show()
            }
            onSavedAndPlaced?.invoke()
        }
    }

    val mainListState = rememberLazyListState()
    val presetListState = rememberLazyListState()
    val themeListState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isConfigActivity && widgetBinding.isPreset) {
                                "Style ${widgetBinding.presetLabel}"
                            } else {
                                "Widget Studio"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Matte Bento & customizable home widgets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isConfigActivity) {
                        Button(
                            onClick = { saveConfiguration(andPin = false) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = CompactCardShape
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Apply & Place Widget", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { saveConfiguration(andPin = true) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = CompactCardShape
                        ) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add to Home Screen", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { saveConfiguration(andPin = false) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = CompactCardShape
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Style & Sync All Widgets")
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            state = mainListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "preview_section") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live Widget Preview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (useSampleData) "Sample demo preview" else "Synced to your live app data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !useSampleData,
                            onClick = { useSampleData = false },
                            label = { Text("Live") },
                            modifier = Modifier.heightIn(min = 44.dp)
                        )
                        FilterChip(
                            selected = useSampleData,
                            onClick = { useSampleData = true },
                            label = { Text("Sample") },
                            modifier = Modifier.heightIn(min = 44.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                InteractiveWidgetPreviewCard(
                    layoutMode = layoutMode,
                    comp1 = comp1,
                    comp2 = comp2,
                    theme = selectedTheme,
                    countdownStyle = countdownStyle,
                    scheduleStyle = scheduleStyle,
                    quoteStyle = quoteStyle,
                    transparency = transparency,
                    useSampleData = useSampleData,
                    liveState = livePreviewState,
                    onToggleLiveTask = { task ->
                        if (db != null) {
                            coroutineScope.launch {
                                PlanRepository(context, db.dailyPlanDao(), db.reminderDao()).togglePlanCompletion(task.id)
                            }
                        }
                    },
                    onToggleLiveReminder = { reminder ->
                        if (db != null) {
                            coroutineScope.launch {
                                ReminderRepository(context, db.reminderDao(), db.dailyPlanDao()).toggleReminder(reminder.id)
                            }
                        }
                    },
                    onQuickLogLiveFocus = { minutes ->
                        if (db != null) {
                            coroutineScope.launch {
                                val now = System.currentTimeMillis()
                                val secs = minutes * 60
                                SessionRepository(db.sessionDao()).logSession(
                                    startTime = now - (secs * 1000L),
                                    endTime = now,
                                    durationSeconds = secs,
                                    subject = "General Study",
                                    note = "Quick logged +${minutes}m from Widget Studio",
                                    isCompleted = true,
                                    isManual = true
                                )
                                Toast.makeText(context, "+${minutes}m synced to streaks & widgets!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }

            if (!widgetBinding.isPreset) {
                item(key = "presets_section") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Curated Bento Presets",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        state = presetListState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(WIDGET_PRESETS, key = { it.id }) { preset ->
                            val isSelected = layoutMode == preset.mode &&
                                comp1 == preset.comp1 &&
                                (preset.mode == WidgetLayoutMode.SINGLE || comp2 == preset.comp2) &&
                                selectedTheme == preset.recommendedTheme

                            Card(
                                modifier = Modifier
                                    .width(160.dp)
                                    .clickable {
                                        layoutModeName = preset.mode.name
                                        comp1Name = preset.comp1.name
                                        comp2Name = preset.comp2.name
                                        selectedThemeName = preset.recommendedTheme.name
                                        transparency = preset.recommendedAlpha
                                    },
                                shape = StandardCardShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Icon(
                                        imageVector = preset.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "layout_section") {
                    Text(
                        text = "Layout Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetLayoutMode.entries.forEach { mode ->
                            val isSelected = layoutMode == mode
                            FilterChip(
                                selected = isSelected,
                                onClick = { layoutModeName = mode.name },
                                label = { Text(mode.displayName, maxLines = 1) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                        }
                    }
                }
            }

            if (comp1 == WidgetComponent.COUNTDOWN || (layoutMode != WidgetLayoutMode.SINGLE && comp2 == WidgetComponent.COUNTDOWN)) {
                item(key = "countdown_style_section") {
                    WidgetStyleChipSelector(
                        title = "Countdown Theme",
                        subtitle = countdownStyle.subtitle,
                        items = CountdownWidgetStyle.entries,
                        selectedItem = countdownStyle,
                        label = { it.displayName },
                        onSelect = { countdownStyleName = it.name }
                    )
                }
            }

            if (comp1 == WidgetComponent.TASKS || (layoutMode != WidgetLayoutMode.SINGLE && comp2 == WidgetComponent.TASKS)) {
                item(key = "schedule_style_section") {
                    WidgetStyleChipSelector(
                        title = "Schedule Theme",
                        subtitle = scheduleStyle.subtitle,
                        items = ScheduleWidgetStyle.entries,
                        selectedItem = scheduleStyle,
                        label = { it.displayName },
                        onSelect = { scheduleStyleName = it.name }
                    )
                }
            }

            if (comp1 == WidgetComponent.QUOTE || (layoutMode != WidgetLayoutMode.SINGLE && comp2 == WidgetComponent.QUOTE)) {
                item(key = "quote_style_section") {
                    WidgetStyleChipSelector(
                        title = "Quote Theme",
                        subtitle = quoteStyle.subtitle,
                        items = QuoteWidgetStyle.entries,
                        selectedItem = quoteStyle,
                        label = { it.displayName },
                        onSelect = { quoteStyleName = it.name }
                    )
                }
            }

            item(key = "theme_section") {
                Text(
                    text = "Widget Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Switch between Matte Bento, Soft Paper Light, AMOLED, Frosted Glass, or accent slates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    state = themeListState,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(WidgetBackgroundTheme.entries, key = { it.name }) { theme ->
                        val isSelected = selectedTheme == theme
                        val chipColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(220),
                            label = "ThemeChipBg"
                        )
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CompactCardShape)
                                .background(chipColor)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                    shape = CompactCardShape
                                )
                                .clickable {
                                    selectedThemeName = theme.name
                                    transparency = theme.defaultAlpha
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.colorHex))
                                    .border(2.dp, Color(theme.accentHex), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item(key = "opacity_section") {
                val opacityPercent = (transparency * 100).toInt()
                val opacityLabel = when {
                    opacityPercent >= 95 -> "Solid Matte"
                    opacityPercent >= 80 -> "Semi-Opaque"
                    opacityPercent >= 60 -> "Frosted Translucent"
                    else -> "Glass Minimal"
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = StandardCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Transparency ($opacityPercent%)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(opacityLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { transparency = selectedTheme.defaultAlpha }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset Opacity", modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Slider(
                            value = transparency,
                            onValueChange = { transparency = it },
                            valueRange = 0.25f..1.0f,
                            steps = 15,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (!widgetBinding.isPreset) {
                item(key = "comp1_section") {
                    Text(
                        text = if (layoutMode == WidgetLayoutMode.SINGLE) "Widget Content" else "Primary Component",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = StandardCardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            WidgetComponent.entries.forEach { comp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { comp1Name = comp.name }
                                        .padding(vertical = 6.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = comp1 == comp,
                                        onClick = { comp1Name = comp.name }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = componentIcon(comp),
                                        contentDescription = null,
                                        tint = if (comp1 == comp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = comp.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (comp1 == comp) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "comp2_section") {
                    AnimatedVisibility(
                        visible = layoutMode != WidgetLayoutMode.SINGLE,
                        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)),
                        exit = fadeOut(tween(160))
                    ) {
                        Column(modifier = Modifier.animateContentSize(spring(dampingRatio = 0.85f))) {
                            Text(
                                text = "Secondary Component",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = StandardCardShape,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    WidgetComponent.entries.forEach { comp ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { comp2Name = comp.name }
                                                .padding(vertical = 6.dp, horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = comp2 == comp,
                                                onClick = { comp2Name = comp.name }
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = componentIcon(comp),
                                                contentDescription = null,
                                                tint = if (comp2 == comp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = comp.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (comp2 == comp) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> WidgetStyleChipSelector(
    title: String,
    subtitle: String,
    items: List<T>,
    selectedItem: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    val listState = rememberLazyListState()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.name }) { item ->
                val isSelected = selectedItem == item
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(item) },
                    label = { Text(label(item), maxLines = 1) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }
        }
    }
}
