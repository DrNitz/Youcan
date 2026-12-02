package com.drnitz.youcan.ui.countdowns

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.AppWindowWidthClass
import com.drnitz.youcan.core.designsystem.components.LiquidTabs
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.components.LiquidTabItem
import com.drnitz.youcan.core.designsystem.components.TactileButton
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberWindowWidthClass
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import com.drnitz.youcan.domain.model.CountdownRoadmapEngine
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import com.drnitz.youcan.ui.navigation.AppIcons

@Composable
fun CountdownsScreen(
    countdowns: List<CountdownItem>,
    onAddCountdown: (
        title: String,
        subject: String,
        targetEpochMillis: Long,
        reminderOffsetsMinutes: List<Int>,
        dailyTargetMinutes: Int,
        phases: List<CountdownPhaseItem>
    ) -> Unit,
    onDeleteCountdown: (CountdownItem) -> Unit,
    onUpdateCountdown: ((CountdownItem) -> Unit)? = null,
    onToggleReminderOffset: ((CountdownItem, Int) -> Unit)? = null,
    onStartFocus: ((subject: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCountdown by remember { mutableStateOf<CountdownItem?>(null) }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val now = remember { System.currentTimeMillis() }

    val sortedCountdowns = remember(countdowns) {
        countdowns.sortedBy { it.targetEpochMillis }
    }

    val upcomingCountdowns = remember(sortedCountdowns, now) {
        sortedCountdowns.filter { it.targetEpochMillis > now }
    }

    val passedCountdowns = remember(sortedCountdowns, now) {
        sortedCountdowns.filter { it.targetEpochMillis <= now }
    }

    val urgentCountdowns = remember(upcomingCountdowns, now) {
        upcomingCountdowns.filter {
            val remainingSecs = (it.targetEpochMillis - now) / 1000
            remainingSecs <= 7 * 86400
        }
    }

    val heroCountdown = remember(upcomingCountdowns, sortedCountdowns) {
        upcomingCountdowns.firstOrNull() ?: sortedCountdowns.firstOrNull()
    }

    val countdownTabs = remember(sortedCountdowns.size, upcomingCountdowns.size, urgentCountdowns.size, passedCountdowns.size) {
        listOf(
            LiquidTabItem(
                title = "All",
                count = sortedCountdowns.size
            ),
            LiquidTabItem(
                title = "Urgent",
                icon = AppIcons.Flame,
                count = urgentCountdowns.size
            ),
            LiquidTabItem(
                title = "Upcoming",
                icon = AppIcons.CalendarDays,
                count = upcomingCountdowns.size
            ),
            LiquidTabItem(
                title = "Archive ★",
                count = passedCountdowns.size
            )
        )
    }

    val filteredCountdowns = remember(selectedTabIndex, sortedCountdowns, urgentCountdowns, upcomingCountdowns, passedCountdowns, heroCountdown) {
        when (selectedTabIndex) {
            1 -> urgentCountdowns.filter { it.id != heroCountdown?.id }
            2 -> upcomingCountdowns.filter { it.id != heroCountdown?.id }
            3 -> passedCountdowns
            else -> sortedCountdowns.filter { it.id != heroCountdown?.id }
        }
    }

    val widthClass = rememberWindowWidthClass()
    val bottomClearance = rememberBottomOverlayClearance()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Countdowns",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    TactileButton(
                        onClick = {
                            haptic.lightClick()
                            showAddDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            if (sortedCountdowns.isEmpty()) {
                item {
                    YoucanCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Clear Horizon",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "No upcoming countdowns scheduled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            TactileButton(
                                onClick = {
                                    haptic.lightClick()
                                    showAddDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Icon(
                                    imageVector = AppIcons.Plus,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Countdown")
                            }
                        }
                    }
                }
            } else {
                if (heroCountdown != null) {
                    item {
                        HeroCountdownCard(
                            countdown = heroCountdown,
                            onStartFocus = { subject -> onStartFocus?.invoke(subject) },
                            onEdit = if (onUpdateCountdown != null) {
                                { editingCountdown = heroCountdown }
                            } else null
                        )
                    }
                }

                if (sortedCountdowns.size > 1 || passedCountdowns.isNotEmpty()) {
                    item {
                        LiquidTabs(
                            tabs = countdownTabs,
                            selectedIndex = selectedTabIndex,
                            onTabSelected = { selectedTabIndex = it }
                        )
                    }

                    if (selectedTabIndex == 3 && passedCountdowns.isNotEmpty()) {
                        val archivedStars = passedCountdowns.sumOf { it.earnedStarsCount }
                        val archivedMinutes = passedCountdowns.sumOf { it.totalFocusedMinutes }
                        item {
                            YoucanCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "MILESTONE ARCHIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${passedCountdowns.size} completed • ${CountdownRoadmapEngine.formatDurationShort(archivedMinutes)} logged",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "★ $archivedStars",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = androidx.compose.ui.graphics.Color(0xFFF5B700)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredCountdowns.isEmpty()) {
                        item {
                            YoucanCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp, horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No other countdowns in this category",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }
                    } else if (widthClass == AppWindowWidthClass.COMPACT) {
                        items(filteredCountdowns, key = { it.id }) { item ->
                            ModernCountdownCard(
                                countdown = item,
                                onDelete = { onDeleteCountdown(item) },
                                onStartFocus = { subject -> onStartFocus?.invoke(subject) },
                                onEdit = if (onUpdateCountdown != null) {
                                    { editingCountdown = item }
                                } else null,
                                onToggleReminderOffset = onToggleReminderOffset
                            )
                        }
                    } else {
                        items(filteredCountdowns.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                for (item in pair) {
                                    ModernCountdownCard(
                                        countdown = item,
                                        onDelete = { onDeleteCountdown(item) },
                                        onStartFocus = { subject -> onStartFocus?.invoke(subject) },
                                        onEdit = if (onUpdateCountdown != null) {
                                            { editingCountdown = item }
                                        } else null,
                                        onToggleReminderOffset = onToggleReminderOffset,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCountdownDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, subject, targetMillis, reminderOffsets, dailyTargetMins, phases ->
                onAddCountdown(title, subject, targetMillis, reminderOffsets, dailyTargetMins, phases)
                showAddDialog = false
            }
        )
    }

    editingCountdown?.let { target ->
        AddCountdownDialog(
            editingCountdown = target,
            onDismiss = { editingCountdown = null },
            onSave = { title, subject, targetMillis, reminderOffsets, dailyTargetMins, phases ->
                onUpdateCountdown?.invoke(
                    target.copy(
                        title = title,
                        subject = subject,
                        targetEpochMillis = targetMillis,
                        reminderOffsetsMinutes = reminderOffsets,
                        dailyTargetMinutes = dailyTargetMins,
                        phases = phases
                    )
                )
                editingCountdown = null
            }
        )
    }
}
