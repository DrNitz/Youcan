package com.drnitz.youcan.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AppBreakBreakdown(
    val packageName: String,
    val appName: String,
    val breakCount: Int,
    val totalSeconds: Int,
    val todayCount: Int
)

data class BreakPassAnalyticsSummary(
    val todayBreaksCount: Int = 0,
    val todayBreakSeconds: Int = 0,
    val totalBreaksCount: Int = 0,
    val totalBreakSeconds: Int = 0,
    val averageBreakSeconds: Int = 0,
    val appBreakdowns: List<AppBreakBreakdown> = emptyList(),
    val recentPasses: List<BreakPassEntity> = emptyList()
)

internal fun formatBreakDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        mins > 0 && secs > 0 -> "${mins}m ${secs}s"
        mins > 0 -> "${mins}m"
        else -> "${secs}s"
    }
}

internal fun summarizeBreakPasses(
    passes: List<BreakPassEntity>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
): BreakPassAnalyticsSummary {
    if (passes.isEmpty()) return BreakPassAnalyticsSummary()

    var todayCount = 0
    var todaySecs = 0
    var totalSecs = 0

    data class AppAcc(
        val packageName: String,
        val appName: String,
        var count: Int = 0,
        var seconds: Int = 0,
        var todayCount: Int = 0
    )

    val byApp = linkedMapOf<String, AppAcc>()
    val sorted = passes.sortedByDescending { it.startedAtMillis }

    for (pass in sorted) {
        val secs = pass.actualSeconds.coerceAtLeast(0)
        val passDate = Instant.ofEpochMilli(pass.startedAtMillis).atZone(zone).toLocalDate()
        val isToday = passDate == today
        totalSecs += secs
        if (isToday) {
            todayCount += 1
            todaySecs += secs
        }

        val key = pass.packageName.ifBlank { pass.appName.lowercase(Locale.ROOT) }
        val displayApp = pass.appName.ifBlank { pass.packageName.ifBlank { "Distracting App" } }
        val acc = byApp.getOrPut(key) { AppAcc(packageName = pass.packageName, appName = displayApp) }
        acc.count += 1
        acc.seconds += secs
        if (isToday) acc.todayCount += 1
    }

    val breakdowns = byApp.values
        .map {
            AppBreakBreakdown(
                packageName = it.packageName,
                appName = it.appName,
                breakCount = it.count,
                totalSeconds = it.seconds,
                todayCount = it.todayCount
            )
        }
        .sortedWith(compareByDescending<AppBreakBreakdown> { it.totalSeconds }.thenByDescending { it.breakCount })

    val avgSecs = if (sorted.isNotEmpty()) totalSecs / sorted.size else 0

    return BreakPassAnalyticsSummary(
        todayBreaksCount = todayCount,
        todayBreakSeconds = todaySecs,
        totalBreaksCount = sorted.size,
        totalBreakSeconds = totalSecs,
        averageBreakSeconds = avgSecs,
        appBreakdowns = breakdowns,
        recentPasses = sorted.take(5)
    )
}

@Composable
fun BreakPassAnalyticsCard(
    breakPasses: List<BreakPassEntity>,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val summary = remember(breakPasses, today, zone) {
        summarizeBreakPasses(breakPasses, today = today, zone = zone)
    }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    AnalyticsCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Focus Shield Breaks",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Apps unlocked & break lengths",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = if (summary.todayBreaksCount > 0) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = "Today: ${summary.todayBreaksCount}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (summary.todayBreaksCount > 0) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (summary.totalBreaksCount == 0) {
            Text(
                text = "No break passes recorded yet. When you hold to unlock an app on Focus Shield (1m-5m), the app name, break count, and duration appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BreakMetricTile(
                    label = "Total breaks",
                    value = summary.totalBreaksCount.toString(),
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                BreakMetricTile(
                    label = "Break time",
                    value = formatBreakDuration(summary.totalBreakSeconds),
                    accent = false,
                    modifier = Modifier.weight(1f)
                )
                BreakMetricTile(
                    label = "Avg length",
                    value = formatBreakDuration(summary.averageBreakSeconds),
                    accent = false,
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.appBreakdowns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "APPS USED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontSize = 10.5.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val maxAppSeconds = summary.appBreakdowns.maxOf { it.totalSeconds }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary.appBreakdowns.take(5).forEach { app ->
                        val ratio = (app.totalSeconds.toFloat() / maxAppSeconds.toFloat()).coerceIn(0.06f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val countWord = if (app.breakCount == 1) "break" else "breaks"
                                Text(
                                    text = "${app.breakCount} $countWord · ${formatBreakDuration(app.totalSeconds)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            }

            if (summary.recentPasses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "RECENT BREAKS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontSize = 10.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.recentPasses.forEach { pass ->
                        val zdt = Instant.ofEpochMilli(pass.startedAtMillis).atZone(zone)
                        val dayLabel = if (zdt.toLocalDate() == today) "Today" else zdt.format(dateFmt)
                        val whenText = "$dayLabel · ${zdt.format(timeFmt)}"
                        val durationText = formatBreakDuration(pass.actualSeconds)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pass.appName.ifBlank { pass.packageName },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = whenText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = durationText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (pass.endedEarly) {
                                    Text(
                                        text = "Ended early",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakMetricTile(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (accent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
