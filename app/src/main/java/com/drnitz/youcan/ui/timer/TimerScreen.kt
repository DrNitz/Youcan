package com.drnitz.youcan.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.overlay.FloatingOverlayService
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.service.timer.TimerStateManager
import com.drnitz.youcan.ui.navigation.LucideIcons
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Astryx by Meta-inspired Focus Screen.
 *
 * Streamlined, distraction-free Pomodoro sanctuary:
 * - Minimalist 3-pill top toolbar (Subject, Note, Options) replacing clutter
 * - Calm, cohesive dark obsidian theme without jarring neon colors
 * - Tactile quick-duration pills (15m, 25m, 45m, 60m)
 * - Hero Astryx Start pill when idle; balanced 3-button dock when running
 * - Fully responsive across compact phones (Realme C2), foldables, and landscape tablets.
 */
@Composable
fun TimerScreen(
    userPreferences: UserPreferences,
    modifier: Modifier = Modifier,
    viewModel: TimerViewModel? = null,
    onNavigateToCountdowns: (() -> Unit)? = null,
    onNavigateToBlocker: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    val snapshot by if (viewModel != null) {
        viewModel.snapshot.collectAsStateWithLifecycle()
    } else {
        TimerStateManager.snapshot.collectAsStateWithLifecycle()
    }

    val isDetailsRevealed by if (viewModel != null) {
        viewModel.isDetailsRevealed.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(false) }
    }

    var localRevealed by remember { mutableStateOf(false) }
    val effectiveRevealed = if (viewModel != null) isDetailsRevealed else localRevealed

    fun toggleReveal() {
        if (viewModel != null) {
            viewModel.toggleDetailsRevealed()
        } else {
            localRevealed = !localRevealed
        }
    }

    var showSubjectDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }

    val isFloatingActive by FloatingOverlayService.isServiceRunning.collectAsStateWithLifecycle()

    val isBlockerActive = userPreferences.appBlockerEnabled
    val toggleBlocker: () -> Unit = {
        val next = !isBlockerActive
        if (next) {
            if (PermissionHelper.hasOverlayPermission(context) && PermissionHelper.hasUsageStatsPermission(context)) {
                viewModel?.setAppBlockerEnabled(true)
                com.drnitz.youcan.service.blocker.AppBlockerService.start(context)
            } else {
                showOverlayPermissionDialog = true
            }
        } else {
            viewModel?.setAppBlockerEnabled(false)
            com.drnitz.youcan.service.blocker.AppBlockerService.stop(context)
        }
    }

    val toggleFloatingTimer: () -> Unit = {
        if (isFloatingActive) {
            FloatingOverlayService.stop(context)
        } else {
            if (PermissionHelper.hasOverlayPermission(context)) {
                FloatingOverlayService.start(context)
            } else {
                showOverlayPermissionDialog = true
            }
        }
    }

    val activeCategoryQuotes = remember(userPreferences.quoteCategory) {
        QuoteProvider.getQuotesForCategory(userPreferences.quoteCategory)
    }
    val initialQuoteIndex = remember(userPreferences.quoteCategory) {
        val day = LocalDate.now().toEpochDay()
        val size = activeCategoryQuotes.size
        if (size > 0) ((day % size).toInt() + size) % size else 0
    }
    var currentQuoteIndex by remember(userPreferences.quoteCategory) { mutableIntStateOf(initialQuoteIndex) }
    val currentQuote = remember(currentQuoteIndex, userPreferences.quoteCategory) {
        QuoteProvider.getQuoteByIndex(currentQuoteIndex, userPreferences.quoteCategory)
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    LaunchedEffect(snapshot.status) {
        if (snapshot.status == TimerStatus.RUNNING && !FocusTimerService.isRunning()) {
            FocusTimerService.resumeTimer(context)
        }
        if (snapshot.status != TimerStatus.RUNNING) {
            if (viewModel != null) viewModel.setDetailsRevealed(false) else localRevealed = false
        }
    }

    // Auto-hide controls in screensaver mode after 12s
    LaunchedEffect(effectiveRevealed, snapshot.status) {
        if (effectiveRevealed && snapshot.status == TimerStatus.RUNNING) {
            delay(12_000)
            if (viewModel != null) viewModel.setDetailsRevealed(false) else localRevealed = false
        }
    }

    val showDetails = snapshot.status != TimerStatus.RUNNING || effectiveRevealed
    val screensaverMode = userPreferences.focusScreensaverEnabled && snapshot.status == TimerStatus.RUNNING
    val screensaverResting = screensaverMode && !effectiveRevealed

    LaunchedEffect(screensaverResting) {
        if (!screensaverResting) return@LaunchedEffect
        while (true) {
            delay(30_000)
            if (activeCategoryQuotes.isNotEmpty()) {
                currentQuoteIndex = (currentQuoteIndex + 1) % activeCategoryQuotes.size
            }
        }
    }



    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (snapshot.status == TimerStatus.RUNNING) {
                    toggleReveal()
                }
            }
    ) {
        val app = context.applicationContext as? com.drnitz.youcan.YoucanApplication
        val liveVideoSource = remember(
            userPreferences.backgroundType,
            userPreferences.liveWallpaperId,
            userPreferences.customVideoUri
        ) {
            app?.liveWallpaperManager?.resolveActiveVideoSource(
                backgroundType = userPreferences.backgroundType,
                liveWallpaperId = userPreferences.liveWallpaperId,
                customVideoUri = userPreferences.customVideoUri
            )
        }

        // Serene Focus Canvas & Live Video Wallpaper Background
        com.drnitz.youcan.core.backgrounds.TimerBackgroundView(
            backgroundType = userPreferences.backgroundType,
            customWallpaperUri = userPreferences.customWallpaperUri,
            liveVideoSource = liveVideoSource,
            wallpaperBlurRadius = userPreferences.wallpaperBlurRadius,
            wallpaperDimAlpha = userPreferences.wallpaperDimAlpha,
            reducedMotionOverride = userPreferences.reducedMotionOverride
        )

        val focusOverlayColors = MaterialTheme.colorScheme.copy(
            onSurface = Color(0xFFF3F4F6),
            onSurfaceVariant = Color(0xFFD1D5DB),
            onBackground = Color(0xFFF3F4F6),
            surfaceContainerHigh = Color(0xCC1E242B),
            surfaceContainerHighest = Color(0xD9272F38),
            surfaceContainer = Color(0xCC171C22)
        )

        MaterialTheme(colorScheme = focusOverlayColors) {
        if (screensaverResting) {
            FocusScreensaverStage(
                snapshot = snapshot,
                clockStyle = userPreferences.clockStyle,
                quote = currentQuote
            )
        } else if (isLandscape) {
            val isCompactHeight = configuration.screenHeightDp < 480
            val landscapeRingSize = when {
                configuration.screenHeightDp < 420 -> 176.dp
                configuration.screenHeightDp < 560 -> 216.dp
                configuration.screenWidthDp >= 840 -> 340.dp
                else -> 260.dp
            }
            val landscapeStrokeWidth = if (configuration.screenWidthDp >= 840 && !isCompactHeight) 14.dp else 10.dp

            // Adaptive horizontal 2-pane layout for wide screens and landscape
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(
                        horizontal = if (isCompactHeight) 16.dp else 36.dp,
                        vertical = if (isCompactHeight) 8.dp else 16.dp
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    TimerRing(
                        snapshot = snapshot,
                        clockStyle = userPreferences.clockStyle,
                        size = landscapeRingSize,
                        strokeWidth = landscapeStrokeWidth
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isCompactHeight) 8.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(
                        space = if (isCompactHeight) 10.dp else 16.dp,
                        alignment = Alignment.CenterVertically
                    )
                ) {
                    // Top Toolbar
                    AstryxFocusToolbar(
                        subject = snapshot.subject,
                        note = snapshot.note,
                        onOpenSubject = { showSubjectDialog = true },
                        onOpenNote = { showNoteDialog = true },
                        onOpenOptions = { showOptionsDialog = true }
                    )

                    // Quick duration pills when IDLE
                    if (snapshot.status == TimerStatus.IDLE || snapshot.status == TimerStatus.COMPLETED) {
                        AstryxDurationPills(
                            totalSeconds = snapshot.totalSeconds,
                            onSelectMinutes = { mins ->
                                haptic.lightClick()
                                TimerStateManager.reset(mins * 60)
                            }
                        )
                    }

                    TimerControls(
                        status = snapshot.status,
                        onStart = {
                            if (viewModel != null) viewModel.setDetailsRevealed(false) else localRevealed = false
                            viewModel?.startTimer(context, snapshot.subject, snapshot.note)
                                ?: FocusTimerService.startTimer(context, snapshot.subject, snapshot.note)
                        },
                        onPause = {
                            viewModel?.pauseTimer(context) ?: FocusTimerService.pauseTimer(context)
                        },
                        onResume = {
                            viewModel?.resumeTimer(context) ?: FocusTimerService.resumeTimer(context)
                        },
                        onStop = {
                            viewModel?.stopTimer(context) ?: FocusTimerService.stopTimer(context)
                        },
                        onSkip = {
                            viewModel?.skipPhase(context) ?: FocusTimerService.skipPhase(context)
                        }
                    )

                    // Quote Banner
                    TimerQuoteBannerCompact(
                        quote = currentQuote,
                        onClick = {
                            if (activeCategoryQuotes.isNotEmpty()) {
                                currentQuoteIndex = (currentQuoteIndex + 1) % activeCategoryQuotes.size
                            }
                        }
                    )
                }
            }
        } else {
            // Portrait Layout: Streamlined, beautiful, zero-clutter
            val ringSize = when {
                configuration.screenHeightDp < 680 -> 195.dp
                configuration.screenHeightDp < 780 -> 215.dp
                else -> 240.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {


                // 1. Top Minimalist Astryx Toolbar (3 compact pills)
                AnimatedVisibility(
                    visible = showDetails,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(150))
                ) {
                    AstryxFocusToolbar(
                        subject = snapshot.subject,
                        note = snapshot.note,
                        onOpenSubject = { showSubjectDialog = true },
                        onOpenNote = { showNoteDialog = true },
                        onOpenOptions = { showOptionsDialog = true }
                    )
                }

                if (snapshot.status == TimerStatus.RUNNING) {
                    Text(
                        text = when {
                            screensaverMode -> "Tap to hide controls"
                            effectiveRevealed -> "Tap screen to focus"
                            else -> "Tap screen to reveal details"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // 2. Hero Center Clock Face
                TimerRing(
                    snapshot = snapshot,
                    clockStyle = userPreferences.clockStyle,
                    size = ringSize
                )

                // 3. Quick Duration Pills (when IDLE)
                if (snapshot.status == TimerStatus.IDLE || snapshot.status == TimerStatus.COMPLETED) {
                    AstryxDurationPills(
                        totalSeconds = snapshot.totalSeconds,
                        onSelectMinutes = { mins ->
                            haptic.lightClick()
                            TimerStateManager.reset(mins * 60)
                        }
                    )
                }

                // 4. Primary Controls (Start Focus pill or 3-button dock)
                TimerControls(
                    status = snapshot.status,
                    onStart = {
                        if (viewModel != null) viewModel.setDetailsRevealed(false) else localRevealed = false
                        viewModel?.startTimer(context, snapshot.subject, snapshot.note)
                            ?: FocusTimerService.startTimer(context, snapshot.subject, snapshot.note)
                    },
                    onPause = {
                        viewModel?.pauseTimer(context) ?: FocusTimerService.pauseTimer(context)
                    },
                    onResume = {
                        viewModel?.resumeTimer(context) ?: FocusTimerService.resumeTimer(context)
                    },
                    onStop = {
                        viewModel?.stopTimer(context) ?: FocusTimerService.stopTimer(context)
                    },
                    onSkip = {
                        viewModel?.skipPhase(context) ?: FocusTimerService.skipPhase(context)
                    }
                )

                // 5. Subtle Inspiration Quote Banner
                AnimatedVisibility(
                    visible = showDetails,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(150))
                ) {
                    TimerQuoteBannerCompact(
                        quote = currentQuote,
                        onClick = {
                            if (activeCategoryQuotes.isNotEmpty()) {
                                currentQuoteIndex = (currentQuoteIndex + 1) % activeCategoryQuotes.size
                            }
                        }
                    )
                }
            }
        }
        }

        // Subject Picker Dialog
        if (showSubjectDialog) {
            AstryxSubjectDialog(
                currentSubject = snapshot.subject,
                onSubjectSelected = {
                    viewModel?.setSubject(it) ?: TimerStateManager.setSubject(it)
                },
                onDismiss = { showSubjectDialog = false }
            )
        }

        // Note Editor Dialog
        if (showNoteDialog) {
            SessionNoteDialog(
                initialNote = snapshot.note,
                onDismiss = { showNoteDialog = false },
                onSave = {
                    viewModel?.setNote(it) ?: TimerStateManager.setNote(it)
                    showNoteDialog = false
                }
            )
        }

        // Astryx Focus Options Dialog (Unified display & PiP options)
        if (showOptionsDialog) {
            AstryxFocusOptionsDialog(
                currentStyle = userPreferences.clockStyle,
                isFloatingActive = isFloatingActive,
                onToggleFloating = toggleFloatingTimer,
                isBlockerActive = isBlockerActive,
                onToggleBlocker = toggleBlocker,
                onSelectClockStyle = { style ->
                    viewModel?.setClockStyle(style)
                },
                onDismiss = { showOptionsDialog = false }
            )
        }

        if (showOverlayPermissionDialog) {
            OverlayPermissionDialog(
                onConfirm = {
                    showOverlayPermissionDialog = false
                    PermissionHelper.openOverlaySettings(context)
                },
                onDismiss = { showOverlayPermissionDialog = false }
            )
        }
    }
}

/**
 * Top Minimalist Toolbar: Subject Pill, Note Pill, and Focus Options.
 */
@Composable
private fun AstryxFocusToolbar(
    subject: String,
    note: String,
    onOpenSubject: () -> Unit,
    onOpenNote: () -> Unit,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Subject Pill
        Surface(
            onClick = {
                haptic.lightClick()
                onOpenSubject()
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = LucideIcons.House,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = subject.ifBlank { "General Study" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = LucideIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Right Row: Note Pill & Options
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Note Pill
            Surface(
                onClick = {
                    haptic.lightClick()
                    onOpenNote()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = "Session Note",
                        tint = if (note.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    if (note.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = note.take(8) + if (note.length > 8) "…" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1
                        )
                    }
                }
            }

            // Focus Options Button (Replaces 6 cluttered chips with 1 clean action)
            MinTouchTargetBox(
                onClick = {
                    haptic.lightClick()
                    onOpenOptions()
                },
                clipShape = CircleShape
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                ) {
                    Box(
                        modifier = Modifier.size(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Focus Options",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Astryx Quick Duration Pills (15m, 25m, 45m, 60m).
 */
@Composable
private fun AstryxDurationPills(
    totalSeconds: Int,
    onSelectMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMins = totalSeconds / 60
    val durationOptions = listOf(15, 25, 45, 60)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (mins in durationOptions) {
            val isSelected = currentMins == mins
            Surface(
                onClick = { onSelectMinutes(mins) },
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                )
            ) {
                Text(
                    text = "${mins}m",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Compact, quiet quote banner for the focus stage.
 */
@Composable
private fun TimerQuoteBannerCompact(
    quote: Quote,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "“${quote.text}”",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = quote.author,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    letterSpacing = 0.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Unified Focus Options Dialog: Clock Style, Floating PiP, and Pin Widget.
 */
@Composable
private fun AstryxFocusOptionsDialog(
    currentStyle: ClockStyle,
    isFloatingActive: Boolean,
    onToggleFloating: () -> Unit,
    isBlockerActive: Boolean = false,
    onToggleBlocker: () -> Unit = {},
    onSelectClockStyle: (ClockStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = rememberHapticFeedback()
    val popularStyles = listOf(
        ClockStyle.MINIMAL_ZEN,
        ClockStyle.RETRO_FLIP,
        ClockStyle.TECHNICAL_STUDIO,
        ClockStyle.CLASSIC_ANALOG,
        ClockStyle.HOURGLASS_FLOW
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Focus Display & Options",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Clock Style Section
                Column {
                    Text(
                        text = "CLOCK FACE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    for (style in popularStyles) {
                        val isSelected = style == currentStyle
                        Surface(
                            onClick = {
                                haptic.lightClick()
                                onSelectClockStyle(style)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating PiP Timer Section
                Surface(
                    onClick = {
                        haptic.lightClick()
                        onToggleFloating()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Floating Timer (PiP)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Overlay over other study apps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isFloatingActive,
                            onCheckedChange = { onToggleFloating() }
                        )
                    }
                }

                // Focus Shield (App Blocker) Section
                Surface(
                    onClick = {
                        haptic.lightClick()
                        onToggleBlocker()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Focus Shield (App Blocker)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Block Instagram, X, browsers during study",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isBlockerActive,
                            onCheckedChange = { onToggleBlocker() }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

/**
 * Screen-saver stage for a running focus session: clock and a slowly rotating quote.
 */
@Composable
private fun FocusScreensaverStage(
    snapshot: TimerSnapshot,
    clockStyle: ClockStyle,
    quote: Quote,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val compact = maxHeight < 480.dp
        val dialSize = minOf(
            maxWidth * 0.44f,
            maxHeight * if (compact) 0.50f else 0.62f
        ).coerceIn(150.dp, 320.dp)
        val spacing = if (compact) 14.dp else 24.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = if (compact) 12.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TimerRing(
                snapshot = snapshot,
                clockStyle = clockStyle,
                size = dialSize,
                strokeWidth = if (dialSize >= 300.dp) 14.dp else 10.dp
            )

            Spacer(modifier = Modifier.height(spacing))

            AnimatedContent(
                targetState = quote,
                transitionSpec = {
                    fadeIn(tween(800)) togetherWith fadeOut(tween(400))
                },
                label = "ScreensaverQuote"
            ) { activeQuote ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "“${activeQuote.text}”",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontStyle = FontStyle.Italic,
                            fontSize = if (compact) 14.sp else 16.sp,
                            lineHeight = if (compact) 20.sp else 23.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                        textAlign = TextAlign.Center,
                        maxLines = if (compact) 3 else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 580.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeQuote.author,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayPermissionDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Floating Overlay Permission", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                "Youcan needs permission to draw over other applications to show the floating countdown timer pill.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
