package com.drnitz.youcan.ui.blocker

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.core.designsystem.YoucanTheme
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.repository.MascotRepository
import com.drnitz.youcan.domain.model.MascotContext
import com.drnitz.youcan.domain.model.MascotDialogueProvider
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.timer.TimerStateManager
import com.drnitz.youcan.ui.mascot.MascotSpeechCompanion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Adaptive, accessible Focus Shield distraction blocker screen.
 *
 * Reflows across phones, short landscape screens, and tablets while applying the user's
 * active theme, safe drawing insets, truly transparent interactive mascot, tabular timer
 * telemetry, conditional quote rendering, and a 2-second press-and-hold mindful break pass.
 */
@Composable
fun BlockOverlayScreen(
    blockedPackage: String,
    blockedAppName: String,
    quoteText: String = "",
    quoteAuthor: String = "",
    showQuote: Boolean = true,
    allowEmergencyPass: Boolean = true,
    emergencyPassMinutes: Int = 1,
    isFloatingWindow: Boolean = false,
    canGrantCloseWindowGrace: Boolean = true,
    mascot: MascotItem? = null,
    darkThemeOverride: Boolean? = null,
    amoledMode: Boolean = false,
    pomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK,
    themeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM,
    reducedMotionOverride: Boolean = false,
    onRequestCloseFloatingWindow: () -> Unit = {},
    onEmergencyPassGranted: () -> Unit = {},
    onEmergencyPassWithMinutes: (Int) -> Unit = { _ -> onEmergencyPassGranted() },
    onDismissOverlay: () -> Unit = {}
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedDark = darkThemeOverride ?: systemDark

    YoucanTheme(
        darkTheme = resolvedDark,
        amoled = amoledMode,
        pomodoroTheme = pomodoroTheme,
        themeStyle = themeStyle
    ) {
        val timerSnapshot by TimerStateManager.snapshot.collectAsStateWithLifecycle()
        BlockOverlayContent(
            blockedPackage = blockedPackage,
            blockedAppName = blockedAppName,
            timerSnapshot = timerSnapshot,
            quoteText = quoteText,
            quoteAuthor = quoteAuthor,
            showQuote = showQuote,
            allowEmergencyPass = allowEmergencyPass,
            emergencyPassMinutes = emergencyPassMinutes.coerceIn(1, 5),
            isFloatingWindow = isFloatingWindow,
            canGrantCloseWindowGrace = canGrantCloseWindowGrace,
            mascot = mascot,
            reducedMotionOverride = reducedMotionOverride,
            onRequestCloseFloatingWindow = onRequestCloseFloatingWindow,
            onEmergencyPassGranted = onEmergencyPassGranted,
            onEmergencyPassWithMinutes = onEmergencyPassWithMinutes,
            onDismissOverlay = onDismissOverlay
        )
    }
}

@Composable
private fun BlockOverlayContent(
    blockedPackage: String,
    blockedAppName: String,
    timerSnapshot: TimerSnapshot,
    quoteText: String,
    quoteAuthor: String,
    showQuote: Boolean,
    allowEmergencyPass: Boolean,
    emergencyPassMinutes: Int,
    isFloatingWindow: Boolean,
    canGrantCloseWindowGrace: Boolean,
    mascot: MascotItem?,
    reducedMotionOverride: Boolean,
    onRequestCloseFloatingWindow: () -> Unit,
    onEmergencyPassGranted: () -> Unit,
    onEmergencyPassWithMinutes: (Int) -> Unit = { _ -> onEmergencyPassGranted() },
    onDismissOverlay: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    val systemAnimatorOff by produceState(initialValue = false, context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
        }
    }
    val reducedMotion = reducedMotionOverride || systemAnimatorOff

    val messageSeed = remember(blockedPackage, mascot?.id) {
        ((System.currentTimeMillis() / 1000L) % Int.MAX_VALUE).toInt()
    }
    var mascotTapCount by remember(blockedPackage, mascot?.id) {
        mutableIntStateOf(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isPhoneLandscape = maxWidth > maxHeight && maxHeight < 520.dp
        val isLargeTablet = maxWidth >= 840.dp && maxHeight >= 520.dp
        val isMediumSplit = (maxWidth in 600.dp..839.dp) || isPhoneLandscape
        val useTwoPane = isLargeTablet || isMediumSplit

        val heroAvatarSize = when {
            isLargeTablet -> if (maxHeight < 660.dp) 196.dp else 232.dp
            isPhoneLandscape -> 148.dp
            isMediumSplit -> 188.dp
            maxHeight < 640.dp -> 128.dp
            else -> 160.dp
        }
        val heroBubbleMaxWidth = when {
            isLargeTablet -> 256.dp
            useTwoPane -> 236.dp
            else -> (maxWidth - 52.dp).coerceIn(168.dp, 240.dp)
        }
        val outerHorizontalPad = when {
            isLargeTablet -> 36.dp
            useTwoPane -> 24.dp
            else -> 18.dp
        }
        val outerVerticalPad = when {
            isLargeTablet -> 24.dp
            useTwoPane -> 16.dp
            else -> 14.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = outerHorizontalPad,
                    vertical = outerVerticalPad
                ),
            contentAlignment = Alignment.Center
        ) {
            if (useTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isLargeTablet) 880.dp else 780.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(if (isLargeTablet) 40.dp else 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BlockerHeroPane(
                        blockedAppName = blockedAppName,
                        subject = timerSnapshot.subject,
                        mascot = mascot,
                        messageSeed = messageSeed,
                        tapCount = mascotTapCount,
                        reducedMotion = reducedMotion,
                        avatarSize = heroAvatarSize,
                        maxBubbleWidth = heroBubbleMaxWidth,
                        compactTypography = !isLargeTablet,
                        onInteract = {
                            haptic.lightClick()
                            mascotTapCount++
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.weight(0.95f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BlockerTelemetryAndQuote(
                            timerSnapshot = timerSnapshot,
                            quoteText = quoteText,
                            quoteAuthor = quoteAuthor,
                            showQuote = showQuote,
                            modifier = Modifier.fillMaxWidth()
                        )

                        BlockerActionStack(
                            blockedAppName = blockedAppName,
                            allowEmergencyPass = allowEmergencyPass,
                            emergencyPassMinutes = emergencyPassMinutes,
                            isFloatingWindow = isFloatingWindow,
                            canGrantCloseWindowGrace = canGrantCloseWindowGrace,
                            onRequestCloseFloatingWindow = onRequestCloseFloatingWindow,
                            onReturnToStudy = {
                                haptic.success()
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("youcan://home")).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    }
                                    context.startActivity(intent)
                                }
                                onDismissOverlay()
                            },
                            onGoHome = {
                                haptic.standardClick()
                                runCatching {
                                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                        addCategory(Intent.CATEGORY_HOME)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(homeIntent)
                                }
                                onDismissOverlay()
                            },
                            onEmergencyPassGranted = onEmergencyPassGranted,
                            onEmergencyPassWithMinutes = onEmergencyPassWithMinutes,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 400.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BlockerHeroPane(
                        blockedAppName = blockedAppName,
                        subject = timerSnapshot.subject,
                        mascot = mascot,
                        messageSeed = messageSeed,
                        tapCount = mascotTapCount,
                        reducedMotion = reducedMotion,
                        avatarSize = heroAvatarSize,
                        maxBubbleWidth = heroBubbleMaxWidth,
                        compactTypography = true,
                        onInteract = {
                            haptic.lightClick()
                            mascotTapCount++
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    BlockerTelemetryAndQuote(
                        timerSnapshot = timerSnapshot,
                        quoteText = quoteText,
                        quoteAuthor = quoteAuthor,
                        showQuote = showQuote,
                        modifier = Modifier.fillMaxWidth()
                    )

                    BlockerActionStack(
                        blockedAppName = blockedAppName,
                        allowEmergencyPass = allowEmergencyPass,
                        emergencyPassMinutes = emergencyPassMinutes,
                        isFloatingWindow = isFloatingWindow,
                        canGrantCloseWindowGrace = canGrantCloseWindowGrace,
                        onRequestCloseFloatingWindow = onRequestCloseFloatingWindow,
                        onReturnToStudy = {
                            haptic.success()
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("youcan://home")).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                                context.startActivity(intent)
                            }
                            onDismissOverlay()
                        },
                        onGoHome = {
                            haptic.standardClick()
                            runCatching {
                                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                    addCategory(Intent.CATEGORY_HOME)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(homeIntent)
                            }
                            onDismissOverlay()
                        },
                        onEmergencyPassGranted = onEmergencyPassGranted,
                        onEmergencyPassWithMinutes = onEmergencyPassWithMinutes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockerHeroPane(
    blockedAppName: String,
    subject: String,
    mascot: MascotItem?,
    messageSeed: Int,
    tapCount: Int,
    reducedMotion: Boolean,
    avatarSize: androidx.compose.ui.unit.Dp,
    maxBubbleWidth: androidx.compose.ui.unit.Dp,
    compactTypography: Boolean,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compactTypography) 10.dp else 14.dp)
    ) {
        // Quiet shield anchor
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Focus Shield",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (mascot != null) {
            val tapReaction = remember(mascot, tapCount, subject, blockedAppName) {
                if (tapCount > 0) {
                    MascotDialogueProvider.tapReactionFor(
                        mascot = mascot,
                        tapCount = tapCount,
                        subject = subject,
                        blockedAppName = blockedAppName
                    )
                } else {
                    null
                }
            }

            val bubbleText = tapReaction?.bubbleLine ?: MascotDialogueProvider.messageFor(
                mascot = mascot,
                context = MascotContext.BLOCKER_SHIELD,
                subject = subject,
                blockedAppName = blockedAppName,
                variationSeed = messageSeed
            )

            MascotSpeechCompanion(
                mascot = mascot,
                message = bubbleText,
                avatarSize = avatarSize,
                maxBubbleWidth = maxBubbleWidth,
                animateBubble = true,
                reducedMotion = reducedMotion,
                tapCount = tapCount,
                tapReaction = tapReaction,
                onMascotClick = onInteract,
                onBubbleClick = onInteract,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$blockedAppName is paused",
                style = if (compactTypography) {
                    MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    )
                } else {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                },
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (mascot == null) {
                val activeTopic = subject.trim().ifEmpty { "your plan" }
                Text(
                    text = "$activeTopic is active. Step away from $blockedAppName.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "Tap ${mascot.name} or the bubble for the next line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun BlockerTelemetryAndQuote(
    timerSnapshot: TimerSnapshot,
    quoteText: String,
    quoteAuthor: String,
    showQuote: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Tabular session readout strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    if (timerSnapshot.status == TimerStatus.RUNNING || timerSnapshot.status == TimerStatus.PAUSED) {
                        val mins = timerSnapshot.remainingSeconds / 60
                        val secs = timerSnapshot.remainingSeconds % 60
                        val timeStr = "%02d:%02d".format(mins, secs)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${timerSnapshot.phase.displayName} Session",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = timeStr,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${timerSnapshot.subject} · Cycle ${timerSnapshot.currentCycle}/${timerSnapshot.totalCycles}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Shield protecting study schedule",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Distracting apps stay blocked while Focus Shield is active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Editorial quote bar (only shown when user has quotes enabled and quote exists)
        if (showQuote && quoteText.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = quoteText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                fontFamily = FontFamily.Serif,
                                lineHeight = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (quoteAuthor.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = quoteAuthor,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockerActionStack(
    blockedAppName: String,
    allowEmergencyPass: Boolean,
    emergencyPassMinutes: Int,
    isFloatingWindow: Boolean,
    canGrantCloseWindowGrace: Boolean,
    onRequestCloseFloatingWindow: () -> Unit,
    onReturnToStudy: () -> Unit,
    onGoHome: () -> Unit,
    onEmergencyPassGranted: () -> Unit,
    onEmergencyPassWithMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBreakMinutes by remember(emergencyPassMinutes, blockedAppName) {
        mutableIntStateOf(emergencyPassMinutes.coerceIn(1, 5))
    }
    val breakDurations = remember(emergencyPassMinutes) {
        val base = listOf(1, 2, 5)
        if (emergencyPassMinutes in 1..5 && emergencyPassMinutes !in base) {
            (base + emergencyPassMinutes).sorted()
        } else {
            base
        }
    }
    val awarenessSnap by com.drnitz.youcan.service.blocker.SocialAwarenessStore.snapshot.collectAsStateWithLifecycle()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isFloatingWindow) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$blockedAppName is open in a floating window above Home. Tap below for 5s, then tap X on $blockedAppName.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            OutlinedButton(
                onClick = onRequestCloseFloatingWindow,
                enabled = canGrantCloseWindowGrace,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    text = if (canGrantCloseWindowGrace) {
                        "Close Floating Window (5s)"
                    } else {
                        "Close grace cooling down..."
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (canGrantCloseWindowGrace) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        Button(
            onClick = onReturnToStudy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Return to Study",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        OutlinedButton(
            onClick = onGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(
                imageVector = Icons.Rounded.Home,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Go to Home Screen",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (allowEmergencyPass) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (awarenessSnap.breakPassesToday > 0) {
                            "Break #${awarenessSnap.breakPassesToday + 1} today"
                        } else {
                            "Choose break timer"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        breakDurations.forEach { mins ->
                            val isSelected = selectedBreakMinutes == mins
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedBreakMinutes = mins },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = "${mins}m",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                HoldForBreakButton(
                    breakMinutes = selectedBreakMinutes,
                    onHoldCompleted = { onEmergencyPassWithMinutes(selectedBreakMinutes) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun HoldForBreakButton(
    breakMinutes: Int,
    onHoldCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var keyboardHoldActive by remember { mutableStateOf(false) }
    var showEarlyReleaseHint by remember { mutableStateOf(false) }
    var isKeyboardFocused by remember { mutableStateOf(false) }

    val latestHaptic by rememberUpdatedState(haptic)
    val latestOnComplete by rememberUpdatedState(onHoldCompleted)

    val breakDurationLabel = if (breakMinutes == 1) "1-minute break" else "$breakMinutes-minute break"
    val warningMessage = if (breakMinutes == 1) {
        "Just take a minute break, come back and focus."
    } else {
        "Just take a $breakMinutes-minute break, come back and focus."
    }

    LaunchedEffect(keyboardHoldActive) {
        if (!keyboardHoldActive) return@LaunchedEffect
        showEarlyReleaseHint = false
        latestHaptic.lightClick()
        holdProgress.snapTo(0f)
        holdProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2000, easing = LinearEasing)
        )
        keyboardHoldActive = false
        if (holdProgress.value >= 0.99f) {
            latestHaptic.success()
            latestOnComplete()
        }
    }

    LaunchedEffect(showEarlyReleaseHint) {
        if (showEarlyReleaseHint) {
            delay(2200)
            showEarlyReleaseHint = false
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = isHolding || keyboardHoldActive || showEarlyReleaseHint,
            enter = fadeIn(tween(140)) + expandVertically(),
            exit = fadeOut(tween(140)) + shrinkVertically()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (isHolding || keyboardHoldActive) {
                            warningMessage
                        } else {
                            "Press and hold for 2 seconds to take your $breakDurationLabel."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        val activeHold = isHolding || keyboardHoldActive
        val secondsLeft = ((1f - holdProgress.value) * 2.0f).coerceIn(0f, 2f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    width = if (isKeyboardFocused || activeHold) 1.5.dp else 1.dp,
                    color = if (isKeyboardFocused || activeHold) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                .onFocusChanged { isKeyboardFocused = it.isFocused }
                .focusable()
                .semantics {
                    role = Role.Button
                    contentDescription = "Hold for 2 seconds to take a $breakDurationLabel"
                }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp &&
                        (event.key == Key.Enter || event.key == Key.Spacebar) &&
                        !keyboardHoldActive
                    ) {
                        keyboardHoldActive = true
                        true
                    } else {
                        false
                    }
                }
                .pointerInput(breakMinutes) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isHolding = true
                        showEarlyReleaseHint = false
                        latestHaptic.lightClick()
                        val holdJob = scope.launch {
                            holdProgress.snapTo(0f)
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 2000, easing = LinearEasing)
                            )
                            if (holdProgress.value >= 0.99f) {
                                latestHaptic.success()
                                latestOnComplete()
                            }
                        }
                        try {
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                        } finally {
                            val completed = holdProgress.value >= 0.99f
                            holdJob.cancel()
                            isHolding = false
                            if (!completed) {
                                showEarlyReleaseHint = true
                                scope.launch {
                                    holdProgress.animateTo(0f, tween(180))
                                }
                            }
                        }
                    }
                }
        ) {
            // Subtle fill wash that preserves contrast across all surface tokens
            if (holdProgress.value > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .height(4.dp)
                            .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeHold) {
                        "Holding... ${"%.1f".format(secondsLeft)}s"
                    } else {
                        "Hold 2s for $breakDurationLabel"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Preview(name = "Phone Portrait", widthDp = 390, heightDp = 844, showBackground = true)
@Preview(name = "Phone Landscape", widthDp = 844, heightDp = 390, showBackground = true)
@Preview(name = "Tablet Landscape", widthDp = 1024, heightDp = 640, showBackground = true)
@Composable
private fun BlockOverlayScreenPreview() {
    YoucanTheme(darkTheme = true, pomodoroTheme = PomodoroTheme.EMBER_INK) {
        BlockOverlayContent(
            blockedPackage = "com.instagram.android",
            blockedAppName = "Instagram",
            timerSnapshot = TimerSnapshot(
                status = TimerStatus.RUNNING,
                remainingSeconds = 1142,
                subject = "Anatomy",
                currentCycle = 2,
                totalCycles = 4
            ),
            quoteText = "Concentrate all your thoughts upon the work in hand.",
            quoteAuthor = "Alexander Graham Bell",
            showQuote = true,
            allowEmergencyPass = true,
            emergencyPassMinutes = 2,
            isFloatingWindow = false,
            canGrantCloseWindowGrace = true,
            mascot = MascotRepository.defaultPrebuiltCatMascot(),
            reducedMotionOverride = false,
            onRequestCloseFloatingWindow = {},
            onEmergencyPassGranted = {},
            onDismissOverlay = {}
        )
    }
}
