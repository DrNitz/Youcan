package com.drnitz.youcan.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.StreakData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

enum class WidgetComponent(val displayName: String) {
    TASKS("Tasks Checklist"),
    REMINDERS("Study Reminders"),
    STREAK("Focus Streak"),
    COUNTDOWN("Nearest Countdown"),
    QUOTE("Motivational Quote"),
    USAGE("Screen Time & Usage"),
    ANALYTICS("Weekly Analytics")
}

typealias WidgetType = WidgetComponent

enum class WidgetLayoutMode(val displayName: String) {
    SINGLE("Single Component"),
    COMBO_HORIZONTAL("Side-by-Side (Split)"),
    COMBO_VERTICAL("Stacked (Top & Bottom)")
}

enum class WidgetBackgroundTheme(val displayName: String, val colorHex: Long, val defaultAlpha: Float = 0.95f) {
    FOREST("Deep Forest (Sage)", 0xFF141A17, 0.95f),
    AMOLED("True Black AMOLED", 0xFF000000, 1.0f),
    NAVY("Midnight Navy", 0xFF0D1524, 0.95f),
    CHARCOAL("Dark Slate", 0xFF181B22, 0.95f),
    WARM_EARTH("Warm Espresso", 0xFF1F1A17, 0.95f),
    FROSTED_GLASS("Frosted Glass", 0xFF1E2824, 0.70f)
}

open class YoucanGlanceWidget(
    private val defaultComp1: WidgetComponent = WidgetComponent.TASKS,
    private val defaultComp2: WidgetComponent = WidgetComponent.STREAK,
    private val defaultLayoutMode: WidgetLayoutMode = WidgetLayoutMode.SINGLE,
    private val isPresetWidget: Boolean = false
) : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(120.dp, 110.dp)
        private val WIDE_SIZE = DpSize(250.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(250.dp, 200.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, WIDE_SIZE, EXPANDED_SIZE)
    )

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
        if (appWidgetId > 0) {
            WidgetUpdateHelper.cleanupWidgetPrefs(context, intArrayOf(appWidgetId))
        }
    }

    private data class LoadedWidgetState(
        val layoutMode: WidgetLayoutMode,
        val comp1: WidgetComponent,
        val comp2: WidgetComponent,
        val theme: WidgetBackgroundTheme,
        val transparency: Float,
        val dataBundle: WidgetDataBundle
    )

    private suspend fun loadWidgetState(context: Context, id: GlanceId): LoadedWidgetState = withContext(Dispatchers.IO) {
        val sp = context.getSharedPreferences("youcan_widget_prefs", Context.MODE_PRIVATE)
        val glanceKey = id.toString()
        val appWidgetId = try {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        } catch (_: Exception) {
            -1
        }
        val validWidgetId = appWidgetId > 0

        val layoutMode = if (isPresetWidget) {
            defaultLayoutMode
        } else {
            val globalMode = sp.getString("widget_layout_mode", null)
            val modeName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_layout_mode", null) else null)
                ?: sp.getString("widget_${glanceKey}_layout_mode", null)
                ?: globalMode
                ?: defaultLayoutMode.name
            runCatching { WidgetLayoutMode.valueOf(modeName) }.getOrDefault(defaultLayoutMode)
        }

        val comp1 = if (isPresetWidget) {
            defaultComp1
        } else {
            val globalComp1 = sp.getString("widget_comp1", null) ?: sp.getString("widget_type", null)
            val comp1Name = (if (validWidgetId) sp.getString("widget_${appWidgetId}_comp1", null) else null)
                ?: sp.getString("widget_${glanceKey}_comp1", null)
                ?: globalComp1
                ?: defaultComp1.name
            runCatching { WidgetComponent.valueOf(comp1Name) }.getOrDefault(defaultComp1)
        }

        val comp2 = if (isPresetWidget) {
            defaultComp2
        } else {
            val globalComp2 = sp.getString("widget_comp2", null)
            val comp2Name = (if (validWidgetId) sp.getString("widget_${appWidgetId}_comp2", null) else null)
                ?: sp.getString("widget_${glanceKey}_comp2", null)
                ?: globalComp2
                ?: defaultComp2.name
            runCatching { WidgetComponent.valueOf(comp2Name) }.getOrDefault(defaultComp2)
        }

        val themeName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_theme", null) else null)
            ?: sp.getString("widget_${glanceKey}_theme", null)
            ?: sp.getString("widget_theme", null)
            ?: if (sp.getBoolean("widget_amoled", false)) WidgetBackgroundTheme.AMOLED.name else WidgetBackgroundTheme.FOREST.name
        val theme = runCatching { WidgetBackgroundTheme.valueOf(themeName) }.getOrDefault(WidgetBackgroundTheme.FOREST)

        val transparency = when {
            validWidgetId && sp.contains("widget_${appWidgetId}_transparency") ->
                sp.getFloat("widget_${appWidgetId}_transparency", theme.defaultAlpha)
            sp.contains("widget_${glanceKey}_transparency") ->
                sp.getFloat("widget_${glanceKey}_transparency", theme.defaultAlpha)
            sp.contains("widget_transparency") ->
                sp.getFloat("widget_transparency", theme.defaultAlpha)
            else -> theme.defaultAlpha
        }.coerceIn(0.25f, 1.0f)

        val activeComponents = when (layoutMode) {
            WidgetLayoutMode.SINGLE -> setOf(comp1)
            else -> setOf(comp1, comp2)
        }

        val app = context.applicationContext as? YoucanApplication
        val db = app?.database
        val userPrefs = app?.preferences?.userPreferencesFlow?.firstOrNull() ?: UserPreferences()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()

        // 1. Active Countdowns (with active roadmap phase & earned stars)
        val upcomingCountdowns = if (activeComponents.contains(WidgetComponent.COUNTDOWN)) {
            try {
                db?.countdownDao()?.getAllUpcomingCountdownsSync(nowMillis) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        val countdownIndex = WidgetHelpers.resolveCountdownIndex(sp, appWidgetId, glanceKey, upcomingCountdowns.size)
        val nearestCountdown = if (upcomingCountdowns.isNotEmpty()) {
            upcomingCountdowns[countdownIndex]
        } else {
            null
        }
        val upcomingCountdownsCount = upcomingCountdowns.size
        val (nearestPhaseSummary, nearestStarsCount) = if (nearestCountdown != null && db != null) {
            runCatching {
                val phaseEntities = db.countdownDao().getPhasesForCountdownSync(nearestCountdown.id)
                val starEntities = db.countdownDao().getDailyStarsForCountdownSync(nearestCountdown.id)
                val starsCount = starEntities.count { it.earnedStar }
                val activePhase = if (phaseEntities.isNotEmpty()) {
                    val items = phaseEntities.map { p ->
                        com.drnitz.youcan.domain.model.CountdownPhaseItem(
                            id = p.id,
                            countdownId = p.countdownId,
                            orderIndex = p.orderIndex,
                            title = p.title,
                            durationDays = p.durationDays,
                            colorHex = p.colorHex
                        )
                    }
                    com.drnitz.youcan.domain.model.CountdownRoadmapEngine.resolveActivePhase(
                        startEpochMillis = nearestCountdown.startEpochMillis,
                        targetEpochMillis = nearestCountdown.targetEpochMillis,
                        phases = items,
                        today = today,
                        zoneId = zone
                    )
                } else null
                val summary = if (activePhase != null) {
                    "${activePhase.phase.title} (${activePhase.dayInPhase}/${activePhase.phase.durationDays})"
                } else ""
                summary to starsCount
            }.getOrDefault("" to 0)
        } else {
            "" to 0
        }

        // 2. Focus Streak Data
        val streakData = if (activeComponents.contains(WidgetComponent.STREAK) && db != null) {
            try {
                val sessions = db.sessionDao().getAllSessionsSync()
                val freezes = db.streakFreezeDao().getAllFreezesSync()
                StreakRepository(db.sessionDao(), db.streakFreezeDao()).calculateStreak(
                    sessions = sessions,
                    freezes = freezes,
                    dailyGoalMinutes = userPrefs.dailyStudyGoalMinutes,
                    zoneId = zone,
                    today = today
                )
            } catch (_: Exception) {
                StreakData()
            }
        } else {
            StreakData()
        }

        // 3. Today's Tasks (prioritizing pending tasks first)
        val todayTasks = if (activeComponents.contains(WidgetComponent.TASKS)) {
            try {
                WidgetHelpers.prioritizeTasksForWidget(
                    db?.dailyPlanDao()?.getPlansForDaySync(today.toEpochDay()) ?: emptyList()
                )
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        // 4. Study Reminders (prioritizing active reminders first)
        val remindersList = if (activeComponents.contains(WidgetComponent.REMINDERS)) {
            try {
                WidgetHelpers.prioritizeRemindersForWidget(
                    db?.reminderDao()?.getAllRemindersSync() ?: emptyList()
                )
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        // 5. Quote (shared category + active mantras + synced index with app)
        val quote = if (activeComponents.contains(WidgetComponent.QUOTE)) {
            val activeMantras = runCatching {
                db?.userMantraDao()?.getAllMantrasSync()?.filter { it.isActive } ?: emptyList()
            }.getOrDefault(emptyList())
            val pool = WidgetHelpers.buildQuotePool(userPrefs.quoteCategory, activeMantras)
            val quoteIndex = WidgetHelpers.resolveSyncedQuoteIndex(
                sp = sp,
                category = userPrefs.quoteCategory,
                totalQuotes = pool.size,
                today = today
            )
            pool.getOrElse(quoteIndex) { QuoteProvider.getQuoteForDate(today, userPrefs.quoteCategory) }
        } else {
            QuoteProvider.quotes[0]
        }

        // 6. Weekly Analytics
        val (weekTotalMinutes, weekCompletedCount) = if (activeComponents.contains(WidgetComponent.ANALYTICS)) {
            val startOfWeekMillis = today.minusDays(today.dayOfWeek.value.toLong() - 1)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val weekSessions = try {
                db?.sessionDao()?.getSessionsBetweenSync(startOfWeekMillis, nowMillis) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            (weekSessions.sumOf { it.durationSeconds } / 60) to weekSessions.count { it.isCompleted }
        } else {
            (0 to 0)
        }

        // 7. Usage Info
        val hasUsagePermission = if (activeComponents.contains(WidgetComponent.USAGE)) {
            PermissionHelper.hasUsageStatsPermission(context)
        } else {
            true
        }
        val usageSummary = if (activeComponents.contains(WidgetComponent.USAGE) && db != null && hasUsagePermission) {
            try {
                val usageList = UsageRepository(context, db.distractingAppDao(), SessionRepository(db.sessionDao()))
                    .getUsageForDay(today)
                val totalMins = usageList.sumOf { it.totalTimeMillis } / 60_000
                val topDistracting = usageList.firstOrNull { it.isDistracting }?.appName ?: ""
                totalMins to topDistracting
            } catch (_: Exception) {
                0L to ""
            }
        } else {
            (0L to "")
        }

        val primarySage = Color(0xFF83C5A8)
        val textLight = Color(0xFFF8FAFC)
        val textMuted = Color(0xFFB3BEB7)
        val syncStatusLabel = WidgetHelpers.formatSyncStatusLabel(sp, zone)

        LoadedWidgetState(
            layoutMode = layoutMode,
            comp1 = comp1,
            comp2 = comp2,
            theme = theme,
            transparency = transparency,
            dataBundle = WidgetDataBundle(
                glanceKey = glanceKey,
                appWidgetId = appWidgetId,
                today = today,
                nowMillis = nowMillis,
                zoneId = zone,
                nearestCountdown = nearestCountdown,
                upcomingCountdownsCount = upcomingCountdownsCount,
                nearestCountdownPhaseSummary = nearestPhaseSummary,
                nearestCountdownStars = nearestStarsCount,
                streakData = streakData,
                todayTasks = todayTasks,
                remindersList = remindersList,
                quote = quote,
                weekTotalMinutes = weekTotalMinutes,
                weekCompletedCount = weekCompletedCount,
                hasUsagePermission = hasUsagePermission,
                usageTotalMins = usageSummary.first,
                topDistractingApp = usageSummary.second,
                syncStatusLabel = syncStatusLabel,
                primary = primarySage,
                textLight = textLight,
                textMuted = textMuted
            )
        )
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = loadWidgetState(context, id)

        provideContent {
            val prefs = currentState<Preferences>()
            val syncTick = prefs[WidgetUpdateHelper.SYNC_TICK_KEY] ?: 0L
            var currentWidgetState by remember { mutableStateOf(initialState) }
            var lastLoadedTick by remember { mutableLongStateOf(syncTick) }

            LaunchedEffect(syncTick) {
                if (syncTick != lastLoadedTick) {
                    currentWidgetState = loadWidgetState(context, id)
                    lastLoadedTick = syncTick
                }
            }

            val size = LocalSize.current
            val isWide = size.width >= 240.dp
            val isTall = size.height >= 160.dp

            val bgColor = Color(currentWidgetState.theme.colorHex).copy(alpha = currentWidgetState.transparency)
            val dataBundle = currentWidgetState.dataBundle
            val layoutMode = currentWidgetState.layoutMode
            val comp1 = currentWidgetState.comp1
            val comp2 = currentWidgetState.comp2

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(1.dp)
            ) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(19.dp)
                        .background(bgColor)
                        .padding(12.dp)
                ) {
                    when (layoutMode) {
                        WidgetLayoutMode.SINGLE -> {
                            RenderComponent(
                                component = comp1,
                                data = dataBundle,
                                isCompact = false,
                                isWide = isWide,
                                isTall = isTall
                            )
                        }
                        WidgetLayoutMode.COMBO_HORIZONTAL -> {
                            Row(
                                modifier = GlanceModifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                                    RenderComponent(
                                        component = comp1,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = false,
                                        isTall = isTall
                                    )
                                }
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(Color.White.copy(alpha = 0.10f))
                                ) {}
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                                    RenderComponent(
                                        component = comp2,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = false,
                                        isTall = isTall
                                    )
                                }
                            }
                        }
                        WidgetLayoutMode.COMBO_VERTICAL -> {
                            Column(
                                modifier = GlanceModifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                                    RenderComponent(
                                        component = comp1,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = isWide,
                                        isTall = false
                                    )
                                }
                                Spacer(modifier = GlanceModifier.height(6.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .height(1.dp)
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.10f))
                                ) {}
                                Spacer(modifier = GlanceModifier.height(6.dp))
                                Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                                    RenderComponent(
                                        component = comp2,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = isWide,
                                        isTall = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private data class WidgetDataBundle(
        val glanceKey: String,
        val appWidgetId: Int,
        val today: LocalDate,
        val nowMillis: Long,
        val zoneId: ZoneId,
        val nearestCountdown: ExamCountdownEntity?,
        val upcomingCountdownsCount: Int,
        val nearestCountdownPhaseSummary: String = "",
        val nearestCountdownStars: Int = 0,
        val streakData: StreakData,
        val todayTasks: List<DailyPlanEntity>,
        val remindersList: List<StudyReminderEntity>,
        val quote: Quote,
        val weekTotalMinutes: Int,
        val weekCompletedCount: Int,
        val hasUsagePermission: Boolean,
        val usageTotalMins: Long,
        val topDistractingApp: String,
        val syncStatusLabel: String = "● SYNCED",
        val primary: Color,
        val textLight: Color,
        val textMuted: Color
    )

    @Composable
    private fun WidgetRefreshButton(
        tintColor: Color,
        compact: Boolean = false
    ) {
        val buttonSize = if (compact) 21.dp else 23.dp
        val iconSize = if (compact) 11.dp else 12.dp
        Box(
            modifier = GlanceModifier
                .size(buttonSize)
                .cornerRadius(99.dp)
                .background(Color.White.copy(alpha = 0.16f))
                .padding(1.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(99.dp)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(actionRunCallback<RefreshAllWidgetsActionCallback>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Refresh Widget",
                    modifier = GlanceModifier.size(iconSize),
                    colorFilter = ColorFilter.tint(ColorProvider(tintColor.copy(alpha = 0.92f)))
                )
            }
        }
    }

    @Composable
    private fun RenderComponent(
        component: WidgetComponent,
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean
    ) {
        when (component) {
            WidgetComponent.TASKS -> TasksWidgetContent(data, isCompact, isWide, isTall)
            WidgetComponent.REMINDERS -> RemindersWidgetContent(data, isCompact, isWide, isTall)
            WidgetComponent.COUNTDOWN -> CountdownWidgetContent(data, isCompact, isWide)
            WidgetComponent.STREAK -> StreakWidgetContent(data, isCompact, isWide)
            WidgetComponent.QUOTE -> QuoteWidgetContent(data, isCompact)
            WidgetComponent.USAGE -> UsageWidgetContent(data, isCompact, isWide)
            WidgetComponent.ANALYTICS -> AnalyticsWidgetContent(data, isCompact, isWide)
        }
    }

    @Composable
    private fun AnimatedStatusHeaderPill(
        primaryLabel: String,
        secondaryLabel: String
    ) {
        val ctx = LocalContext.current
        val rv = RemoteViews(ctx.packageName, R.layout.widget_live_status_flipper).apply {
            setTextViewText(R.id.widget_flip_primary, primaryLabel)
            setTextViewText(R.id.widget_flip_secondary, secondaryLabel)
        }
        AndroidRemoteViews(remoteViews = rv)
    }

    @Composable
    private fun TasksWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean
    ) {
        val tasks = data.todayTasks
        val completedCount = tasks.count { it.isCompleted }
        val totalCount = tasks.size
        val progress = if (totalCount > 0) (completedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
        val progressPercent = (progress * 100).toInt()
        val maxItemsToShow = when {
            isCompact -> 2
            isWide && isTall -> 5
            isTall -> 4
            isWide -> 3
            else -> 3
        }
        val visibleTasks = tasks.take(maxItemsToShow)
        val remainingHidden = (totalCount - visibleTasks.size).coerceAtLeast(0)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://tasks")),
            horizontalAlignment = Alignment.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isWide && !isCompact) {
                    AnimatedStatusHeaderPill("● TODAY'S TASKS", data.syncStatusLabel)
                } else {
                    Text(
                        text = "● TASKS",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(Color.White.copy(alpha = 0.11f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isCompact) "$completedCount/$totalCount" else "$completedCount/$totalCount • $progressPercent%",
                        style = TextStyle(
                            color = ColorProvider(if (totalCount > 0 && completedCount == totalCount) data.primary else data.textLight),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                if (isWide && !isCompact) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(99.dp)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(openAppAction("youcan://tasks/add"))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+ Add",
                            style = TextStyle(color = ColorProvider(data.primary), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
            }

            if (totalCount > 0) {
                Spacer(modifier = GlanceModifier.height(4.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .cornerRadius(2.dp),
                    color = ColorProvider(data.primary),
                    backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
                )
            }

            Spacer(modifier = GlanceModifier.height(5.dp))

            if (tasks.isEmpty()) {
                Text(
                    text = "No study tasks scheduled today.",
                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 11.sp)
                )
                Spacer(modifier = GlanceModifier.height(5.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(openAppAction("youcan://tasks/add"))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "+ Add Task",
                        style = TextStyle(color = ColorProvider(data.primary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                for (task in visibleTasks) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clickable(
                                actionRunCallback<ToggleTaskActionCallback>(
                                    actionParametersOf(TaskIdActionKey to task.id)
                                )
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(5.dp)
                                .background(
                                    if (task.isCompleted) data.primary.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.12f)
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (task.isCompleted) "✓" else "  ",
                                style = TextStyle(
                                    color = ColorProvider(if (task.isCompleted) data.primary else data.textLight),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = task.task,
                            style = TextStyle(
                                color = ColorProvider(if (task.isCompleted) data.textMuted else data.textLight),
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.Medium
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        if (task.hasReminder && task.reminderHour != null && task.reminderMinute != null) {
                            Spacer(modifier = GlanceModifier.width(4.dp))
                            Text(
                                text = "⏰${WidgetHelpers.formatTaskReminderTime(task.reminderHour, task.reminderMinute)}",
                                style = TextStyle(color = ColorProvider(Color(0xFFFFB74D)), fontSize = 9.sp)
                            )
                        }
                        if (isWide && task.targetMinutes > 0) {
                            Spacer(modifier = GlanceModifier.width(4.dp))
                            Text(
                                text = "${task.targetMinutes}m",
                                style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp)
                            )
                        }
                    }
                }
                if (remainingHidden > 0) {
                    Text(
                        text = "+$remainingHidden more today",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp)
                    )
                }
            }
        }
    }

    @Composable
    private fun RemindersWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean
    ) {
        val reminders = data.remindersList
        val enabledCount = reminders.count { it.isEnabled }
        val maxItemsToShow = when {
            isCompact -> 2
            isWide && isTall -> 4
            isTall -> 4
            isWide -> 3
            else -> 2
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://reminders")),
            horizontalAlignment = Alignment.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isWide && !isCompact) {
                    AnimatedStatusHeaderPill("● STUDY REMINDERS", data.syncStatusLabel)
                } else {
                    Text(
                        text = "● REMINDERS",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(Color.White.copy(alpha = 0.11f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$enabledCount active",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }
                if (isWide && !isCompact) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(99.dp)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(openAppAction("youcan://reminders/add"))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+ Add",
                            style = TextStyle(color = ColorProvider(data.primary), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
            }

            Spacer(modifier = GlanceModifier.height(5.dp))

            if (reminders.isEmpty()) {
                Text(
                    text = "No study reminders scheduled.",
                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 11.sp)
                )
                Spacer(modifier = GlanceModifier.height(5.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(openAppAction("youcan://reminders/add"))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "+ Add Study Reminder",
                        style = TextStyle(color = ColorProvider(data.primary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                for (reminder in reminders.take(maxItemsToShow)) {
                    val timeStr = WidgetHelpers.formatTaskReminderTime(reminder.hour, reminder.minute)
                    val daysSummary = WidgetHelpers.formatReminderDaysSummary(reminder.daysOfWeek)

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .clickable(openAppAction("youcan://reminders"))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = timeStr,
                                    style = TextStyle(
                                        color = ColorProvider(if (reminder.isEnabled) data.textLight else data.textMuted),
                                        fontSize = if (isCompact) 11.sp else 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = GlanceModifier.width(4.dp))
                                Text(
                                    text = "• $daysSummary",
                                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = reminder.title,
                                style = TextStyle(
                                    color = ColorProvider(if (reminder.isEnabled) data.textLight else data.textMuted),
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = GlanceModifier.width(6.dp))

                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(8.dp)
                                .background(
                                    if (reminder.isEnabled) data.primary
                                    else Color.White.copy(alpha = 0.10f)
                                )
                                .clickable(
                                    actionRunCallback<ToggleReminderActionCallback>(
                                        actionParametersOf(ReminderIdActionKey to reminder.id)
                                    )
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (reminder.isEnabled) "ON" else "OFF",
                                style = TextStyle(
                                    color = ColorProvider(if (reminder.isEnabled) Color(0xFF0F241A) else data.textMuted),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun CountdownWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean
    ) {
        val countdown = data.nearestCountdown
        if (countdown == null) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● COUNTDOWN",
                        style = TextStyle(color = ColorProvider(data.primary), fontSize = if (isCompact) 10.sp else 11.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = "No upcoming deadlines",
                    style = TextStyle(color = ColorProvider(data.textLight), fontSize = 12.sp)
                )
                Spacer(modifier = GlanceModifier.height(5.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(openAppAction("youcan://countdowns/add"))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "+ Add Countdown",
                        style = TextStyle(color = ColorProvider(data.primary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
            return
        }

        val diffDays = WidgetHelpers.calculateCalendarDaysRemaining(
            countdown.targetEpochMillis,
            data.today,
            data.zoneId
        )
        val badgeText = WidgetHelpers.formatCountdownBadge(
            targetEpochMillis = countdown.targetEpochMillis,
            today = data.today,
            zoneId = data.zoneId,
            nowMillis = data.nowMillis
        )
        val baseSubtitle = WidgetHelpers.formatCountdownSubtitle(
            countdown = countdown,
            nowMillis = data.nowMillis,
            today = data.today,
            zoneId = data.zoneId
        )
        val subtitleText = buildString {
            if (data.nearestCountdownStars > 0) append("★ ${data.nearestCountdownStars} • ")
            if (data.nearestCountdownPhaseSummary.isNotBlank()) {
                append(data.nearestCountdownPhaseSummary)
                append(" • ")
            }
            append(baseSubtitle)
        }
        val progress = WidgetHelpers.computeCountdownProgress(countdown, data.nowMillis)
        val urgencyColor = when {
            diffDays == 0L -> Color(0xFFEF5350)
            diffDays <= 2L -> Color(0xFFFF7043)
            diffDays <= 7L -> Color(0xFFFFB74D)
            else -> Color(0xFF81C784)
        }

        val cycleParams = actionParametersOf(
            GlanceKeyActionKey to data.glanceKey,
            AppWidgetIdActionKey to data.appWidgetId
        )

        if (isWide && !isCompact) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .cornerRadius(12.dp)
                        .background(urgencyColor.copy(alpha = 0.16f))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = badgeText,
                            style = TextStyle(
                                color = ColorProvider(urgencyColor),
                                fontSize = if (badgeText.length > 7) 18.sp else 23.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = if (diffDays == 0L) "DEADLINE DAY" else "REMAINING",
                            style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.width(10.dp))

                Column(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                    horizontalAlignment = Alignment.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedStatusHeaderPill("● DEADLINE", data.syncStatusLabel)
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        if (data.upcomingCountdownsCount > 1) {
                            Box(
                                modifier = GlanceModifier
                                    .cornerRadius(99.dp)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(actionRunCallback<CycleCountdownActionCallback>(cycleParams))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Next ›",
                                    style = TextStyle(color = ColorProvider(data.textLight), fontSize = 9.sp, fontWeight = FontWeight.Medium)
                                )
                            }
                            Spacer(modifier = GlanceModifier.width(4.dp))
                        }
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(99.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable(openAppAction("youcan://countdowns/add"))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "+ Add",
                                style = TextStyle(color = ColorProvider(data.primary), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        WidgetRefreshButton(tintColor = data.textLight, compact = false)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = countdown.title,
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = subtitleText,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp).cornerRadius(2.dp),
                        color = ColorProvider(urgencyColor),
                        backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
                    )
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● COUNTDOWN",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    if (data.upcomingCountdownsCount > 1) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(99.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(actionRunCallback<CycleCountdownActionCallback>(cycleParams))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "›",
                                style = TextStyle(color = ColorProvider(data.textLight), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(4.dp))
                    }
                    WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
                }

                Spacer(modifier = GlanceModifier.height(2.dp))

                Text(
                    text = badgeText,
                    style = TextStyle(
                        color = ColorProvider(urgencyColor),
                        fontSize = if (isCompact) 17.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Text(
                    text = countdown.title,
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )

                Text(
                    text = subtitleText,
                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp),
                    maxLines = 1
                )

                Spacer(modifier = GlanceModifier.height(4.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier.fillMaxWidth().height(3.dp).cornerRadius(2.dp),
                    color = ColorProvider(urgencyColor),
                    backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
                )
            }
        }
    }

    @Composable
    private fun StreakWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean
    ) {
        val streakData = data.streakData
        val goalProgress = if (streakData.dailyGoalMinutes > 0) {
            (streakData.todayMinutes.toFloat() / streakData.dailyGoalMinutes).coerceIn(0f, 1f)
        } else {
            0f
        }
        val progressPercent = (goalProgress * 100).toInt()

        val goalBadge = when {
            streakData.isGoalMetToday -> "🏆 Daily Goal Met"
            streakData.totalFrozenDays > 0 -> "❄️ ${streakData.totalFrozenDays} Freezes"
            else -> "Best: ${streakData.longestStreak}d"
        }

        if (isWide && !isCompact) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://streaks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .cornerRadius(12.dp)
                        .background(Color(0xFFFF7043).copy(alpha = 0.16f))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔥 ${streakData.currentStreak}",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFFF7043)),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "DAY STREAK",
                            style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.width(10.dp))

                Column(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                    horizontalAlignment = Alignment.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedStatusHeaderPill(
                            "● FOCUS STREAK",
                            if (streakData.isGoalMetToday) "🏆 GOAL MET" else data.syncStatusLabel
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        WidgetRefreshButton(tintColor = data.textLight, compact = false)
                    }
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = "${streakData.todayMinutes}/${streakData.dailyGoalMinutes}m ($progressPercent%)",
                        style = TextStyle(
                            color = ColorProvider(if (streakData.isGoalMetToday) data.primary else data.textLight),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = goalProgress,
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp).cornerRadius(2.dp),
                        color = ColorProvider(if (streakData.isGoalMetToday) data.primary else Color(0xFFFF7043)),
                        backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = goalBadge,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp)
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(8.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(
                                    actionRunCallback<QuickLogStreakActionCallback>(
                                        actionParametersOf(MinutesActionKey to 15)
                                    )
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+15m",
                                style = TextStyle(color = ColorProvider(data.primary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(8.dp)
                                .background(data.primary)
                                .clickable(
                                    actionRunCallback<QuickLogStreakActionCallback>(
                                        actionParametersOf(MinutesActionKey to 30)
                                    )
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+30m",
                                style = TextStyle(color = ColorProvider(Color(0xFF0F241A)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://streaks")),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCompact) "● STREAK" else "● FOCUS STREAK",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
                }

                Spacer(modifier = GlanceModifier.height(1.dp))

                Text(
                    text = "🔥 ${streakData.currentStreak}d",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFF7043)),
                        fontSize = if (isCompact) 19.sp else 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Text(
                    text = "${streakData.todayMinutes}/${streakData.dailyGoalMinutes}m ($progressPercent%)",
                    style = TextStyle(
                        color = ColorProvider(if (streakData.isGoalMetToday) data.primary else data.textLight),
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )

                Spacer(modifier = GlanceModifier.height(3.dp))
                LinearProgressIndicator(
                    progress = goalProgress,
                    modifier = GlanceModifier.fillMaxWidth().height(3.dp).cornerRadius(2.dp),
                    color = ColorProvider(if (streakData.isGoalMetToday) data.primary else Color(0xFFFF7043)),
                    backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
                )
                Spacer(modifier = GlanceModifier.height(4.dp))

                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(data.primary)
                        .clickable(
                            actionRunCallback<QuickLogStreakActionCallback>(
                                actionParametersOf(MinutesActionKey to 30)
                            )
                        )
                        .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+30m Log",
                        style = TextStyle(color = ColorProvider(Color(0xFF0F241A)), fontSize = if (isCompact) 9.sp else 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }

    @Composable
    private fun QuoteWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean
    ) {
        val cycleParams = actionParametersOf(
            GlanceKeyActionKey to data.glanceKey,
            AppWidgetIdActionKey to data.appWidgetId
        )

        Column(
            modifier = GlanceModifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "● DAILY WISDOM",
                    style = TextStyle(
                        color = ColorProvider(data.primary),
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Next ›",
                        style = TextStyle(
                            color = ColorProvider(data.textLight),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(openAppAction("youcan://home")),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "“${data.quote.text}”",
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 11.sp else 12.sp
                    ),
                    maxLines = if (isCompact) 3 else 4
                )
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            Text(
                text = "— ${data.quote.author}",
                style = TextStyle(
                    color = ColorProvider(data.primary),
                    fontSize = if (isCompact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.clickable(openAppAction("youcan://home"))
            )
        }
    }

    @Composable
    private fun UsageWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean
    ) {
        val hours = data.usageTotalMins / 60
        val mins = data.usageTotalMins % 60
        val screenTimeStr = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://usage")),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isWide && !isCompact) {
                    AnimatedStatusHeaderPill("● DIGITAL BALANCE", data.syncStatusLabel)
                } else {
                    Text(
                        text = "● BALANCE",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            if (!data.hasUsagePermission) {
                Text(
                    text = "Access Off",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFFB74D)),
                        fontSize = if (isCompact) 15.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Grant Usage Access",
                        style = TextStyle(color = ColorProvider(data.primary), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                Text(
                    text = screenTimeStr,
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 19.sp else 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Text(
                    text = if (data.topDistractingApp.isNotBlank()) "⚠️ Top: ${data.topDistractingApp}" else "🌿 Mindful Usage",
                    style = TextStyle(
                        color = ColorProvider(if (data.topDistractingApp.isNotBlank()) Color(0xFFFFB74D) else data.primary),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun AnalyticsWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean
    ) {
        val weekHours = String.format("%.1f", data.weekTotalMinutes / 60.0)
        val weeklyTargetMins = (data.streakData.dailyGoalMinutes.coerceAtLeast(30)) * 7
        val weeklyProgress = (data.weekTotalMinutes.toFloat() / weeklyTargetMins.toFloat()).coerceIn(0f, 1f)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://analytics")),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isWide && !isCompact) {
                    AnimatedStatusHeaderPill("● WEEKLY INSIGHTS", data.syncStatusLabel)
                } else {
                    Text(
                        text = "● ANALYTICS",
                        style = TextStyle(
                            color = ColorProvider(data.primary),
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                WidgetRefreshButton(tintColor = data.textLight, compact = isCompact)
            }

            Spacer(modifier = GlanceModifier.height(2.dp))

            Text(
                text = "$weekHours hrs",
                style = TextStyle(
                    color = ColorProvider(data.textLight),
                    fontSize = if (isCompact) 19.sp else 25.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            Text(
                text = "🎯 ${data.weekCompletedCount} sessions this week",
                style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(4.dp))
            LinearProgressIndicator(
                progress = weeklyProgress,
                modifier = GlanceModifier.fillMaxWidth().height(3.dp).cornerRadius(2.dp),
                color = ColorProvider(data.primary),
                backgroundColor = ColorProvider(Color.White.copy(alpha = 0.12f))
            )
        }
    }

    private fun openAppAction(uriString: String): androidx.glance.action.Action {
        return actionRunCallback<OpenDeepLinkActionCallback>(
            actionParametersOf(UriActionKey to uriString)
        )
    }
}

// Specialized Preset Widget Implementations
class TasksGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.TASKS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class RemindersGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.REMINDERS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class CountdownGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.COUNTDOWN,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class StreakGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.STREAK,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class DashboardGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.TASKS,
    defaultComp2 = WidgetComponent.STREAK,
    defaultLayoutMode = WidgetLayoutMode.COMBO_HORIZONTAL,
    isPresetWidget = false
)

class AnalyticsGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.ANALYTICS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class QuoteGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.QUOTE,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class UsageGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.USAGE,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

// Specialized Receivers
class TasksWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasksGlanceWidget()
}

class RemindersWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemindersGlanceWidget()
}

class CountdownWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()
}

class StreakWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakGlanceWidget()
}

class DashboardWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DashboardGlanceWidget()
}

class AnalyticsWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AnalyticsGlanceWidget()
}

class QuoteWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuoteGlanceWidget()
}

class UsageWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UsageGlanceWidget()
}
