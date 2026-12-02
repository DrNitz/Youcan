package com.drnitz.youcan.ui.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.AppDestination
import com.drnitz.youcan.core.designsystem.LocalExtendedColors
import com.drnitz.youcan.ui.voice.voiceMicGestures

val SideBarCollapsedWidth: Dp = 68.dp
private val ExpandedWidth: Dp = 214.dp
private val ItemHeight: Dp = 48.dp

/**
 * Slim side bar that lives on the left edge and expands on demand.
 *
 * Collapsed it is a 68dp icon strip so phones keep their full width; the handle at
 * the bottom grows it into a 214dp labelled panel. Selecting a destination collapses
 * it again so content is never squeezed.
 */
@Composable
fun ExpandableSideBar(
    items: List<AppDestination>,
    selectedDestination: AppDestination,
    onDestinationSelected: (AppDestination) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isFocusTimerRunning: Boolean = false,
    focusSecondsRemaining: Int = 0,
    pendingTasksCount: Int = 0,
    onHeaderClick: () -> Unit = {},
    onVoiceTap: () -> Unit = {},
    onVoiceHoldStart: () -> Unit = {},
    onVoiceHoldEnd: () -> Unit = {},
    onHubClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val extendedColors = LocalExtendedColors.current

    val width by animateDpAsState(
        targetValue = if (expanded) ExpandedWidth else SideBarCollapsedWidth,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "SideBarWidth"
    )

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(width),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Box(modifier = Modifier.fillMaxHeight()) {
            // Hairline seam instead of a floating card shadow.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            )

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                BrandHeader(
                    expanded = expanded,
                    isFocusTimerRunning = isFocusTimerRunning,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onHeaderClick()
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = if (expanded) 14.dp else 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (dest in items) {
                        SideBarItem(
                            destination = dest,
                            selected = dest == selectedDestination,
                            expanded = expanded,
                            isFocusTimerRunning = isFocusTimerRunning,
                            pendingTasksCount = pendingTasksCount,
                            phaseColor = extendedColors.phaseFocus,
                            onClick = {
                                if (dest != selectedDestination) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                                onDestinationSelected(dest)
                            }
                        )
                    }
                }

                if (isFocusTimerRunning) {
                    TimerChip(
                        expanded = expanded,
                        secondsRemaining = focusSecondsRemaining,
                        phaseColor = extendedColors.phaseFocus,
                        onClick = onHeaderClick
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = if (expanded) 14.dp else 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SideBarActionButton(
                        label = "Voice",
                        icon = Icons.Rounded.Mic,
                        expanded = expanded,
                        highlighted = true,
                        modifier = Modifier.voiceMicGestures(
                            onTap = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onVoiceTap()
                            },
                            onHoldStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onVoiceHoldStart()
                            },
                            onHoldEnd = onVoiceHoldEnd
                        )
                    )

                    SideBarActionButton(
                        label = "Hub",
                        icon = Icons.Rounded.AutoAwesome,
                        expanded = expanded,
                        highlighted = false,
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onHubClick()
                        }
                    )
                }

                ExpandHandle(
                    expanded = expanded,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onExpandedChange(!expanded)
                    }
                )
            }
        }
    }
}

@Composable
private fun BrandHeader(
    expanded: Boolean,
    isFocusTimerRunning: Boolean,
    onClick: () -> Unit
) {
    val pulseScale = if (isFocusTimerRunning) {
        val pulse = rememberInfiniteTransition(label = "BrandPulse")
        val anim by pulse.animateFloat(
            initialValue = 0.98f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "BrandPulseScale"
        )
        anim
    } else {
        1f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .scale(pulseScale)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(11.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Timer,
                contentDescription = "Youcan",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180, delayMillis = 60)) + expandHorizontally(tween(220)),
            exit = fadeOut(tween(80)) + shrinkHorizontally(tween(140))
        ) {
            Column(
                modifier = Modifier
                    .padding(start = 10.dp)
                    .width(132.dp)
            ) {
                Text(
                    text = "Youcan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = "Focus studio",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun SideBarItem(
    destination: AppDestination,
    selected: Boolean,
    expanded: Boolean,
    isFocusTimerRunning: Boolean,
    pendingTasksCount: Int,
    phaseColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "ItemPressScale"
    )

    val background by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else Color.Transparent,
        animationSpec = tween(180),
        label = "ItemBackground"
    )

    val iconTint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "ItemIconTint"
    )

    val labelColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "ItemLabelColor"
    )

    val accentAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(180),
        label = "ItemAccent"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ItemHeight)
            .scale(pressScale)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(26.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedNavGlyph(
                    destination = destination,
                    selected = selected,
                    tint = iconTint
                )

                if (destination == AppDestination.TIMER && isFocusTimerRunning) {
                    val badgePulse = rememberInfiniteTransition(label = "TimerBadge")
                    val badgeAlpha by badgePulse.animateFloat(
                        initialValue = 0.4f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(850, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "TimerBadgeAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-3).dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(phaseColor.copy(alpha = badgeAlpha))
                            .border(1.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                    )
                }

                if (destination == AppDestination.TASKS && pendingTasksCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-5).dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = if (pendingTasksCount > 99) "99+" else pendingTasksCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(190, delayMillis = 70)) + expandHorizontally(tween(220)),
                exit = fadeOut(tween(70)) + shrinkHorizontally(tween(130))
            ) {
                Text(
                    text = destination.sideBarLabel(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = labelColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }

        // Amber accent bar marking the active destination.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 2.dp)
                .width(3.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = accentAlpha))
        )
    }
}

/**
 * One small motion per destination, played when it becomes active. The gear turns,
 * the flame tilts, the grid rotates, the check pops, and nothing loops forever.
 */
@Composable
private fun AnimatedNavGlyph(
    destination: AppDestination,
    selected: Boolean,
    tint: Color
) {
    val spec = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    val rotation by animateFloatAsState(
        targetValue = if (selected) destination.selectionRotation() else 0f,
        animationSpec = spec,
        label = "GlyphRotation"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) destination.selectionScale() else 1f,
        animationSpec = spec,
        label = "GlyphScale"
    )
    val lift by animateFloatAsState(
        targetValue = if (selected) destination.selectionLift() else 0f,
        animationSpec = spec,
        label = "GlyphLift"
    )

    Icon(
        imageVector = destination.icon,
        contentDescription = destination.title,
        tint = tint,
        modifier = Modifier
            .size(21.dp)
            .graphicsLayer {
                rotationZ = rotation
                scaleX = scale
                scaleY = scale
                translationY = lift
            }
    )
}

@Composable
private fun TimerChip(
    expanded: Boolean,
    secondsRemaining: Int,
    phaseColor: Color,
    onClick: () -> Unit
) {
    val minutes = secondsRemaining / 60
    val seconds = secondsRemaining % 60
    val time = String.format("%02d:%02d", minutes, seconds)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(phaseColor.copy(alpha = 0.14f))
                .border(1.dp, phaseColor.copy(alpha = 0.4f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(phaseColor)
                )
                Text(
                    text = if (expanded) "$time left" else time,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (expanded) 11.sp else 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = phaseColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpandHandle(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "HandleChevron"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse side bar" else "Expand side bar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(190, delayMillis = 70)) + expandHorizontally(tween(220)),
            exit = fadeOut(tween(70)) + shrinkHorizontally(tween(130))
        ) {
            Text(
                text = "Collapse",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 10.dp)
            )
        }

    }
}

@Composable
private fun SideBarActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ItemHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
            )
            .then(modifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(190, delayMillis = 70)) + expandHorizontally(tween(220)),
                exit = fadeOut(tween(70)) + shrinkHorizontally(tween(130))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }
    }
}

private fun AppDestination.sideBarLabel(): String = when (this) {
    AppDestination.WIDGET_STUDIO -> "Widgets"
    else -> title
}

private fun AppDestination.selectionRotation(): Float = when (this) {
    AppDestination.TIMER -> -12f
    AppDestination.STREAKS -> 9f
    AppDestination.COUNTDOWNS -> -8f
    AppDestination.ANALYTICS -> 0f
    AppDestination.TASKS -> 0f
    AppDestination.USAGE -> 0f
    AppDestination.WIDGET_STUDIO -> 90f
    AppDestination.SETTINGS -> 120f
    AppDestination.CUSTOMIZE_WORKSPACE -> 0f
    AppDestination.BLOCKER -> 0f
    AppDestination.MASCOTS -> -6f
    AppDestination.MORE -> 0f
    AppDestination.HOME -> 0f
}

private fun AppDestination.selectionScale(): Float = when (this) {
    AppDestination.TIMER -> 1.10f
    AppDestination.STREAKS -> 1.12f
    AppDestination.COUNTDOWNS -> 1.06f
    AppDestination.ANALYTICS -> 1.12f
    AppDestination.TASKS -> 1.12f
    AppDestination.USAGE -> 1.08f
    AppDestination.BLOCKER -> 1.08f
    AppDestination.MASCOTS -> 1.10f
    AppDestination.WIDGET_STUDIO -> 1.08f
    AppDestination.SETTINGS -> 1.10f
    AppDestination.CUSTOMIZE_WORKSPACE -> 1.08f
    AppDestination.MORE -> 1.10f
    AppDestination.HOME -> 1.06f
}

private fun AppDestination.selectionLift(): Float = when (this) {
    AppDestination.USAGE -> -1.5f
    AppDestination.ANALYTICS -> -1f
    else -> 0f
}
