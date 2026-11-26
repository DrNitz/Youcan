package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.preferences.AmbientSoundType
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.blocker.AppBlockerService
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.service.timer.TimerStateManager
import com.drnitz.youcan.ui.timer.TimerViewModel

/**
 * Main Interactive Lofi Study Room Screen.
 * Centerpiece of the focus experience connecting room objects to core app features.
 */
@Composable
fun LofiStudyRoomScreen(
    userPreferences: UserPreferences,
    onSwitchToZenClock: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TimerViewModel? = null,
    onNavigateToCountdowns: (() -> Unit)? = null,
    onNavigateToBlocker: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val snapshot by if (viewModel != null) {
        viewModel.snapshot.collectAsStateWithLifecycle()
    } else {
        TimerStateManager.snapshot.collectAsStateWithLifecycle()
    }
    val tasks by if (viewModel != null) {
        viewModel.todayTasks.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(emptyList<com.drnitz.youcan.domain.model.TaskItem>()) }
    }
    val nearestCountdown by if (viewModel != null) {
        viewModel.nearestCountdown.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf<com.drnitz.youcan.domain.model.CountdownItem?>(null) }
    }
    val isBlockerActive by AppBlockerService.isServiceRunning.collectAsStateWithLifecycle()

    var showTasksSheet by remember { mutableStateOf(false) }
    var showQuotesSheet by remember { mutableStateOf(false) }
    var showDurationDialog by remember { mutableStateOf(false) }
    var showBlockerDialog by remember { mutableStateOf(false) }

    val categoryQuotes = remember(userPreferences.quoteCategory) {
        QuoteProvider.getQuotesForCategory(userPreferences.quoteCategory)
    }
    var quoteIndex by remember { mutableIntStateOf(0) }
    val currentQuote = remember(quoteIndex, categoryQuotes) {
        if (categoryQuotes.isNotEmpty()) categoryQuotes[quoteIndex % categoryQuotes.size] else null
    }

    val isRaining = userPreferences.ambientSoundType == AmbientSoundType.PINK_RAIN

    // Keep procedural audio engine in sync with user preferences
    LaunchedEffect(userPreferences.ambientSoundType, userPreferences.ambientSoundVolume) {
        val engine = YoucanApplication.instance.ambientAudioEngine
        if (userPreferences.ambientSoundType != AmbientSoundType.NONE) {
            engine.play(userPreferences.ambientSoundType, userPreferences.ambientSoundVolume)
        } else {
            engine.stop()
        }
    }

    val bottomClearance = rememberBottomOverlayClearance(basePadding = 6.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // ── Top Bar: Segmented Switch & Status Pill ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mode Toggle: [ 🛋️ Study Room ] [ ⏱️ Zen Clock ]
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Weekend, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Room", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }

                    Surface(
                        onClick = onSwitchToZenClock,
                        shape = CircleShape,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Zen Dial", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Streak & Goal Badge
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = Color(0xFFF6AD55),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${userPreferences.focusDurationMinutes}m Goal",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // ── Main Visual Centerpiece: Lofi Study Room Scene ──
        LofiStudyRoomScene(
            snapshot = snapshot,
            tasks = tasks,
            countdown = nearestCountdown,
            quote = currentQuote,
            deskLampOn = userPreferences.deskLampOn,
            isRaining = isRaining,
            blockerEnabled = isBlockerActive,
            onToggleTimer = {
                if (snapshot.status == TimerStatus.RUNNING) {
                    FocusTimerService.pauseTimer(context)
                } else if (snapshot.status == TimerStatus.PAUSED) {
                    FocusTimerService.resumeTimer(context)
                } else {
                    FocusTimerService.startTimer(context)
                }
            },
            onSelectDuration = { showDurationDialog = true },
            onToggleTask = { task -> viewModel?.toggleTask(task) },
            onOpenTasksSheet = { showTasksSheet = true },
            onOpenCountdowns = { onNavigateToCountdowns?.invoke() },
            onOpenQuotes = { showQuotesSheet = true },
            onStartTeaBreak = {
                FocusTimerService.startTimer(context, subject = "Tea Break", customDurationMinutes = 5)
            },
            onToggleLamp = {
                viewModel?.setDeskLampOn(!userPreferences.deskLampOn)
            },
            onToggleRain = {
                val next = if (isRaining) AmbientSoundType.NONE else AmbientSoundType.PINK_RAIN
                viewModel?.setAmbientSound(next)
            },
            onOpenBlocker = { showBlockerDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 4.dp)
        )

        // ── Bottom Docked Soundscape Bar ──
        AmbientSoundscapeBar(
            currentSound = userPreferences.ambientSoundType,
            currentVolume = userPreferences.ambientSoundVolume,
            onSoundSelected = { type ->
                viewModel?.setAmbientSound(type)
            },
            onVolumeChanged = { vol ->
                viewModel?.setAmbientSound(userPreferences.ambientSoundType, vol)
                YoucanApplication.instance.ambientAudioEngine.setVolume(vol)
            }
        )
    }

    // ── Bottom Sheets & Dialogs ──
    if (showTasksSheet) {
        StudyTasksBottomSheet(
            tasks = tasks,
            onToggleTask = { task -> viewModel?.toggleTask(task) },
            onAddTask = { text -> viewModel?.addQuickTask(text) },
            onDismiss = { showTasksSheet = false }
        )
    }

    if (showQuotesSheet) {
        StudyQuoteBottomSheet(
            quote = currentQuote,
            onShuffleQuote = {
                if (categoryQuotes.isNotEmpty()) {
                    quoteIndex = (quoteIndex + 1) % categoryQuotes.size
                }
            },
            onDismiss = { showQuotesSheet = false }
        )
    }

    if (showDurationDialog) {
        StudyDurationDialog(
            currentDuration = userPreferences.focusDurationMinutes,
            onSelectDuration = { mins -> viewModel?.updateFocusDuration(mins) },
            onDismiss = { showDurationDialog = false }
        )
    }

    if (showBlockerDialog) {
        AlertDialog(
            onDismissRequest = { showBlockerDialog = false },
            title = { Text("Distraction Shield") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isBlockerActive) "Shield is actively blocking distracting apps while you study."
                        else "Turn on the shield to automatically block social media and games while you focus.",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Distraction Shield", fontWeight = FontWeight.Bold)
                        Switch(
                            checked = isBlockerActive,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (PermissionHelper.hasOverlayPermission(context) && PermissionHelper.hasUsageStatsPermission(context)) {
                                        viewModel?.setAppBlockerEnabled(true)
                                        AppBlockerService.start(context)
                                    } else {
                                        onNavigateToBlocker?.invoke()
                                    }
                                } else {
                                    viewModel?.setAppBlockerEnabled(false)
                                    AppBlockerService.stop(context)
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockerDialog = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBlockerDialog = false
                    onNavigateToBlocker?.invoke()
                }) {
                    Text("Manage Blocked Apps")
                }
            }
        )
    }
}
