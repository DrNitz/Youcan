package com.drnitz.youcan.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.drnitz.youcan.core.designsystem.AppWindowWidthClass
import com.drnitz.youcan.core.designsystem.CompactCardShape
import com.drnitz.youcan.core.designsystem.PillShape
import com.drnitz.youcan.core.designsystem.StandardCardShape
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberWindowWidthClass
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.ResolvedWorkspace
import com.drnitz.youcan.domain.model.WorkspacePreset
import com.drnitz.youcan.ui.navigation.navIcon

@Composable
fun CustomizeWorkspaceScreen(
    workspace: ResolvedWorkspace,
    onSelectPreset: (WorkspacePreset) -> Unit,
    onReorderModules: (List<AppFeatureModule>) -> Unit,
    onToggleModule: (AppFeatureModule, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val widthClass = rememberWindowWidthClass()
    val haptic = rememberHapticFeedback()
    val bottomClearance = rememberBottomOverlayClearance(basePadding = 24.dp)

    var localOrder by remember { mutableStateOf(workspace.orderedAllModules) }
    var draggingModule by remember { mutableStateOf<AppFeatureModule?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(workspace.orderedAllModules) {
        if (draggingModule == null) {
            localOrder = workspace.orderedAllModules
        }
    }

    val listState = rememberLazyListState()
    val latestOrder by rememberUpdatedState(localOrder)

    val firstEnabledModule = remember(localOrder, workspace.enabledSet) {
        localOrder.firstOrNull { it in workspace.enabledSet }
    }

    val moveItem: (Int, Int) -> Unit = { fromIdx, toIdx ->
        if (fromIdx in localOrder.indices && toIdx in localOrder.indices && fromIdx != toIdx) {
            val updated = localOrder.toMutableList()
            val moved = updated.removeAt(fromIdx)
            updated.add(toIdx, moved)
            localOrder = updated
            haptic.lightClick()
        }
    }

    val headerInfoCard: @Composable () -> Unit = {
        YoucanCard(shape = StandardCardShape, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CompactCardShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (firstEnabledModule != null) {
                            "Launch screen: ${firstEnabledModule.title}"
                        } else {
                            "Launch screen: Settings"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Drag any enabled feature to the top to make it your start screen, or turn off features to declutter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (widthClass == AppWindowWidthClass.EXPANDED) {
        val railState = rememberLazyListState()
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LazyColumn(
                state = railState,
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "modes_title") {
                    Text(
                        text = "One-Tap Modes",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(WorkspacePreset.selectablePresets, key = { it.id }) { preset ->
                    val isSelected = workspace.preset == preset
                    Surface(
                        onClick = {
                            haptic.lightClick()
                            onSelectPreset(preset)
                        },
                        shape = StandardCardShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            ReorderableFeatureLazyColumn(
                listState = listState,
                localOrder = localOrder,
                enabledSet = workspace.enabledSet,
                firstEnabledModule = firstEnabledModule,
                draggingModule = draggingModule,
                dragOffsetY = dragOffsetY,
                bottomClearance = bottomClearance,
                headerContent = {
                    item(key = "launch_summary") {
                        headerInfoCard()
                    }
                },
                onDragStart = { mod ->
                    draggingModule = mod
                    dragOffsetY = 0f
                },
                onDragDelta = { listIndexOfItem, deltaY ->
                    dragOffsetY += deltaY
                    val swapped = maybeSwapDraggingItem(
                        listState = listState,
                        headerItemCount = 1,
                        localOrder = latestOrder,
                        draggingModule = draggingModule,
                        dragOffsetY = dragOffsetY
                    )
                    if (swapped != null) {
                        moveItem(swapped.first, swapped.second)
                        dragOffsetY -= swapped.third
                    }
                },
                onDragEndOrCancel = {
                    draggingModule = null
                    dragOffsetY = 0f
                    onReorderModules(latestOrder)
                },
                onMoveUp = { idx ->
                    if (idx > 0) {
                        moveItem(idx, idx - 1)
                        onReorderModules(latestOrder)
                    }
                },
                onMoveDown = { idx ->
                    if (idx < latestOrder.lastIndex) {
                        moveItem(idx, idx + 1)
                        onReorderModules(latestOrder)
                    }
                },
                onToggleModule = onToggleModule,
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxSize()
            )
        }
    } else {
        val presetRowState = rememberLazyListState()
        ReorderableFeatureLazyColumn(
            listState = listState,
            localOrder = localOrder,
            enabledSet = workspace.enabledSet,
            firstEnabledModule = firstEnabledModule,
            draggingModule = draggingModule,
            dragOffsetY = dragOffsetY,
            bottomClearance = bottomClearance,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomClearance),
            headerContent = {
                item(key = "launch_summary") {
                    headerInfoCard()
                }
                item(key = "preset_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quick Modes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            state = presetRowState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(WorkspacePreset.selectablePresets, key = { it.id }) { preset ->
                                val isSelected = workspace.preset == preset
                                Surface(
                                    onClick = {
                                        haptic.lightClick()
                                        onSelectPreset(preset)
                                    },
                                    shape = PillShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                                    },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.title,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "order_heading") {
                    Text(
                        text = "Feature Priority & Visibility",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            },
            onDragStart = { mod ->
                draggingModule = mod
                dragOffsetY = 0f
            },
            onDragDelta = { _, deltaY ->
                dragOffsetY += deltaY
                val swapped = maybeSwapDraggingItem(
                    listState = listState,
                    headerItemCount = 3,
                    localOrder = latestOrder,
                    draggingModule = draggingModule,
                    dragOffsetY = dragOffsetY
                )
                if (swapped != null) {
                    moveItem(swapped.first, swapped.second)
                    dragOffsetY -= swapped.third
                }
            },
            onDragEndOrCancel = {
                draggingModule = null
                dragOffsetY = 0f
                onReorderModules(latestOrder)
            },
            onMoveUp = { idx ->
                if (idx > 0) {
                    moveItem(idx, idx - 1)
                    onReorderModules(latestOrder)
                }
            },
            onMoveDown = { idx ->
                if (idx < latestOrder.lastIndex) {
                    moveItem(idx, idx + 1)
                    onReorderModules(latestOrder)
                }
            },
            onToggleModule = onToggleModule,
            modifier = modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ReorderableFeatureLazyColumn(
    listState: LazyListState,
    localOrder: List<AppFeatureModule>,
    enabledSet: Set<AppFeatureModule>,
    firstEnabledModule: AppFeatureModule?,
    draggingModule: AppFeatureModule?,
    dragOffsetY: Float,
    bottomClearance: androidx.compose.ui.unit.Dp,
    headerContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
    onDragStart: (AppFeatureModule) -> Unit,
    onDragDelta: (Int, Float) -> Unit,
    onDragEndOrCancel: () -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onToggleModule: (AppFeatureModule, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(top = 8.dp, bottom = bottomClearance)
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        headerContent()

        itemsIndexed(localOrder, key = { _, mod -> mod.id }) { index, module ->
            val isEnabled = module in enabledSet
            val isStart = module == firstEnabledModule
            val isDragging = module == draggingModule

            val cardBg by animateColorAsState(
                targetValue = when {
                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                    isStart -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    isEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                    else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
                },
                label = "WorkspaceRowBg"
            )

            Surface(
                shape = StandardCardShape,
                color = cardBg,
                border = when {
                    isDragging -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    isStart -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))
                },
                tonalElevation = if (isDragging) 6.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    }
                    .alpha(if (isEnabled || isDragging) 1f else 0.62f)
                    .semantics {
                        customActions = buildList {
                            if (index > 0) {
                                add(CustomAccessibilityAction("Move up") { onMoveUp(index); true })
                            }
                            if (index < localOrder.lastIndex) {
                                add(CustomAccessibilityAction("Move down") { onMoveDown(index); true })
                            }
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Dedicated 48dp drag handle target
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .pointerInput(module.id) {
                                detectDragGestures(
                                    onDragStart = { onDragStart(module) },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDragDelta(index, dragAmount.y)
                                    },
                                    onDragEnd = { onDragEndOrCancel() },
                                    onDragCancel = { onDragEndOrCancel() }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Drag to reorder ${module.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CompactCardShape)
                            .background(
                                if (isStart) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = module.navIcon(),
                            contentDescription = null,
                            tint = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = module.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isStart) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "Start",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = module.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { checked -> onToggleModule(module, checked) }
                    )
                }
            }
        }
    }
}

/**
 * Checks whether the currently dragged row midpoint crossed an adjacent feature row
 * and returns (fromModuleIndex, toModuleIndex, deltaAdjustmentY) when a swap should occur.
 */
private fun maybeSwapDraggingItem(
    listState: LazyListState,
    headerItemCount: Int,
    localOrder: List<AppFeatureModule>,
    draggingModule: AppFeatureModule?,
    dragOffsetY: Float
): Triple<Int, Int, Float>? {
    val active = draggingModule ?: return null
    val currentModuleIndex = localOrder.indexOf(active)
    if (currentModuleIndex < 0) return null

    val layoutIndex = headerItemCount + currentModuleIndex
    val visibleItems = listState.layoutInfo.visibleItemsInfo
    val currentInfo = visibleItems.firstOrNull { it.index == layoutIndex } ?: return null

    val draggedTop = currentInfo.offset + dragOffsetY
    val draggedCenter = draggedTop + currentInfo.size / 2f

    // Look at immediate neighbor in drag direction
    if (dragOffsetY > 0f && currentModuleIndex < localOrder.lastIndex) {
        val nextInfo = visibleItems.firstOrNull { it.index == layoutIndex + 1 } ?: return null
        val nextCenter = nextInfo.offset + nextInfo.size / 2f
        if (draggedCenter > nextCenter) {
            val step = (nextInfo.offset - currentInfo.offset).toFloat()
            return Triple(currentModuleIndex, currentModuleIndex + 1, step)
        }
    } else if (dragOffsetY < 0f && currentModuleIndex > 0) {
        val prevInfo = visibleItems.firstOrNull { it.index == layoutIndex - 1 } ?: return null
        val prevCenter = prevInfo.offset + prevInfo.size / 2f
        if (draggedCenter < prevCenter) {
            val step = (prevInfo.offset - currentInfo.offset).toFloat()
            return Triple(currentModuleIndex, currentModuleIndex - 1, step)
        }
    }
    return null
}
