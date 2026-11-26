package com.drnitz.youcan.ui.analytics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.drnitz.youcan.core.designsystem.components.PrecisionSegmentedRingCanvas
import com.drnitz.youcan.core.designsystem.components.SegmentedRadialRingSpec
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2

private data class SubjectPaletteStop(
    val start: Color,
    val end: Color
)

private val SUBJECT_PALETTE_STOPS = listOf(
    SubjectPaletteStop(Color(0xFF3B82F6), Color(0xFF06B6D4)), // Sapphire -> Cyan
    SubjectPaletteStop(Color(0xFF8B5CF6), Color(0xFFEC4899)), // Violet -> Rose
    SubjectPaletteStop(Color(0xFFF59E0B), Color(0xFFF97316)), // Amber -> Sunset
    SubjectPaletteStop(Color(0xFF10B981), Color(0xFF14B8A6))  // Emerald -> Teal
)

@Composable
fun SubjectDistributionChart(
    subjectMinutes: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val rawTotal = remember(subjectMinutes) { subjectMinutes.values.sum() }
    val totalMinutes = rawTotal.coerceAtLeast(1)

    val displayEntries = remember(subjectMinutes) {
        val sorted = subjectMinutes.entries.map { it.key to it.value }
        if (sorted.size <= 4) {
            sorted
        } else {
            val top = sorted.take(3)
            val otherMins = sorted.drop(3).sumOf { it.second }
            top + ("Other" to otherMins)
        }
    }

    var selectedSubject by remember { mutableStateOf<String?>(null) }
    var targetSweepScale by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(displayEntries) {
        targetSweepScale = 1f
    }
    val sweepProgress by animateFloatAsState(
        targetValue = targetSweepScale,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "DonutSweepEntrance"
    )

    val activeSubject = selectedSubject ?: displayEntries.firstOrNull()?.first
    val activeIndex = displayEntries.indexOfFirst { it.first == activeSubject }.coerceAtLeast(0)
    val activeMinutes = displayEntries.getOrNull(activeIndex)?.second ?: rawTotal
    val activePercent = if (rawTotal > 0) ((activeMinutes.toFloat() / totalMinutes.toFloat()) * 100).toInt() else 0
    val activeStop = SUBJECT_PALETTE_STOPS[activeIndex % SUBJECT_PALETTE_STOPS.size]

    AnalyticsCard(modifier = modifier.animateContentSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Where your focus went",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (subjectMinutes.size == 1) "1 topic" else "${subjectMinutes.size} topics",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Stack vertically on compact phones (< 340dp inner card width) so subject names and minutes never crop
            val useStacked = maxWidth < 340.dp
            val ringTrack = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

            val radialSegments = displayEntries.mapIndexed { index, (name, mins) ->
                val isSelected = (name == selectedSubject)
                val stop = SUBJECT_PALETTE_STOPS[index % SUBJECT_PALETTE_STOPS.size]
                val alphaScale = if (selectedSubject != null && !isSelected) 0.28f else 1f
                SegmentedRadialRingSpec(
                    fraction = mins.toFloat() / totalMinutes.toFloat(),
                    startColor = stop.start.copy(alpha = alphaScale),
                    endColor = stop.end.copy(alpha = alphaScale),
                    active = isSelected
                )
            }

            val donutContent: @Composable () -> Unit = {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PrecisionSegmentedRingCanvas(
                        segments = radialSegments,
                        emptyTrackColor = ringTrack,
                        outlineColor = MaterialTheme.colorScheme.outlineVariant,
                        strokeNormal = 11.dp,
                        strokeActive = 15.dp,
                        gapAngleDeg = 4f,
                        sweepScale = sweepProgress,
                        tickCount = 12,
                        modifier = Modifier
                            .size(144.dp)
                            .pointerInput(displayEntries, totalMinutes) {
                                detectTapGestures { tapOffset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val dx = tapOffset.x - center.x
                                    val dy = tapOffset.y - center.y
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                    val outerR = kotlin.math.min(size.width, size.height) / 2f
                                    val innerR = outerR * 0.44f

                                    if (dist in innerR..outerR) {
                                        var tapAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        tapAngle = (tapAngle + 90f + 360f) % 360f

                                        var currentAngle = 0f
                                        for ((name, mins) in displayEntries) {
                                            val sweep = (mins.toFloat() / totalMinutes.toFloat()) * 360f
                                            if (tapAngle in currentAngle..(currentAngle + sweep)) {
                                                selectedSubject = if (selectedSubject == name) null else name
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                break
                                            }
                                            currentAngle += sweep
                                        }
                                    } else if (dist < innerR) {
                                        selectedSubject = null
                                    }
                                }
                            }
                    )

                    AnimatedContent(
                        targetState = selectedSubject to activePercent,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                        label = "DonutCenterContent"
                    ) { (sel, pct) ->
                        val centerText = if (sel != null) "$pct%" else formatFocusDuration(rawTotal)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .clip(CircleShape)
                                .clickable { selectedSubject = null }
                        ) {
                            Text(
                                text = centerText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (centerText.length > 5) 14.sp else 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (sel != null) activeStop.start else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = if (sel != null) (activeSubject ?: "") else "total",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val topicListContent: @Composable (Modifier) -> Unit = { listModifier ->
                Column(modifier = listModifier) {
                    displayEntries.forEachIndexed { index, (name, mins) ->
                        val isSelected = (selectedSubject == name)
                        val stop = SUBJECT_PALETTE_STOPS[index % SUBJECT_PALETTE_STOPS.size]
                        val pct = if (rawTotal > 0) ((mins.toFloat() / totalMinutes.toFloat()) * 100).toInt() else 0

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) stop.start.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable {
                                    selectedSubject = if (selectedSubject == name) null else name
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(stop.start, stop.end)))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected || selectedSubject == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${formatFocusDuration(mins)} · $pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isSelected) stop.start else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (useStacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    donutContent()
                    topicListContent(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    donutContent()
                    topicListContent(Modifier.weight(1f))
                }
            }
        }
    }
}
