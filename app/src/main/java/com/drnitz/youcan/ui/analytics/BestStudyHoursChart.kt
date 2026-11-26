package com.drnitz.youcan.ui.analytics

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.ConcentricActivityRingsCanvas
import com.drnitz.youcan.core.designsystem.components.ConcentricRingSpec

private data class CircadianSlot(
    val name: String,
    val timeRange: String,
    val startColor: Color,
    val endColor: Color,
    val startAngle: Float,
    val sweepAngle: Float
)

private val CIRCADIAN_SLOTS = listOf(
    CircadianSlot("Morning", "6 AM – 12 PM", Color(0xFFF59E0B), Color(0xFFFBBF24), 0f, 90f),
    CircadianSlot("Afternoon", "12 PM – 6 PM", Color(0xFF0EA5E9), Color(0xFF38BDF8), 90f, 90f),
    CircadianSlot("Evening", "6 PM – 10 PM", Color(0xFFF97316), Color(0xFFFB7185), 180f, 60f),
    CircadianSlot("Night", "10 PM – 6 AM", Color(0xFF6366F1), Color(0xFF818CF8), 240f, 120f)
)

@Composable
fun BestStudyHoursChart(
    timeSlotMinutes: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val morningMins = timeSlotMinutes["Morning (6 AM - 12 PM)"] ?: 0
    val afternoonMins = timeSlotMinutes["Afternoon (12 PM - 6 PM)"] ?: 0
    val eveningMins = timeSlotMinutes["Evening (6 PM - 10 PM)"] ?: 0
    val nightMins = timeSlotMinutes["Night (10 PM - 6 AM)"] ?: 0

    val periodMinutes = remember(morningMins, afternoonMins, eveningMins, nightMins) {
        listOf(morningMins, afternoonMins, eveningMins, nightMins)
    }

    val rawTotal = periodMinutes.sum()
    val total = rawTotal.coerceAtLeast(1)
    val peakIndex = remember(periodMinutes) {
        if (rawTotal == 0) -1 else periodMinutes.indices.maxByOrNull { periodMinutes[it] } ?: -1
    }

    var animTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(periodMinutes) {
        animTarget = 1f
    }
    val dialProgress by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "CircadianDialEntrance"
    )

    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    val headline = if (peakIndex in CIRCADIAN_SLOTS.indices) {
        "Sharpest in the ${CIRCADIAN_SLOTS[peakIndex].name.lowercase()}"
    } else {
        "Best focus hours"
    }
    val subline = if (peakIndex in CIRCADIAN_SLOTS.indices) {
        val peakSlot = CIRCADIAN_SLOTS[peakIndex]
        val peakPct = ((periodMinutes[peakIndex].toFloat() / total.toFloat()) * 100).toInt()
        "${peakSlot.timeRange} accounts for $peakPct% of your logged focus."
    } else {
        "Session times will show which hours work best for you."
    }

    AnalyticsCard(modifier = modifier) {
        Text(
            text = headline,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subline,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Stack vertically on compact phone cards (< 360dp) so full AM/PM labels never wrap or crop
            val useStacked = maxWidth < 360.dp

            val peakPct = if (rawTotal > 0) {
                ((periodMinutes[peakIndex].toFloat() / total.toFloat()) * 100).toInt()
            } else 0

            val dialRings = CIRCADIAN_SLOTS.mapIndexed { index, slot ->
                val mins = periodMinutes[index]
                val isPeak = (index == peakIndex && rawTotal > 0)
                val ratio = if (rawTotal > 0) (mins.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val alpha = when {
                    isPeak -> 1f
                    mins > 0 -> 0.85f
                    else -> 0.18f
                }
                ConcentricRingSpec(
                    progress = ratio,
                    startColor = slot.startColor.copy(alpha = alpha),
                    endColor = slot.endColor.copy(alpha = alpha),
                    trackColor = slot.endColor.copy(alpha = 0.12f),
                    highlighted = isPeak
                )
            }

            val dialContent: @Composable () -> Unit = {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ConcentricActivityRingsCanvas(
                        rings = dialRings,
                        outlineColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(144.dp),
                        strokeWidth = 6.5.dp,
                        ringGap = 3.5.dp,
                        tickCount = 24,
                        sweepScale = dialProgress
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$peakPct%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = if (rawTotal > 0) "peak" else "focus",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val barsContent: @Composable (Modifier) -> Unit = { colModifier ->
                Column(
                    modifier = colModifier,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CIRCADIAN_SLOTS.forEachIndexed { index, slot ->
                        val mins = periodMinutes[index]
                        val isPeak = (index == peakIndex)
                        val pct = if (rawTotal > 0) ((mins.toFloat() / total.toFloat()) * 100).toInt() else 0
                        val barFraction = if (rawTotal > 0) ((mins.toFloat() / total.toFloat()) * dialProgress).coerceIn(0f, 1f) else 0f

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        slot.startColor.copy(alpha = if (mins > 0) 1f else 0.35f),
                                                        slot.endColor.copy(alpha = if (mins > 0) 1f else 0.35f)
                                                    )
                                                )
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = slot.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (isPeak) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = slot.timeRange,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = "${formatFocusDuration(mins)} · $pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isPeak) slot.startColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(5.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(trackColor)
                            ) {
                                if (barFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(barFraction.coerceAtLeast(0.03f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(slot.startColor, slot.endColor)
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (useStacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    dialContent()
                    barsContent(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    dialContent()
                    barsContent(Modifier.weight(1f))
                }
            }
        }
    }
}
