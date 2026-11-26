package com.drnitz.youcan.ui.streaks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.DayStudySummary
import java.time.format.DateTimeFormatter

@Composable
fun StudyHeatmapView(
    past30Days: List<DayStudySummary>,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var selectedSummary by remember { mutableStateOf<DayStudySummary?>(null) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Column {
                Text(
                    text = "CONSISTENCY MAP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "30-Day Activity Matrix • Tap to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            val sagePrimary = MaterialTheme.colorScheme.primary
            val outlineColor = MaterialTheme.colorScheme.onSurface
            val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
            val frozenColor = Color(0xFF689FB8)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth < 460.dp) 6 else 10
                val rows = 30 / cols
                val gapDp = 6.dp
                val cellSizeDp = ((maxWidth - gapDp * (cols - 1)) / cols).coerceAtMost(44.dp)
                val gridHeightDp = cellSizeDp * rows + gapDp * (rows - 1)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeightDp)
                        .pointerInput(past30Days, cols, rows) {
                            detectTapGestures { tapOffset ->
                                val gap = gapDp.toPx()
                                val cellSize = ((size.width - (cols - 1) * gap) / cols)
                                    .coerceAtMost((size.height - (rows - 1) * gap) / rows)
                                val gridWidth = cols * cellSize + (cols - 1) * gap
                                val startX = (size.width - gridWidth) / 2f
                                val pitch = cellSize + gap

                                val relativeX = tapOffset.x - startX
                                val relativeY = tapOffset.y

                                if (relativeX in 0f..gridWidth && relativeY in 0f..size.height.toFloat()) {
                                    val col = (relativeX / pitch).toInt().coerceIn(0, cols - 1)
                                    val row = (relativeY / pitch).toInt().coerceIn(0, rows - 1)
                                    val index = row * cols + col
                                    if (index in past30Days.indices) {
                                        selectedSummary = past30Days[index]
                                        haptic.lightClick()
                                    }
                                }
                            }
                        }
                ) {
                    val displayDays = if (past30Days.isEmpty()) 30 else past30Days.size.coerceAtMost(30)
                    val gap = gapDp.toPx()
                    val cellSize = ((size.width - (cols - 1) * gap) / cols)
                        .coerceAtMost((size.height - (rows - 1) * gap) / rows)
                    val gridWidth = cols * cellSize + (cols - 1) * gap
                    val startX = (size.width - gridWidth) / 2f

                    for (index in 0 until displayDays) {
                        val col = index % cols
                        val row = index / cols
                        if (row >= rows) break

                        val daySummary = past30Days.getOrNull(index)
                        val cellColor = when {
                            daySummary == null || daySummary.totalMinutes == 0 -> emptyColor
                            daySummary.isFrozen -> frozenColor
                            daySummary.totalMinutes < 30 -> sagePrimary.copy(alpha = 0.35f)
                            daySummary.totalMinutes < 60 -> sagePrimary.copy(alpha = 0.6f)
                            daySummary.totalMinutes < 120 -> sagePrimary.copy(alpha = 0.85f)
                            else -> sagePrimary
                        }

                        val x = startX + col * (cellSize + gap)
                        val y = row * (cellSize + gap)

                        drawRoundRect(
                            color = cellColor,
                            topLeft = Offset(x, y),
                            size = Size(cellSize, cellSize),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )

                        if (daySummary != null && selectedSummary == daySummary) {
                            drawRoundRect(
                                color = outlineColor,
                                topLeft = Offset(x - 1.5f, y - 1.5f),
                                size = Size(cellSize + 3f, cellSize + 3f),
                                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Selected Day Inspection Tooltip
            if (selectedSummary != null) {
                val summary = selectedSummary!!
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = summary.date.format(dateFormatter),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (summary.isFrozen) {
                                Text(
                                    text = "Streak Freeze Used",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = frozenColor
                                )
                            } else {
                                Text(
                                    text = "${summary.totalMinutes} min studied",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (summary.isGoalMet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (summary.topAppName.isNotBlank()) {
                                Text(
                                    text = " • ${summary.topAppName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Less",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(emptyColor))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(sagePrimary.copy(alpha = 0.35f)))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(sagePrimary.copy(alpha = 0.65f)))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(sagePrimary))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(frozenColor))
                }
                Text(
                    text = "More (Ice = Freeze)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
