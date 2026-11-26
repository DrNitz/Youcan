package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TimerSnapshot

/**
 * Visual illustration assembling the full Lofi Study Room:
 * Wall, Window, Corkboard, Character Avatar, Wooden Desk, and Interactive Props.
 */
@Composable
fun LofiStudyRoomScene(
    snapshot: TimerSnapshot,
    tasks: List<TaskItem>,
    countdown: CountdownItem?,
    quote: Quote?,
    deskLampOn: Boolean,
    isRaining: Boolean,
    blockerEnabled: Boolean,
    onToggleTimer: () -> Unit,
    onSelectDuration: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onOpenTasksSheet: () -> Unit,
    onOpenCountdowns: () -> Unit,
    onOpenQuotes: () -> Unit,
    onStartTeaBreak: () -> Unit,
    onToggleLamp: () -> Unit,
    onToggleRain: () -> Unit,
    onOpenBlocker: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1E1A17), // Deep warm wall umber
                        Color(0xFF28231E)
                    )
                )
            )
    ) {
        val sceneWidthPx = constraints.maxWidth.toFloat()
        val sceneHeightPx = constraints.maxHeight.toFloat()
        val totalWidth = maxWidth
        val isCompact = totalWidth < 400.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // ── Upper Room Wall Section (Window + Corkboard + Lamp) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.48f)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                // Lamp Light Cone Ambient Glow on Wall
                if (deskLampOn) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFF2B2).copy(alpha = 0.28f),
                                        Color(0xFFFFE082).copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    center = androidx.compose.ui.geometry.Offset(
                                        x = sceneWidthPx * 0.88f,
                                        y = sceneHeightPx * 0.22f
                                    ),
                                    radius = sceneWidthPx * 0.70f
                                )
                            )
                    )
                }

                // Window on the left
                RoomWindow(
                    isRaining = isRaining,
                    onToggleRain = onToggleRain,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                // Corkboard in the center/right
                WallCorkboard(
                    quote = quote,
                    onOpenQuotes = onOpenQuotes,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 40.dp)
                )

                // Vintage Gooseneck Lamp on top right
                DeskVintageLamp(
                    lampOn = deskLampOn,
                    onToggleLamp = onToggleLamp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 2.dp)
                )
            }

            // ── Wooden Study Desk Section ──
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.52f),
                color = Color(0xFF382A22), // Polished dark teak wood
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF5A4438))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    // Wood grain highlight line along desk lip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.TopCenter)
                            .background(Color(0xFF6B5446))
                    )

                    // Studying Avatar Character seated slightly behind the foreground props
                    LofiAvatarCharacter(
                        isStudying = snapshot.status == com.drnitz.youcan.domain.model.TimerStatus.RUNNING,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-18).dp)
                    )

                    // Left Desk Props (Tablet + Countdown Badge)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeskTabletTimer(
                            snapshot = snapshot,
                            onToggleTimer = onToggleTimer,
                            onSelectDuration = onSelectDuration
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DeskCountdownBadge(
                                countdown = countdown,
                                onOpenCountdowns = onOpenCountdowns
                            )

                            DeskMugAndSteam(
                                onStartTeaBreak = onStartTeaBreak
                            )
                        }
                    }

                    // Right Desk Props (Notebook + Phone Shield)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = 4.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeskNotebookTasks(
                            tasks = tasks,
                            onToggleTask = onToggleTask,
                            onOpenTasksSheet = onOpenTasksSheet
                        )

                        DeskPhoneShield(
                            blockerEnabled = blockerEnabled,
                            onOpenBlocker = onOpenBlocker
                        )
                    }
                }
            }
        }
    }
}
