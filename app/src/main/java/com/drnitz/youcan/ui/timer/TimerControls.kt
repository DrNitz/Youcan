package com.drnitz.youcan.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.PinTactileButton
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.TimerStatus

/**
 * Astryx by Meta-inspired Pomodoro Controls.
 *
 * Provides a clean, prominent Start pill when idle, and a balanced
 * 3-button tactile dock (Stop, Pause/Resume, Skip) during active focus.
 */
@Composable
fun TimerControls(
    status: TimerStatus,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onSkip: () -> Unit,
    isFloatingActive: Boolean = false,
    onToggleFloating: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()

    if (status == TimerStatus.IDLE || status == TimerStatus.COMPLETED) {
        // Idle state: Clean, prominent Astryx Start Focus capsule pill
        val heroInteraction = remember { MutableInteractionSource() }
        val isPressed by heroInteraction.collectIsPressedAsState()
        val pillScale by animateFloatAsState(
            targetValue = if (isPressed) 0.95f else 1.0f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "start_pill_scale"
        )

        PinTactileButton(
            onClick = {
                haptic.success()
                onStart()
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            modifier = modifier
                .height(54.dp)
                .widthIn(min = 180.dp, max = 240.dp),
            contentPadding = PaddingValues(horizontal = 24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Start Focus",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Start Focus",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                ),
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    } else {
        // Active Running / Paused state: Balanced 3-button Astryx dock
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stop Button (Tactile circle)
            PinTactileButton(
                onClick = {
                    haptic.heavyClick()
                    onStop()
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(52.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop Session",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Primary Hero Button (Pause / Resume)
            PinTactileButton(
                onClick = {
                    haptic.success()
                    if (status == TimerStatus.RUNNING) onPause() else onResume()
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(68.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                AnimatedContent(
                    targetState = status == TimerStatus.RUNNING,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.8f) togetherWith
                                fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.8f)
                    },
                    label = "hero_icon_switch"
                ) { isRunning ->
                    if (isRunning) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pause Session",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Resume Session",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // Skip Phase Button (Tactile circle)
            PinTactileButton(
                onClick = {
                    haptic.standardClick()
                    onSkip()
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(52.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip Interval",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
