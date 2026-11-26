package com.drnitz.youcan.ui.streaks

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StreakInsightsSnapshot
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareableStreakCardDialog(
    streakData: StreakData,
    insights: StreakInsightsSnapshot = StreakInsightsSnapshot(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedStyle by remember { mutableStateOf(StreakPosterStyle.FLAME_HERO) }
    var selectedFormat by remember { mutableStateOf(StreakPosterFormat.STORY_9_16) }
    var darkSurface by remember { mutableStateOf(false) }
    var hideMinutes by remember { mutableStateOf(false) }
    var isRendering by remember { mutableStateOf(false) }

    val config = StreakPosterConfig(
        style = selectedStyle,
        format = selectedFormat,
        darkSurface = darkSurface,
        hideMinutes = hideMinutes
    )

    val previewBg = if (darkSurface) {
        Brush.verticalGradient(listOf(Color(0xFF0E1318), Color(0xFF161F28)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFBF9F6), Color(0xFFF2EDE6)))
    }
    val previewTitleColor = if (darkSurface) Color(0xFFF8FAFC) else Color(0xFF151922)
    val previewMutedColor = if (darkSurface) Color(0xFF94A3B8) else Color(0xFF64748B)
    val previewCardColor = if (darkSurface) Color(0xFF1C2630) else Color.White

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Share Streak Poster",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            // Style picker
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StreakPosterStyle.entries) { style ->
                    val selected = style == selectedStyle
                    Surface(
                        onClick = {
                            haptic.lightClick()
                            selectedStyle = style
                        },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (!selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Format + Surface + Privacy controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        haptic.lightClick()
                        selectedFormat = if (selectedFormat == StreakPosterFormat.STORY_9_16) {
                            StreakPosterFormat.POST_4_5
                        } else {
                            StreakPosterFormat.STORY_9_16
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = selectedFormat.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }

                Surface(
                    onClick = {
                        haptic.lightClick()
                        darkSurface = !darkSurface
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (darkSurface) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (darkSurface) "Dark" else "Light", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Surface(
                    onClick = {
                        haptic.lightClick()
                        hideMinutes = !hideMinutes
                    },
                    shape = CircleShape,
                    color = if (hideMinutes) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hide Mins", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Live Compose Poster Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(previewBg)
                    .padding(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = previewCardColor,
                    border = BorderStroke(1.dp, previewMutedColor.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        when (selectedStyle) {
                            StreakPosterStyle.FLAME_HERO -> {
                                StreakFlameEmblem(
                                    isActiveToday = true,
                                    surfaceColor = previewCardColor,
                                    size = 64.dp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${streakData.currentStreak}",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = previewTitleColor
                                )
                                Text(
                                    text = "Day Focus Streak",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = previewTitleColor
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                if (insights.currentWeekDays.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        insights.currentWeekDays.forEach { d ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(d.dayInitial, fontSize = 10.sp, color = previewMutedColor)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (d.isGoalMet) Color(0xFFFF7A33)
                                                            else previewMutedColor.copy(alpha = 0.15f)
                                                        )
                                                ) {
                                                    if (d.isGoalMet) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = "${d.dayOfMonth}",
                                                            fontSize = 10.sp,
                                                            color = previewTitleColor
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    PosterMiniStat("Active", "${insights.activeDays30d}d", previewTitleColor, previewMutedColor)
                                    PosterMiniStat("Sessions", "${insights.totalSessionsCount}", previewTitleColor, previewMutedColor)
                                    PosterMiniStat("Best", "${streakData.longestStreak}d", previewTitleColor, previewMutedColor)
                                    PosterMiniStat(
                                        "Focus",
                                        if (hideMinutes) "Hidden" else formatStreakDuration(insights.totalMinutesAllTime),
                                        previewTitleColor,
                                        previewMutedColor
                                    )
                                }
                            }
                            StreakPosterStyle.MATRIX_30D -> {
                                Text(
                                    text = "30-DAY MATRIX",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                    color = previewMutedColor
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${streakData.currentStreak}d Streak",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = previewTitleColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (hideMinutes) "Best ${streakData.longestStreak}d • ${insights.activeDays30d}/30 days"
                                    else "Best ${streakData.longestStreak}d • ${formatStreakDuration(insights.totalMinutesAllTime)} total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = previewMutedColor
                                )
                            }
                            StreakPosterStyle.WEEKLY_MOMENTUM -> {
                                Text(
                                    text = "WEEKLY MOMENTUM",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                    color = previewMutedColor
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (hideMinutes) "${insights.currentWeekDays.count { it.isGoalMet }}/7 Goal Days"
                                    else "${insights.thisWeekTotalMinutes}m Focused",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFFF7A33)
                                )
                                insights.weekOverWeekDeltaPercent?.let { delta ->
                                    Text(
                                        text = "${if (delta >= 0) "+" else ""}$delta% vs last week",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF16A34A)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "YOUCAN FOCUS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            ),
                            color = previewMutedColor
                        )
                    }
                }
            }

            // Share Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isRendering) return@Button
                        isRendering = true
                        coroutineScope.launch {
                            val uri = StreakPosterRenderer.renderAndSavePosterUri(
                                context = context,
                                streakData = streakData,
                                insights = insights,
                                config = config
                            )
                            isRendering = false
                            if (uri != null) {
                                shareStreakImage(context, uri, streakData, hideMinutes)
                                onDismiss()
                            } else {
                                shareStreakText(context, streakData, hideMinutes)
                                onDismiss()
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (isRendering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRendering) "Exporting..." else "Share Poster", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        shareStreakText(context, streakData, hideMinutes)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Text Only")
                }
            }
        }
    }
}

@Composable
private fun PosterMiniStat(
    label: String,
    value: String,
    titleColor: Color,
    mutedColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = mutedColor)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = titleColor)
    }
}

private fun shareStreakImage(
    context: Context,
    imageUri: android.net.Uri,
    streakData: StreakData,
    hideMinutes: Boolean
) {
    val caption = if (hideMinutes) {
        "On a ${streakData.currentStreak}-day consistency streak with Youcan Focus."
    } else {
        "${streakData.currentStreak}-day focus streak on Youcan Focus (${streakData.todayMinutes}m today)."
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, imageUri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share Streak Poster"))
}

private fun shareStreakText(
    context: Context,
    streakData: StreakData,
    hideMinutes: Boolean
) {
    val message = if (hideMinutes) {
        "I'm on a ${streakData.currentStreak}-day focus streak with Youcan Focus!"
    } else {
        "I'm on a ${streakData.currentStreak}-day focus streak with Youcan Focus! Today's focus: ${streakData.todayMinutes} minutes."
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, message)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share your streak"))
}
