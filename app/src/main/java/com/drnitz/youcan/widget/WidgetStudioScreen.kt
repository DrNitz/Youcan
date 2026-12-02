package com.drnitz.youcan.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.data.repository.ReminderRepository
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.QuoteProvider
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
    val recommendedAlpha: Float = 0.95f
)

val WIDGET_PRESETS = listOf(
    WidgetPreset(
        id = "focus_dashboard",
        name = "Daily Dashboard",
        description = "Tasks & Streak (Split)",
        icon = Icons.Rounded.Dashboard,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.FOREST,
        recommendedAlpha = 0.92f
    ),
    WidgetPreset(
        id = "frosted_focus",
        name = "Frosted Agenda",
        description = "Translucent Tasks & Countdowns",
        icon = Icons.Rounded.Tune,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.FROSTED_GLASS,
        recommendedAlpha = 0.70f
    ),
    WidgetPreset(
        id = "mindful_milestone",
        name = "Mindful Milestone",
        description = "Quotes & Exam Countdown",
        icon = Icons.Rounded.Lightbulb,
        mode = WidgetLayoutMode.COMBO_VERTICAL,
        comp1 = WidgetComponent.QUOTE,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.WARM_EARTH,
        recommendedAlpha = 0.90f
    ),
    WidgetPreset(
        id = "consistency_stats",
        name = "Consistency & Stats",
        description = "Streaks & Study Hours",
        icon = Icons.Rounded.LocalFireDepartment,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.STREAK,
        comp2 = WidgetComponent.ANALYTICS,
        recommendedTheme = WidgetBackgroundTheme.CHARCOAL,
        recommendedAlpha = 0.95f
    ),
    WidgetPreset(
        id = "digital_balance",
        name = "Digital Balance",
        description = "Usage & Streaks",
        icon = Icons.Rounded.PhoneAndroid,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.USAGE,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.NAVY,
        recommendedAlpha = 0.90f
    ),
    WidgetPreset(
        id = "pure_streak",
        name = "Pure Streak",
        description = "Minimalist Flame",
        icon = Icons.Rounded.LocalFireDepartment,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.STREAK,
        comp2 = WidgetComponent.TASKS,
        recommendedTheme = WidgetBackgroundTheme.AMOLED,
        recommendedAlpha = 1.0f
    ),
    WidgetPreset(
        id = "daily_tasks",
        name = "Study Checklist",
        description = "Tasks & Checklists",
        icon = Icons.Rounded.CheckCircle,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.TASKS,
        comp2 = WidgetComponent.COUNTDOWN,
        recommendedTheme = WidgetBackgroundTheme.FOREST,
        recommendedAlpha = 0.92f
    ),
    WidgetPreset(
        id = "study_reminders",
        name = "Study Reminders",
        description = "Scheduled Study Alarms",
        icon = Icons.Rounded.NotificationsActive,
        mode = WidgetLayoutMode.SINGLE,
        comp1 = WidgetComponent.REMINDERS,
        comp2 = WidgetComponent.TASKS,
        recommendedTheme = WidgetBackgroundTheme.FOREST,
        recommendedAlpha = 0.95f
    ),
    WidgetPreset(
        id = "milestones_streaks",
        name = "Milestones & Streaks",
        description = "Countdowns & Consistency",
        icon = Icons.Rounded.Event,
        mode = WidgetLayoutMode.COMBO_HORIZONTAL,
        comp1 = WidgetComponent.COUNTDOWN,
        comp2 = WidgetComponent.STREAK,
        recommendedTheme = WidgetBackgroundTheme.NAVY,
        recommendedAlpha = 0.92f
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

private data class LivePreviewState(
    val tasks: List<DailyPlanEntity> = emptyList(),
    val reminders: List<StudyReminderEntity> = emptyList(),
    val countdowns: List<ExamCountdownEntity> = emptyList(),
    val streakData: StreakData = StreakData(),
    val weekTotalMinutes: Int = 0,
    val weekCompletedCount: Int = 0,
    val hasUsagePermission: Boolean = true,
    val usageTotalMins: Long = 0L,
    val topDistractingApp: String = "",
    val quoteCategory: QuoteCategory = QuoteCategory.GENERAL,
    val quotePool: List<Quote> = QuoteProvider.getQuotesForCategory(QuoteCategory.GENERAL),
    val quoteIndex: Int = 0
)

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

    // Identify whether a fixed preset receiver is being configured via launcher
    val receiverClassName = remember(appWidgetId) {
        if (validWidgetId) {
            runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className }.getOrNull()
        } else {
            null
        }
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
            runCatching { WidgetBackgroundTheme.valueOf(saved) }.getOrDefault(WidgetBackgroundTheme.FOREST)
        } else if (sp.getBoolean("widget_amoled", false)) {
            WidgetBackgroundTheme.AMOLED
        } else {
            WidgetBackgroundTheme.FOREST
        }
    }

    val initialAlpha = remember {
        val key = if (validWidgetId) "widget_${appWidgetId}_transparency" else "widget_transparency"
        sp.getFloat(key, sp.getFloat("widget_transparency", initialTheme.defaultAlpha)).coerceIn(0.25f, 1.0f)
    }

    var layoutMode by remember { mutableStateOf(initialLayoutMode) }
    var comp1 by remember { mutableStateOf(initialComp1) }
    var comp2 by remember { mutableStateOf(initialComp2) }
    var selectedTheme by remember { mutableStateOf(initialTheme) }
    var transparency by remember { mutableFloatStateOf(initialAlpha) }
    var useSampleData by remember { mutableStateOf(false) }

    // Live Room + AppPreferences Sync for Preview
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

    val activeMantras = remember(allMantras) { allMantras.filter { it.isActive } }
    val liveQuotePool = remember(userPrefs.quoteCategory, activeMantras) {
        WidgetHelpers.buildQuotePool(userPrefs.quoteCategory, activeMantras)
    }
    val quoteSyncRev by WidgetHelpers.syncedQuoteRevision.collectAsStateWithLifecycle()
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
                }
            }
        }
    }

    val livePreviewState = remember(
        liveTasks,
        liveReminders,
        upcomingLiveCountdowns,
        liveStreakData,
        weekSessions,
        hasUsagePermission,
        liveUsageMins,
        liveTopDistractingApp,
        userPrefs.quoteCategory,
        liveQuotePool,
        liveQuoteIndex
    ) {
        LivePreviewState(
            tasks = WidgetHelpers.prioritizeTasksForWidget(liveTasks),
            reminders = WidgetHelpers.prioritizeRemindersForWidget(liveReminders),
            countdowns = upcomingLiveCountdowns,
            streakData = liveStreakData,
            weekTotalMinutes = weekSessions.sumOf { it.durationSeconds } / 60,
            weekCompletedCount = weekSessions.count { it.isCompleted },
            hasUsagePermission = hasUsagePermission,
            usageTotalMins = liveUsageMins,
            topDistractingApp = liveTopDistractingApp,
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
        editor.putFloat("widget_transparency", transparency)
        editor.putBoolean("widget_amoled", selectedTheme == WidgetBackgroundTheme.AMOLED)
        editor.apply()

        coroutineScope.launch {
            if (validWidgetId) {
                try {
                    val glanceManager = GlanceAppWidgetManager(context)
                    val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                    val glanceEdit = sp.edit()
                        .putString("widget_${glanceId}_theme", selectedTheme.name)
                        .putFloat("widget_${glanceId}_transparency", transparency)
                    if (!widgetBinding.isPreset) {
                        glanceEdit
                            .putString("widget_${glanceId}_layout_mode", layoutMode.name)
                            .putString("widget_${glanceId}_comp1", comp1.name)
                            .putString("widget_${glanceId}_comp2", comp2.name)
                    }
                    glanceEdit.apply()
                    widgetBinding.widget.update(context, glanceId)
                } catch (_: Exception) {
                }
            }

            WidgetUpdateHelper.updateAllNow(context)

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
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.TASKS -> "Tasks Checklist"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.REMINDERS -> "Study Reminders"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.COUNTDOWN -> "Countdowns"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.STREAK -> "Focus Streak"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.ANALYTICS -> "Weekly Analytics"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.QUOTE -> "Daily Quote"
                    layoutMode == WidgetLayoutMode.SINGLE && comp1 == WidgetComponent.USAGE -> "Digital Balance"
                    layoutMode != WidgetLayoutMode.SINGLE -> "Daily Dashboard"
                    else -> "Youcan Custom Widget"
                }
                WidgetPinningHelper.pinWidget(context, receiverClass, widgetName)
            } else {
                Toast.makeText(context, "Widget synced with live data!", Toast.LENGTH_SHORT).show()
            }
            onSavedAndPlaced?.invoke()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isConfigActivity && widgetBinding.isPreset) {
                                "Style ${widgetBinding.presetLabel}"
                            } else {
                                "Live Widget Studio"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Real-time synced preview & home screen designer",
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
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Apply & Place Widget", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { saveConfiguration(andPin = true) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add to Home Screen", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { saveConfiguration(andPin = false) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp)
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
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Interactive Demo Card Section
            item {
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
                            text = if (useSampleData) "Showing sample demo data" else "Synced directly to your live app data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !useSampleData,
                            onClick = { useSampleData = false },
                            label = { Text("Live", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = useSampleData,
                            onClick = { useSampleData = true },
                            label = { Text("Sample", fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                InteractiveWidgetPreviewCard(
                    layoutMode = layoutMode,
                    comp1 = comp1,
                    comp2 = comp2,
                    theme = selectedTheme,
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
                // Quick Combos & Presets
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Curated Presets & Combos",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(WIDGET_PRESETS, key = { it.id }) { preset ->
                            val isSelected = layoutMode == preset.mode &&
                                comp1 == preset.comp1 &&
                                (preset.mode == WidgetLayoutMode.SINGLE || comp2 == preset.comp2) &&
                                selectedTheme == preset.recommendedTheme

                            Card(
                                modifier = Modifier
                                    .width(155.dp)
                                    .clickable {
                                        layoutMode = preset.mode
                                        comp1 = preset.comp1
                                        comp2 = preset.comp2
                                        selectedTheme = preset.recommendedTheme
                                        transparency = preset.recommendedAlpha
                                    },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Icon(
                                        imageVector = preset.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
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
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Layout Mode Selector
                item {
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
                                onClick = { layoutMode = mode },
                                label = { Text(mode.displayName, fontSize = 12.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // Theme Selector with WCAG AA compliance
            item {
                Text(
                    text = "Background Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Calibrated dark backgrounds with WCAG AA contrast ratio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(WidgetBackgroundTheme.entries, key = { it.name }) { theme ->
                        val isSelected = selectedTheme == theme
                        val chipColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(220),
                            label = "ThemeChipBg"
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(chipColor)
                                .clickable {
                                    selectedTheme = theme
                                    if (theme == WidgetBackgroundTheme.FROSTED_GLASS && transparency > 0.80f) {
                                        transparency = theme.defaultAlpha
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.colorHex))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Customizable Transparency Slider
            item {
                val opacityPercent = (transparency * 100).toInt()
                val opacityLabel = when {
                    opacityPercent >= 95 -> "Solid Contrast"
                    opacityPercent >= 80 -> "Semi-Opaque"
                    opacityPercent >= 60 -> "Frosted Translucent"
                    else -> "Glass Minimal"
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Opacity & Transparency",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$opacityLabel • $opacityPercent% Opacity",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("25% Translucent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("100% Solid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (!widgetBinding.isPreset) {
                // Primary Component Selector
                item {
                    Text(
                        text = if (layoutMode == WidgetLayoutMode.SINGLE) "Widget Content" else "Primary Component (Left / Top)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            WidgetComponent.entries.forEach { comp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { comp1 = comp }
                                        .padding(vertical = 6.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = comp1 == comp,
                                        onClick = { comp1 = comp }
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

                // Secondary Component Selector with smooth expand/collapse
                item {
                    AnimatedVisibility(
                        visible = layoutMode != WidgetLayoutMode.SINGLE,
                        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)),
                        exit = fadeOut(tween(160))
                    ) {
                        Column(modifier = Modifier.animateContentSize(spring(dampingRatio = 0.85f))) {
                            Text(
                                text = "Secondary Component (Right / Bottom)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    WidgetComponent.entries.forEach { comp ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { comp2 = comp }
                                                .padding(vertical = 6.dp, horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = comp2 == comp,
                                                onClick = { comp2 = comp }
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
private fun InteractiveWidgetPreviewCard(
    layoutMode: WidgetLayoutMode,
    comp1: WidgetComponent,
    comp2: WidgetComponent,
    theme: WidgetBackgroundTheme,
    transparency: Float,
    useSampleData: Boolean,
    liveState: LivePreviewState,
    onToggleLiveTask: (DailyPlanEntity) -> Unit,
    onToggleLiveReminder: (StudyReminderEntity) -> Unit,
    onQuickLogLiveFocus: (Int) -> Unit
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = transparency.coerceIn(0.25f, 1.0f),
        animationSpec = tween(220),
        label = "PreviewOpacity"
    )
    val animatedBaseColor by animateColorAsState(
        targetValue = Color(theme.colorHex),
        animationSpec = tween(300),
        label = "PreviewThemeColor"
    )
    val pulseTransition = rememberInfiniteTransition(label = "LiveSyncPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "LiveDotAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(224.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1B2E33),
                        Color(0xFF0F1A1E),
                        Color(0xFF131D24)
                    )
                )
            )
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(if (useSampleData) 0.45f else pulseAlpha)
                            .clip(CircleShape)
                            .background(if (useSampleData) Color.White else Color(0xFF83C5A8))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (useSampleData) "SAMPLE PREVIEW" else "LIVE SYNC PREVIEW",
                        color = Color.White.copy(alpha = 0.60f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = "${(animatedAlpha * 100).toInt()}% OPACITY",
                    color = Color.White.copy(alpha = 0.48f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = animatedBaseColor.copy(alpha = animatedAlpha)
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                AnimatedContent(
                    targetState = Triple(layoutMode, comp1, comp2),
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240))) togetherWith
                            fadeOut(tween(140))
                    },
                    contentKey = { state -> "${state.first.name}_${state.second.name}_${state.third.name}" },
                    label = "PreviewLayoutContent"
                ) { target ->
                    val (mode, leftComp, rightComp) = target
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (mode) {
                            WidgetLayoutMode.SINGLE -> {
                                InteractiveComponentDemo(
                                    component = leftComp,
                                    isCompact = false,
                                    useSampleData = useSampleData,
                                    liveState = liveState,
                                    onToggleLiveTask = onToggleLiveTask,
                                    onToggleLiveReminder = onToggleLiveReminder,
                                    onQuickLogLiveFocus = onQuickLogLiveFocus
                                )
                            }
                            WidgetLayoutMode.COMBO_HORIZONTAL -> {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        InteractiveComponentDemo(
                                            component = leftComp,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(Color.White.copy(alpha = 0.10f))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        InteractiveComponentDemo(
                                            component = rightComp,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
                                        )
                                    }
                                }
                            }
                            WidgetLayoutMode.COMBO_VERTICAL -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        InteractiveComponentDemo(
                                            component = leftComp,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .height(1.dp)
                                            .fillMaxWidth()
                                            .background(Color.White.copy(alpha = 0.10f))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        InteractiveComponentDemo(
                                            component = rightComp,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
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

@Composable
private fun InteractiveComponentDemo(
    component: WidgetComponent,
    isCompact: Boolean,
    useSampleData: Boolean,
    liveState: LivePreviewState,
    onToggleLiveTask: (DailyPlanEntity) -> Unit,
    onToggleLiveReminder: (StudyReminderEntity) -> Unit,
    onQuickLogLiveFocus: (Int) -> Unit
) {
    val primaryColor = Color(0xFF83C5A8)
    val textLight = Color(0xFFF8FAFC)
    val textMuted = Color(0xFFB3BEB7)

    when (component) {
        WidgetComponent.TASKS -> {
            var sample1Done by remember { mutableStateOf(true) }
            var sample2Done by remember { mutableStateOf(false) }

            val tasksToShow = if (useSampleData) {
                listOf(
                    DailyPlanEntity(id = -1, dateEpochDay = 0, task = "Review Anatomy Ch. 4", isCompleted = sample1Done),
                    DailyPlanEntity(id = -2, dateEpochDay = 0, task = "Solve Physics Set 3", isCompleted = sample2Done)
                )
            } else {
                liveState.tasks
            }
            val completedCount = tasksToShow.count { it.isCompleted }
            val totalCount = tasksToShow.size
            val targetProgress = if (totalCount > 0) completedCount.toFloat() / totalCount else 0f
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "TasksProgress"
            )
            val animatedPercent by animateIntAsState(
                targetValue = (targetProgress * 100).toInt(),
                label = "TasksPercent"
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
                val ctx = LocalContext.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● TASKS" else "● TODAY'S TASKS",
                        color = primaryColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isCompact) "$completedCount/$totalCount" else "$completedCount/$totalCount • $animatedPercent%",
                                color = textLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                            WidgetHelpers.recordSyncTimestamp(ctx)
                            WidgetUpdateHelper.updateAll(ctx)
                            Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                if (totalCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = primaryColor,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        strokeCap = StrokeCap.Round
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))

                if (tasksToShow.isEmpty()) {
                    Text(
                        text = "No study tasks scheduled today.",
                        color = textMuted,
                        fontSize = 11.sp
                    )
                } else {
                    tasksToShow.take(if (isCompact) 2 else 3).forEach { task ->
                        val rowTextColor by animateColorAsState(
                            targetValue = if (task.isCompleted) textMuted else textLight,
                            animationSpec = tween(200),
                            label = "TaskTextColor_${task.id}"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (useSampleData) {
                                        if (task.id == -1L) sample1Done = !sample1Done else sample2Done = !sample2Done
                                    } else {
                                        onToggleLiveTask(task)
                                    }
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = if (task.isCompleted) "✓ " else "○ ",
                                color = if (task.isCompleted) primaryColor else textLight,
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = task.task,
                                color = rowTextColor,
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        WidgetComponent.REMINDERS -> {
            var sample1On by remember { mutableStateOf(true) }
            var sample2On by remember { mutableStateOf(false) }

            val remindersToShow = if (useSampleData) {
                listOf(
                    StudyReminderEntity(id = -1, title = "Morning Anatomy Drill", hour = 7, minute = 30, daysOfWeek = "1,2,3,4,5", isEnabled = sample1On),
                    StudyReminderEntity(id = -2, title = "Evening Question Bank", hour = 20, minute = 0, daysOfWeek = "1,2,3,4,5,6,7", isEnabled = sample2On)
                )
            } else {
                liveState.reminders
            }
            val activeCount = remindersToShow.count { it.isEnabled }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
                val ctx = LocalContext.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● REMINDERS" else "● STUDY REMINDERS",
                        color = primaryColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "$activeCount active",
                                color = textLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                            WidgetHelpers.recordSyncTimestamp(ctx)
                            WidgetUpdateHelper.updateAll(ctx)
                            Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                if (remindersToShow.isEmpty()) {
                    Text(
                        text = "No study reminders scheduled.",
                        color = textMuted,
                        fontSize = 11.sp
                    )
                } else {
                    remindersToShow.take(2).forEach { reminder ->
                        val pillBg by animateColorAsState(
                            targetValue = if (reminder.isEnabled) primaryColor else Color.White.copy(alpha = 0.10f),
                            animationSpec = tween(200),
                            label = "ReminderPill_${reminder.id}"
                        )
                        val timeStr = WidgetHelpers.formatTaskReminderTime(reminder.hour, reminder.minute)
                        val daysStr = WidgetHelpers.formatReminderDaysSummary(reminder.daysOfWeek)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$timeStr • $daysStr",
                                    color = if (reminder.isEnabled) textLight else textMuted,
                                    fontSize = if (isCompact) 10.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = reminder.title,
                                    color = if (reminder.isEnabled) textLight else textMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pillBg)
                                    .clickable {
                                        if (useSampleData) {
                                            if (reminder.id == -1L) sample1On = !sample1On else sample2On = !sample2On
                                        } else {
                                            onToggleLiveReminder(reminder)
                                        }
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (reminder.isEnabled) "ON" else "OFF",
                                    color = if (reminder.isEnabled) Color(0xFF0F241A) else textMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        WidgetComponent.COUNTDOWN -> {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val nowMillis = System.currentTimeMillis()
            val itemsList = if (useSampleData) {
                listOf(
                    ExamCountdownEntity(id = -1, title = "Final Exam Countdown", subject = "Medicine", targetEpochMillis = nowMillis + (14L * 86_400_000L), createdAtEpochMillis = nowMillis - (16L * 86_400_000L)),
                    ExamCountdownEntity(id = -2, title = "Physics Midterm", subject = "Physics", targetEpochMillis = nowMillis + (5L * 86_400_000L), createdAtEpochMillis = nowMillis - (15L * 86_400_000L)),
                    ExamCountdownEntity(id = -3, title = "Organic Chem Quiz", subject = "Chemistry", targetEpochMillis = nowMillis + (1L * 86_400_000L), createdAtEpochMillis = nowMillis - (7L * 86_400_000L))
                )
            } else {
                liveState.countdowns
            }
            var index by remember { mutableIntStateOf(0) }
            val safeIndex = if (itemsList.isNotEmpty()) index % itemsList.size else 0
            val current = itemsList.getOrNull(safeIndex)

            val ctx = LocalContext.current
            if (current == null) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("● COUNTDOWN", color = primaryColor, fontSize = if (isCompact) 10.sp else 11.sp, fontWeight = FontWeight.Bold)
                        PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                            WidgetHelpers.recordSyncTimestamp(ctx)
                            WidgetUpdateHelper.updateAll(ctx)
                            Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("No upcoming deadlines", color = textMuted, fontSize = 11.sp)
                }
            } else {
                val badge = WidgetHelpers.formatCountdownBadge(current.targetEpochMillis, today, zone)
                val subtitle = WidgetHelpers.formatCountdownSubtitle(current, nowMillis, today, zone)
                val days = WidgetHelpers.calculateCalendarDaysRemaining(current.targetEpochMillis, today, zone)
                val urgencyColor by animateColorAsState(
                    targetValue = when {
                        days == 0L -> Color(0xFFEF5350)
                        days <= 2L -> Color(0xFFFF7043)
                        days <= 7L -> Color(0xFFFFB74D)
                        else -> Color(0xFF81C784)
                    },
                    animationSpec = tween(240),
                    label = "CountdownUrgencyColor"
                )
                val progress by animateFloatAsState(
                    targetValue = WidgetHelpers.computeCountdownProgress(current, nowMillis),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "CountdownProgress"
                )

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "● DEADLINE",
                            color = primaryColor,
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (itemsList.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { index = (index + 1) % itemsList.size }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text("›", color = textLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                                WidgetHelpers.recordSyncTimestamp(ctx)
                                WidgetUpdateHelper.updateAll(ctx)
                                Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = current.id,
                        transitionSpec = {
                            (slideInVertically { it / 2 } + fadeIn(tween(200))) togetherWith
                                (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                        },
                        label = "CountdownItemAnim"
                    ) { _ ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = badge,
                                color = urgencyColor,
                                fontSize = if (isCompact) 17.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = current.title,
                                color = textLight,
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = textMuted,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(0.85f).height(3.dp),
                        color = urgencyColor,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        WidgetComponent.STREAK -> {
            var sampleMins by remember { mutableIntStateOf(45) }
            val currentStreak = if (useSampleData) 7 else liveState.streakData.currentStreak
            val todayMins = if (useSampleData) sampleMins else liveState.streakData.todayMinutes
            val goalMins = if (useSampleData) 120 else liveState.streakData.dailyGoalMinutes.coerceAtLeast(1)

            val animatedDays by animateIntAsState(targetValue = currentStreak, label = "StreakDays")
            val animatedMins by animateIntAsState(targetValue = todayMins, label = "StreakTodayMins")
            val targetProgress = (todayMins.toFloat() / goalMins).coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "StreakProgress"
            )
            val goalMet = todayMins >= goalMins

            val ctx = LocalContext.current
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● STREAK" else "● FOCUS STREAK",
                        color = primaryColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                        WidgetHelpers.recordSyncTimestamp(ctx)
                        WidgetUpdateHelper.updateAll(ctx)
                        Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                    }
                }
                Text(
                    text = "🔥 $animatedDays Days",
                    color = Color(0xFFFF7043),
                    fontSize = if (isCompact) 18.sp else 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$animatedMins/${goalMins}m (${(targetProgress * 100).toInt()}%)",
                    color = if (goalMet) primaryColor else textLight.copy(alpha = 0.85f),
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth(0.85f).height(3.dp),
                    color = if (goalMet) primaryColor else Color(0xFFFF7043),
                    trackColor = Color.White.copy(alpha = 0.12f),
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(primaryColor)
                        .clickable {
                            if (useSampleData) sampleMins += 30 else onQuickLogLiveFocus(30)
                        }
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                ) {
                    Text("+30m Log", color = Color(0xFF0F241A), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        WidgetComponent.QUOTE -> {
            val ctx = LocalContext.current
            val pool = if (useSampleData) QuoteProvider.getQuotesForCategory(QuoteCategory.GENERAL) else liveState.quotePool
            var sampleQuoteIndex by remember {
                mutableIntStateOf(WidgetHelpers.resolveDefaultQuoteIndex(pool.size))
            }
            val effectiveIndex = if (useSampleData) sampleQuoteIndex else liveState.quoteIndex

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = effectiveIndex,
                    transitionSpec = {
                        (slideInVertically { it / 3 } + fadeIn(tween(220))) togetherWith
                            (slideOutVertically { -it / 3 } + fadeOut(tween(150)))
                    },
                    label = "QuoteCycleAnim"
                ) { idx ->
                    val q = if (pool.isNotEmpty()) pool[((idx % pool.size) + pool.size) % pool.size] else QuoteProvider.quotes[0]
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "“${q.text}”",
                            color = textLight,
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "- ${q.author}",
                            color = primaryColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                if (pool.isNotEmpty()) {
                                    if (useSampleData) {
                                        sampleQuoteIndex = (sampleQuoteIndex + 1) % pool.size
                                    } else {
                                        WidgetHelpers.advanceSyncedQuoteIndex(
                                            context = ctx,
                                            category = liveState.quoteCategory,
                                            totalQuotes = pool.size
                                        )
                                        WidgetUpdateHelper.updateQuoteWidgets(ctx)
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Next ›", color = textLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                        WidgetHelpers.recordSyncTimestamp(ctx)
                        WidgetUpdateHelper.updateAll(ctx)
                        Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        WidgetComponent.USAGE -> {
            val totalMins = if (useSampleData) 165L else liveState.usageTotalMins
            val topApp = if (useSampleData) "" else liveState.topDistractingApp
            val granted = useSampleData || liveState.hasUsagePermission
            val h = totalMins / 60
            val m = totalMins % 60
            val str = if (h > 0) "${h}h ${m}m" else "${m}m"

            val ctx = LocalContext.current
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● BALANCE" else "● DIGITAL BALANCE",
                        color = primaryColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                        WidgetHelpers.recordSyncTimestamp(ctx)
                        WidgetUpdateHelper.updateAll(ctx)
                        Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                if (!granted) {
                    Text(
                        text = "Access Off",
                        color = Color(0xFFFFB74D),
                        fontSize = if (isCompact) 15.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Grant Usage Access",
                        color = primaryColor,
                        fontSize = 10.sp
                    )
                } else {
                    Text(
                        text = str,
                        color = textLight,
                        fontSize = if (isCompact) 18.sp else 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (topApp.isNotBlank()) "⚠️ Top: $topApp" else "🌿 Mindful Usage",
                        color = if (topApp.isNotBlank()) Color(0xFFFFB74D) else primaryColor,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }

        WidgetComponent.ANALYTICS -> {
            val weekMins = if (useSampleData) 870 else liveState.weekTotalMinutes
            val completedCount = if (useSampleData) 6 else liveState.weekCompletedCount
            val weekHours = String.format("%.1f", weekMins / 60.0)
            val goal = if (useSampleData) 120 else liveState.streakData.dailyGoalMinutes.coerceAtLeast(30)
            val animatedProgress by animateFloatAsState(
                targetValue = (weekMins.toFloat() / (goal * 7f)).coerceIn(0f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "AnalyticsProgress"
            )

            val ctx = LocalContext.current
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● ANALYTICS" else "● WEEKLY INSIGHTS",
                        color = primaryColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    PreviewRefreshButton(tintColor = textLight, compact = isCompact) {
                        WidgetHelpers.recordSyncTimestamp(ctx)
                        WidgetUpdateHelper.updateAll(ctx)
                        Toast.makeText(ctx, "Widgets synced", Toast.LENGTH_SHORT).show()
                    }
                }
                Text(
                    text = "$weekHours hrs",
                    color = textLight,
                    fontSize = if (isCompact) 18.sp else 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "🎯 $completedCount sessions this week",
                    color = textMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth(0.85f).height(3.dp),
                    color = primaryColor,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun PreviewRefreshButton(
    tintColor: Color,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val sizeDp = if (compact) 21.dp else 23.dp
    val iconDp = if (compact) 11.dp else 12.dp
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_widget_refresh),
            contentDescription = "Refresh Widget",
            tint = tintColor.copy(alpha = 0.92f),
            modifier = Modifier.size(iconDp)
        )
    }
}
