package com.drnitz.youcan.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.tactileSurface
import com.drnitz.youcan.core.util.rememberHapticFeedback

data class LiquidTabItem(
    val title: String,
    val icon: ImageVector? = null,
    val count: Int? = null
)

@Composable
fun LiquidTabs(
    tabs: List<LiquidTabItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return

    val haptic = rememberHapticFeedback()
    var previousIndex by remember { mutableIntStateOf(selectedIndex) }

    val isMovingForward = selectedIndex >= previousIndex

    val leadSpring = spring<Dp>(
        dampingRatio = 0.74f,
        stiffness = Spring.StiffnessMedium
    )
    val lagSpring = spring<Dp>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow
    )

    val leftSpring = if (isMovingForward) lagSpring else leadSpring
    val rightSpring = if (isMovingForward) leadSpring else lagSpring

    val outerPadding = 4.dp
    val tabSpacing = 4.dp
    val tabHeight = 44.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .tactileSurface(
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                borderAlpha = 0.12f
            )
            .padding(outerPadding)
    ) {
        val count = tabs.size
        val availableWidth = maxWidth - (tabSpacing * (count - 1))
        val tabWidth = availableWidth / count

        val safeIndex = selectedIndex.coerceIn(0, count - 1)
        val targetLeft: Dp = (tabWidth + tabSpacing) * safeIndex
        val targetRight: Dp = targetLeft + tabWidth

        val animatedLeft by animateDpAsState(
            targetValue = targetLeft,
            animationSpec = leftSpring,
            label = "LiquidTabLeft"
        )
        val animatedRight by animateDpAsState(
            targetValue = targetRight,
            animationSpec = rightSpring,
            label = "LiquidTabRight"
        )

        val pillWidth = (animatedRight - animatedLeft).coerceAtLeast(tabWidth * 0.8f)

        Box(
            modifier = Modifier
                .offset(x = animatedLeft)
                .width(pillWidth)
                .height(tabHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(tabSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }

                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "TabContentColor_$index"
                )

                val compactTab = tabWidth < 92.dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(tabHeight)
                        .clip(RoundedCornerShape(16.dp))
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            if (!isSelected) {
                                haptic.lightClick()
                                previousIndex = selectedIndex
                                onTabSelected(index)
                            }
                        }
                        .padding(horizontal = if (compactTab) 3.dp else 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (tab.icon != null && !compactTab) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (compactTab) 11.sp else 12.sp
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (tab.count != null && tab.count > 0) {
                            Spacer(modifier = Modifier.width(if (compactTab) 3.dp else 4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                                    .padding(horizontal = if (compactTab) 4.dp else 5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.count.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (compactTab) 9.5.sp else 10.sp
                                    ),
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
