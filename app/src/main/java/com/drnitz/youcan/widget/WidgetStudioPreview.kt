package com.drnitz.youcan.widget

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.R
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.StreakData
import java.time.LocalDate
import java.time.ZoneId

internal data class LivePreviewState(
    val tasks: List<DailyPlanEntity> = emptyList(),
    val reminders: List<StudyReminderEntity> = emptyList(),
    val countdowns: List<ExamCountdownEntity> = emptyList(),
    val countdownIndex: Int = 0,
    val streakData: StreakData = StreakData(),
    val weekTotalMinutes: Int = 0,
    val weekCompletedCount: Int = 0,
    val weeklyDayMinutes: List<Int> = List(7) { 0 },
    val hasUsagePermission: Boolean = true,
    val usageTotalMins: Long = 0L,
    val topDistractingApp: String = "",
    val topApps: List<AppUsageInfo> = emptyList(),
    val quoteCategory: QuoteCategory = QuoteCategory.GENERAL,
    val quotePool: List<Quote> = QuoteProvider.getQuotesForCategory(QuoteCategory.GENERAL),
    val quoteIndex: Int = 0
)

@Composable
internal fun InteractiveWidgetPreviewCard(
    layoutMode: WidgetLayoutMode,
    comp1: WidgetComponent,
    comp2: WidgetComponent,
    theme: WidgetBackgroundTheme,
    countdownStyle: CountdownWidgetStyle = CountdownWidgetStyle.RETRO_CALENDAR,
    scheduleStyle: ScheduleWidgetStyle = ScheduleWidgetStyle.TIMELINE_AXIS,
    quoteStyle: QuoteWidgetStyle = QuoteWidgetStyle.EDITORIAL_CARD,
    transparency: Float,
    useSampleData: Boolean,
    liveState: LivePreviewState,
    onToggleLiveTask: (DailyPlanEntity) -> Unit,
    onToggleLiveReminder: (StudyReminderEntity) -> Unit,
    onQuickLogLiveFocus: (Int) -> Unit
) {
    val animatedAlpha by animateFloatAsState(
        targetValue = transparency.coerceIn(0.25f, 1.0f),
        animationSpec = tween(200),
        label = "PreviewOpacity"
    )
    val animatedShellColor by animateColorAsState(
        targetValue = Color(theme.colorHex),
        animationSpec = tween(250),
        label = "PreviewShellColor"
    )
    val animatedBorderColor by animateColorAsState(
        targetValue = Color(theme.borderHex),
        animationSpec = tween(250),
        label = "PreviewBorderColor"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1013),
                        Color(0xFF15181E),
                        Color(0xFF0A0C0F)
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
                Text(
                    text = if (useSampleData) "SAMPLE PREVIEW" else "LIVE SYNC PREVIEW",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${theme.displayName.uppercase()} · ${(animatedAlpha * 100).toInt()}%",
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = animatedShellColor.copy(alpha = animatedAlpha)
                ),
                border = BorderStroke(1.dp, animatedBorderColor)
            ) {
                AnimatedContent(
                    targetState = Triple(layoutMode, comp1, comp2),
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(220))) togetherWith
                            fadeOut(tween(130))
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
                        val subCardColor = Color(theme.subCardHex).copy(alpha = animatedAlpha)
                        when (mode) {
                            WidgetLayoutMode.SINGLE -> {
                                InteractiveBentoDemo(
                                    component = leftComp,
                                    theme = theme,
                                    countdownStyle = countdownStyle,
                                    scheduleStyle = scheduleStyle,
                                    quoteStyle = quoteStyle,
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(subCardColor)
                                            .padding(10.dp)
                                    ) {
                                        InteractiveBentoDemo(
                                            component = leftComp,
                                            theme = theme,
                                            countdownStyle = countdownStyle,
                                            scheduleStyle = scheduleStyle,
                                            quoteStyle = quoteStyle,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(subCardColor)
                                            .padding(10.dp)
                                    ) {
                                        InteractiveBentoDemo(
                                            component = rightComp,
                                            theme = theme,
                                            countdownStyle = countdownStyle,
                                            scheduleStyle = scheduleStyle,
                                            quoteStyle = quoteStyle,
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(subCardColor)
                                            .padding(10.dp)
                                    ) {
                                        InteractiveBentoDemo(
                                            component = leftComp,
                                            theme = theme,
                                            countdownStyle = countdownStyle,
                                            scheduleStyle = scheduleStyle,
                                            quoteStyle = quoteStyle,
                                            isCompact = true,
                                            useSampleData = useSampleData,
                                            liveState = liveState,
                                            onToggleLiveTask = onToggleLiveTask,
                                            onToggleLiveReminder = onToggleLiveReminder,
                                            onQuickLogLiveFocus = onQuickLogLiveFocus
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(subCardColor)
                                            .padding(10.dp)
                                    ) {
                                        InteractiveBentoDemo(
                                            component = rightComp,
                                            theme = theme,
                                            countdownStyle = countdownStyle,
                                            scheduleStyle = scheduleStyle,
                                            quoteStyle = quoteStyle,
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
private fun InteractiveBentoDemo(
    component: WidgetComponent,
    theme: WidgetBackgroundTheme,
    countdownStyle: CountdownWidgetStyle,
    scheduleStyle: ScheduleWidgetStyle,
    quoteStyle: QuoteWidgetStyle,
    isCompact: Boolean,
    useSampleData: Boolean,
    liveState: LivePreviewState,
    onToggleLiveTask: (DailyPlanEntity) -> Unit,
    onToggleLiveReminder: (StudyReminderEntity) -> Unit,
    onQuickLogLiveFocus: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val accent = Color(theme.accentHex)
    val secondaryAccent = Color(theme.secondaryAccentHex)
    val textPrimary = Color(theme.textPrimaryHex)
    val textMuted = Color(theme.textMutedHex)
    val subCard = Color(theme.subCardHex)
    val track = Color(theme.trackHex)

    when (component) {
        WidgetComponent.TASKS -> {
            var sample1Done by rememberSaveable { mutableStateOf(true) }
            var sample2Done by rememberSaveable { mutableStateOf(false) }

            val tasksToShow = if (useSampleData) {
                listOf(
                    DailyPlanEntity(id = -1, dateEpochDay = 0, task = "Anatomy Ch. 4", isCompleted = sample1Done, startMinuteOfDay = 9 * 60 + 15),
                    DailyPlanEntity(id = -2, dateEpochDay = 0, task = "Physics Set 3", isCompleted = sample2Done, startMinuteOfDay = 10 * 60 + 30)
                )
            } else {
                liveState.tasks
            }
            val doneCount = tasksToShow.count { it.isCompleted }
            val pendingCount = (tasksToShow.size - doneCount).coerceAtLeast(0)
            val progress = if (tasksToShow.isNotEmpty()) doneCount.toFloat() / tasksToShow.size else 0f

            val axisBitmap = remember(theme, tasksToShow) {
                WidgetGraphicRenderer.renderScheduleAxis(
                    startHour = 8,
                    blocks = listOf(
                        WidgetGraphicRenderer.TimelineBlock(9.25f, 0.5f, accent, isActive = true),
                        WidgetGraphicRenderer.TimelineBlock(10.5f, 0.75f, secondaryAccent, isActive = false)
                    ),
                    axisLineColor = track,
                    labelColor = textMuted
                ).asImageBitmap()
            }
            val ringsBitmap = remember(theme, doneCount, tasksToShow.size) {
                val total = tasksToShow.size.coerceAtLeast(1)
                val ratio = (doneCount.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                WidgetGraphicRenderer.renderConcentricRingsGauge(
                    outerProgress = ratio,
                    innerProgress = if (doneCount > 0) (ratio * 0.85f).coerceIn(0.15f, 1f) else 0.1f,
                    centerTopText = "$doneCount/$total",
                    centerSubText = "DONE",
                    outerColor = accent,
                    innerColor = secondaryAccent,
                    trackColor = track,
                    textPrimaryColor = textPrimary,
                    textMutedColor = textMuted,
                    sizePx = 148
                ).asImageBitmap()
            }

            if (scheduleStyle == ScheduleWidgetStyle.AGENDA_SPOTLIGHT && !isCompact) {
                val todayDate = remember { LocalDate.now() }
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(subCard)
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(todayDate.dayOfWeek.name.take(3), color = secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${todayDate.dayOfMonth}", color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("$pendingCount left", color = textMuted, fontSize = 9.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PreviewHeader("SCHEDULE", textMuted, textPrimary, false, ctx)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            tasksToShow.take(3).forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (useSampleData) {
                                            if (task.id == -1L) sample1Done = !sample1Done else sample2Done = !sample2Done
                                        } else onToggleLiveTask(task)
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(if (task.isCompleted) track else accent))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = task.task,
                                        color = if (task.isCompleted) textMuted else textPrimary,
                                        fontSize = 11.sp,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(track)) {
                            Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(accent))
                        }
                    }
                }
            } else if (scheduleStyle == ScheduleWidgetStyle.RINGS_LIST && !isCompact) {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Image(bitmap = ringsBitmap, contentDescription = null, modifier = Modifier.width(92.dp).fillMaxHeight(), contentScale = ContentScale.Fit)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PreviewHeader("TODAY'S SCHEDULE", textMuted, textPrimary, false, ctx)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            tasksToShow.take(3).forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (useSampleData) {
                                            if (task.id == -1L) sample1Done = !sample1Done else sample2Done = !sample2Done
                                        } else onToggleLiveTask(task)
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.width(4.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(if (task.isCompleted) track else accent))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = task.task,
                                        color = if (task.isCompleted) textMuted else textPrimary,
                                        fontSize = 11.sp,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PreviewHeader("TODAY'S SCHEDULE", textMuted, textPrimary, isCompact, ctx)
                    if (scheduleStyle == ScheduleWidgetStyle.TIMELINE_AXIS && !isCompact) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$pendingCount Left",
                                color = textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Image(
                                bitmap = axisBitmap,
                                contentDescription = "Schedule timeline",
                                modifier = Modifier.weight(1f).height(30.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else if (scheduleStyle == ScheduleWidgetStyle.RINGS_LIST && isCompact) {
                        Image(bitmap = ringsBitmap, contentDescription = null, modifier = Modifier.fillMaxWidth().height(50.dp), contentScale = ContentScale.Fit)
                    } else {
                        Text(
                            text = "$pendingCount Left",
                            color = textPrimary,
                            fontSize = if (isCompact) 16.sp else 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        tasksToShow.take(if (isCompact) 2 else 3).forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (useSampleData) {
                                            if (task.id == -1L) sample1Done = !sample1Done else sample2Done = !sample2Done
                                        } else {
                                            onToggleLiveTask(task)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (task.isCompleted) track else accent)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = task.task,
                                    color = if (task.isCompleted) textMuted else textPrimary,
                                    fontSize = if (isCompact) 11.sp else 12.sp,
                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(track)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
            }
        }

        WidgetComponent.REMINDERS -> {
            var sample1On by rememberSaveable { mutableStateOf(true) }
            val list = if (useSampleData) {
                listOf(StudyReminderEntity(id = -1, title = "Evening Revision", hour = 20, minute = 0, daysOfWeek = "1,2,3,4,5", isEnabled = sample1On))
            } else {
                liveState.reminders
            }
            val first = list.firstOrNull()
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader("REMINDERS", textMuted, textPrimary, isCompact, ctx)
                Text(
                    text = first?.let { WidgetHelpers.formatTaskReminderTime(it.hour, it.minute) } ?: "--:--",
                    color = textPrimary,
                    fontSize = if (isCompact) 16.sp else 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    list.take(if (isCompact) 1 else 2).forEach { rem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (rem.isEnabled) secondaryAccent else track)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = rem.title,
                                color = textPrimary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (rem.isEnabled) accent else subCard)
                                    .clickable {
                                        if (useSampleData) sample1On = !sample1On else onToggleLiveReminder(rem)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (rem.isEnabled) "ON" else "OFF",
                                    color = if (rem.isEnabled && !theme.isLight) Color.Black else textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        WidgetComponent.COUNTDOWN -> {
            val zone = remember { ZoneId.systemDefault() }
            var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    kotlinx.coroutines.delay(30_000L)
                    nowMillis = System.currentTimeMillis()
                }
            }
            val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            val current = if (useSampleData) {
                ExamCountdownEntity(
                    id = -1,
                    title = "Pathology Final",
                    subject = "Medicine",
                    targetEpochMillis = nowMillis + 12L * 24 * 60 * 60 * 1000,
                    createdAtEpochMillis = nowMillis - 18L * 24 * 60 * 60 * 1000
                )
            } else {
                liveState.countdowns.getOrNull(
                    liveState.countdownIndex.coerceIn(0, (liveState.countdowns.size - 1).coerceAtLeast(0))
                )
            }
            val metrics = current?.let { WidgetHelpers.computeCountdownMetrics(it, nowMillis, today, zone) }
            val progress = metrics?.progress ?: 0.55f
            val badgeText = metrics?.badgeText ?: "12d"
            val kicker = metrics?.kickerText ?: "COUNTDOWN"
            val subLine = metrics?.let { "Day by day · ${it.subtitleText}" } ?: "Pick a goal to count down to"

            val visualBmp = remember(
                theme,
                countdownStyle,
                useSampleData,
                current?.id,
                current?.targetEpochMillis,
                metrics?.bigValueText,
                metrics?.unitLabel,
                metrics?.headerDateText,
                metrics?.progress,
                metrics?.daysLeft
            ) {
                val bigVal = metrics?.bigValueText ?: "12"
                val unit = metrics?.unitLabel ?: "DAYS"
                val header = metrics?.headerDateText ?: java.time.Instant.ofEpochMilli(nowMillis + 12L * 24 * 60 * 60 * 1000)
                    .atZone(zone)
                    .format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))
                    .uppercase()
                val diffDays = metrics?.daysLeft ?: 12L
                when (countdownStyle) {
                    CountdownWidgetStyle.RETRO_CALENDAR -> WidgetGraphicRenderer.renderRetroCalendarCard(
                        headerText = header,
                        bigValueText = bigVal,
                        unitText = unit,
                        headerColor = accent,
                        headerTextColor = if (theme.isLight) Color.White else Color.Black,
                        bodyColor = subCard,
                        borderColor = Color(theme.borderHex),
                        bodyTextColor = textPrimary,
                        mutedTextColor = textMuted
                    ).asImageBitmap()
                    CountdownWidgetStyle.FLIPPING_CALENDAR -> WidgetGraphicRenderer.renderFlipCalendarCard(
                        bigValueText = bigVal,
                        unitText = unit,
                        topHalfColor = subCard,
                        bottomHalfColor = track,
                        hingeColor = Color(theme.colorHex),
                        accentColor = accent,
                        textColor = textPrimary,
                        mutedTextColor = textMuted
                    ).asImageBitmap()
                    CountdownWidgetStyle.CONCENTRIC_CIRCLES -> WidgetGraphicRenderer.renderConcentricRingsGauge(
                        outerProgress = progress,
                        innerProgress = ((30L - diffDays.coerceIn(0L, 30L)) / 30f).coerceIn(0.12f, 1f),
                        centerTopText = metrics?.concentricTopText ?: "12d",
                        centerSubText = "LEFT",
                        outerColor = accent,
                        innerColor = secondaryAccent,
                        trackColor = track,
                        textPrimaryColor = textPrimary,
                        textMutedColor = textMuted
                    ).asImageBitmap()
                    CountdownWidgetStyle.PROGRESS_BAR -> null
                }
            }

            if (isCompact && visualBmp != null) {
                Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    PreviewHeader(kicker, textMuted, textPrimary, true, ctx)
                    Image(bitmap = visualBmp, contentDescription = null, modifier = Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                    Text(current?.title ?: "Set Countdown", color = textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            } else if (visualBmp != null) {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        bitmap = visualBmp,
                        contentDescription = "Countdown theme graphic",
                        modifier = Modifier.width(96.dp).fillMaxHeight(),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PreviewHeader(kicker, textMuted, textPrimary, false, ctx)
                        Spacer(modifier = Modifier.weight(1f))
                        Text(current?.title ?: "Set Countdown", color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(subLine, color = textMuted, fontSize = 10.sp, maxLines = 1)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(badgeText, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PreviewHeader(kicker, textMuted, textPrimary, isCompact, ctx)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(badgeText, color = accent, fontSize = if (isCompact) 18.sp else 24.sp, fontWeight = FontWeight.Bold)
                    Text(current?.title ?: "Set Countdown", color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(subLine, color = textMuted, fontSize = 10.sp, maxLines = 1)
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(track)) {
                        Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(accent))
                    }
                }
            }
        }

        WidgetComponent.STREAK -> {
            var sampleMins by rememberSaveable { mutableIntStateOf(75) }
            val streak = if (useSampleData) 9 else liveState.streakData.currentStreak
            val todayMins = if (useSampleData) sampleMins else liveState.streakData.todayMinutes
            val goal = (if (useSampleData) 120 else liveState.streakData.dailyGoalMinutes).coerceAtLeast(1)
            val gaugeBmp = remember(theme, streak, todayMins, goal) {
                WidgetGraphicRenderer.renderSemiCircularGauge(
                    progress = (todayMins.toFloat() / goal).coerceIn(0f, 1f),
                    accentColor = accent,
                    trackColor = track,
                    centerTopText = "${streak}d",
                    centerSubText = "$todayMins/${goal}M",
                    textPrimaryColor = textPrimary,
                    textMutedColor = textMuted
                ).asImageBitmap()
            }
            if (isCompact) {
                Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    PreviewHeader("STREAK", textMuted, textPrimary, true, ctx)
                    Image(bitmap = gaugeBmp, contentDescription = null, modifier = Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                }
            } else {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Image(bitmap = gaugeBmp, contentDescription = null, modifier = Modifier.width(124.dp).fillMaxHeight(), contentScale = ContentScale.Fit)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PreviewHeader("FOCUS STREAK", textMuted, textPrimary, false, ctx)
                        Spacer(modifier = Modifier.weight(1f))
                        Text("$todayMins / ${goal}m", color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent)
                                .clickable {
                                    if (useSampleData) sampleMins = (sampleMins + 30).coerceAtMost(240)
                                    else onQuickLogLiveFocus(30)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "+30m",
                                color = if (theme.isLight) Color.White else Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        WidgetComponent.ANALYTICS -> {
            val mins = if (useSampleData) listOf(65, 90, 45, 110, 80, 120, 75) else liveState.weeklyDayMinutes
            val total = if (useSampleData) mins.sum() else liveState.weekTotalMinutes
            val maxDay = (mins.maxOrNull() ?: 60).coerceAtLeast(90)
            val barsBmp = remember(theme, mins) {
                WidgetGraphicRenderer.renderWeeklyPillBars(
                    dayRatios = mins.map { it.toFloat() / maxDay },
                    dayLetters = listOf("M", "T", "W", "T", "F", "S", "S"),
                    activeDayIndex = (LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6),
                    accentColor = accent,
                    barTrackColor = track,
                    activeDayTextColor = if (theme.isLight) Color.White else Color.Black,
                    inactiveDayTextColor = textMuted
                ).asImageBitmap()
            }
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader("THIS WEEK FOCUS", textMuted, textPrimary, isCompact, ctx)
                Image(bitmap = barsBmp, contentDescription = null, modifier = Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                Text(
                    text = "${total / 60}h ${total % 60}m",
                    color = textPrimary,
                    fontSize = if (isCompact) 15.sp else 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        WidgetComponent.USAGE -> {
            val mins = if (useSampleData) 194L else liveState.usageTotalMins
            val topApp = if (useSampleData) "Instagram" else liveState.topDistractingApp
            val clusterBmp = remember(theme, liveState.topApps, useSampleData) {
                val entries = if (useSampleData) {
                    listOf(
                        WidgetGraphicRenderer.AppClusterEntry("com.instagram", "Instagram", true),
                        WidgetGraphicRenderer.AppClusterEntry("com.youtube", "YouTube", false),
                        WidgetGraphicRenderer.AppClusterEntry("com.chrome", "Chrome", false)
                    )
                } else {
                    liveState.topApps.map { WidgetGraphicRenderer.AppClusterEntry(it.packageName, it.appName, it.isDistracting) }
                }
                WidgetGraphicRenderer.renderAppClusterBitmap(ctx, entries, track, subCard).asImageBitmap()
            }
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader("TOTAL TIME", textMuted, textPrimary, isCompact, ctx)
                Text("${mins / 60}h ${mins % 60}m", color = textPrimary, fontSize = if (isCompact) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
                Image(bitmap = clusterBmp, contentDescription = null, modifier = Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                Text(
                    text = if (topApp.isNotBlank()) "Top distracting: $topApp" else "Balanced usage",
                    color = if (topApp.isNotBlank()) Color(0xFFFFD039) else accent,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }

        WidgetComponent.QUOTE -> {
            val quote = if (useSampleData) {
                Quote("Discipline is choosing between what you want now and what you want most.", "Abraham Lincoln", QuoteCategory.MOTIVATIONAL)
            } else {
                liveState.quotePool.getOrElse(liveState.quoteIndex) { QuoteProvider.quotes[0] }
            }
            val quoteMarkBmp = remember(theme) {
                WidgetGraphicRenderer.renderQuoteMarkBitmap(accent, sizePx = 56).asImageBitmap()
            }
            when (quoteStyle) {
                QuoteWidgetStyle.RETRO_PAPER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(subCard)
                            .padding(if (isCompact) 10.dp else 12.dp)
                    ) {
                        Image(bitmap = quoteMarkBmp, contentDescription = null, modifier = Modifier.size(if (isCompact) 18.dp else 22.dp))
                        Spacer(modifier = Modifier.weight(1f))
                        Text(quote.text, color = textPrimary, fontSize = if (isCompact) 11.sp else 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(track))
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(quote.author, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                QuoteWidgetStyle.CENTERED_PILL -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.width(28.dp).height(3.dp).clip(CircleShape).background(accent))
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "“${quote.text}”",
                            color = textPrimary,
                            fontSize = if (isCompact) 11.sp else 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(subCard)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(quote.author, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                QuoteWidgetStyle.SPLIT_INK -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(10.dp)
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "“${quote.text}”",
                            color = textPrimary,
                            fontSize = if (isCompact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(subCard)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(quote.author, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                QuoteWidgetStyle.EDITORIAL_CARD -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(subCard)
                            .padding(if (isCompact) 9.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(accent))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Spacer(modifier = Modifier.weight(1f))
                            Text("“${quote.text}”", color = textPrimary, fontSize = if (isCompact) 11.sp else 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Spacer(modifier = Modifier.weight(1f))
                            Text(quote.author, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(
    kicker: String,
    kickerColor: Color,
    iconTint: Color,
    compact: Boolean,
    context: android.content.Context
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = kicker,
            color = kickerColor,
            fontSize = if (compact) 9.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        MinTouchTargetBox(
            onClick = {
                WidgetHelpers.recordSyncTimestamp(context)
                WidgetUpdateHelper.updateAll(context)
                Toast.makeText(context, "Widgets synced", Toast.LENGTH_SHORT).show()
            },
            minWidth = 36.dp,
            minHeight = 36.dp,
            clipShape = CircleShape
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_widget_refresh),
                contentDescription = "Sync widgets",
                tint = iconTint.copy(alpha = 0.8f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
