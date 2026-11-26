package com.drnitz.youcan.ui.usage

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.drnitz.youcan.core.designsystem.components.ConcentricActivityRingsCanvas
import com.drnitz.youcan.core.designsystem.components.ConcentricRingSpec
import com.drnitz.youcan.core.designsystem.components.PinSoftCard
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.AppUsageCategory
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.HourlyUsageStat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(120)
    private val missing = mutableSetOf<String>()

    fun get(pkg: String): ImageBitmap? = synchronized(this) { cache.get(pkg) }
    fun isMissing(pkg: String): Boolean = synchronized(this) { missing.contains(pkg) }

    fun put(pkg: String, bitmap: ImageBitmap) {
        synchronized(this) {
            missing.remove(pkg)
            cache.put(pkg, bitmap)
        }
    }

    fun markMissing(pkg: String) {
        synchronized(this) { missing.add(pkg) }
    }
}

internal fun formatUsageDurationMillis(millis: Long): String {
    val totalMinutes = millis / 60_000L
    return when {
        totalMinutes <= 0L && millis > 0L -> "<1m"
        totalMinutes < 60L -> "${totalMinutes}m"
        totalMinutes % 60L == 0L -> "${totalMinutes / 60L}h"
        else -> "${totalMinutes / 60L}h ${totalMinutes % 60L}m"
    }
}

internal fun formatUsageMinutes(minutes: Long): String {
    val safe = minutes.coerceAtLeast(0L)
    val h = safe / 60L
    val m = safe % 60L
    return when {
        h > 0L && m > 0L -> "${h}h ${m}m"
        h > 0L -> "${h}h"
        else -> "${m}m"
    }
}

@Composable
fun AppLogoBadge(
    packageName: String,
    appName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp
) {
    val context = LocalContext.current
    val cachedInitial = remember(packageName) { AppIconCache.get(packageName) }
    val iconBitmap by produceState<ImageBitmap?>(initialValue = cachedInitial, key1 = packageName) {
        if (value != null || AppIconCache.isMissing(packageName)) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawable.toBitmap(width = 96, height = 96).asImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            AppIconCache.put(packageName, loaded)
            value = loaded
        } else {
            AppIconCache.markMissing(packageName)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(shape)
            )
        } else {
            Text(
                text = appName.trim().take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun UsageDateStrip(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val today = remember { LocalDate.now() }
    val dayFormatter = remember { DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()) }
    val dates = remember(today) { (0L..6L).map { today.minusDays(it) } }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(dates, key = { it.toString() }) { date ->
            val isSelected = date == selectedDate
            val label = when (date) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> date.format(dayFormatter)
            }
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                label = "date_bg"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "date_fg"
            )

            Surface(
                onClick = {
                    if (!isSelected) {
                        haptic.lightClick()
                        onSelectDate(date)
                    }
                },
                shape = CircleShape,
                color = bgColor,
                border = if (!isSelected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                } else null,
                modifier = Modifier.heightIn(min = 40.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun UsagePermissionBanner(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PinSoftCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Usage Access Needed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "100% on-device privacy • zero cloud sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Grant Android Usage Access to see app logos, mark Productive or Distracting apps, and inspect hourly screen patterns.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 46.dp)
            ) {
                Text("Enable Usage Access", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun FocusDistractionRatioCard(
    focusMinutes: Long,
    productiveAppMinutes: Long = 0L,
    distractingMinutes: Long,
    totalScreenMinutes: Long,
    distractingAppCount: Int = 0,
    onFilterProductive: (() -> Unit)? = null,
    onFilterDistracting: (() -> Unit)? = null,
    onAutoTagPresets: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val balance = remember(focusMinutes, productiveAppMinutes, distractingMinutes) {
        UsageViewModel.computeProductiveBalance(
            focusMinutes = focusMinutes,
            productiveAppMinutes = productiveAppMinutes,
            distractingMinutes = distractingMinutes
        )
    }

    val focusColor = MaterialTheme.colorScheme.primary
    val productiveAppColor = MaterialTheme.colorScheme.secondary
    val distColor = MaterialTheme.colorScheme.error

    val totalTracked = (balance.combinedProductiveMinutes + distractingMinutes).coerceAtLeast(1L)
    val hasActivity = (balance.combinedProductiveMinutes + distractingMinutes) > 0L

    val insightText = when {
        !hasActivity ->
            "Start a focus session or tag Productive & Distracting apps below to measure your balance."
        balance.combinedProductiveMinutes >= distractingMinutes * 2 ->
            "${balance.productivePercent}% of tracked time stayed productive (${formatUsageMinutes(balance.combinedProductiveMinutes)} combined)."
        balance.combinedProductiveMinutes >= distractingMinutes ->
            "Productive time leads distractions (${formatUsageMinutes(balance.combinedProductiveMinutes)} vs ${formatUsageMinutes(distractingMinutes)})."
        else ->
            "Distractions exceeded productive time (${formatUsageMinutes(distractingMinutes)} vs ${formatUsageMinutes(balance.combinedProductiveMinutes)})."
    }

    val productiveAppsShare = if (hasActivity) {
        (productiveAppMinutes.toFloat() / totalTracked.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val distShare = if (hasActivity) {
        (distractingMinutes.toFloat() / totalTracked.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val ratioRings = listOf(
        ConcentricRingSpec(
            progress = if (hasActivity) balance.productiveRatio else 0f,
            startColor = focusColor.copy(alpha = 0.78f),
            endColor = focusColor,
            trackColor = focusColor.copy(alpha = 0.14f),
            highlighted = true
        ),
        ConcentricRingSpec(
            progress = productiveAppsShare,
            startColor = productiveAppColor.copy(alpha = 0.75f),
            endColor = productiveAppColor,
            trackColor = productiveAppColor.copy(alpha = 0.14f),
            highlighted = false
        ),
        ConcentricRingSpec(
            progress = distShare,
            startColor = distColor.copy(alpha = 0.72f),
            endColor = distColor,
            trackColor = distColor.copy(alpha = 0.14f),
            highlighted = false
        )
    )

    PinSoftCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Productive Balance",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Surface(
                    shape = CircleShape,
                    color = if (balance.productivePercent >= 50 || !hasActivity) {
                        focusColor.copy(alpha = 0.15f)
                    } else {
                        distColor.copy(alpha = 0.15f)
                    }
                ) {
                    Text(
                        text = if (hasActivity) "${balance.productivePercent}% PRODUCTIVE" else "READY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (balance.productivePercent >= 50 || !hasActivity) focusColor else distColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(122.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ConcentricActivityRingsCanvas(
                        rings = ratioRings,
                        outlineColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(122.dp),
                        strokeWidth = 6.dp,
                        ringGap = 3.5.dp,
                        tickCount = 12
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (hasActivity) "${balance.productivePercent}%" else "--",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "SCORE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RatioLegendRow(
                        dotColor = focusColor,
                        label = "Focus Timer",
                        value = formatUsageMinutes(focusMinutes),
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                    RatioLegendRow(
                        dotColor = productiveAppColor,
                        label = "Productive Apps",
                        value = formatUsageMinutes(productiveAppMinutes),
                        valueColor = productiveAppColor,
                        onClick = onFilterProductive?.let { action ->
                            {
                                haptic.lightClick()
                                action()
                            }
                        }
                    )
                    RatioLegendRow(
                        dotColor = distColor,
                        label = "Distracting",
                        value = formatUsageMinutes(distractingMinutes),
                        valueColor = distColor,
                        onClick = onFilterDistracting?.let { action ->
                            {
                                haptic.lightClick()
                                action()
                            }
                        }
                    )
                    RatioLegendRow(
                        dotColor = MaterialTheme.colorScheme.outline,
                        label = "Screen Total",
                        value = formatUsageMinutes(totalScreenMinutes),
                        valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = insightText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (distractingAppCount == 0 && totalScreenMinutes > 0L && onAutoTagPresets != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = {
                        haptic.lightClick()
                        onAutoTagPresets()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Auto-flag social & video distractions",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RatioLegendRow(
    dotColor: Color,
    label: String,
    value: String,
    valueColor: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
fun HourlyUsageCanvasHistogram(
    hourlyStats: List<HourlyUsageStat>,
    selectedDate: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val focusColor = MaterialTheme.colorScheme.primary
    val productiveColor = MaterialTheme.colorScheme.secondary
    val distColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

    var selectedHour by remember(selectedDate) { mutableStateOf<Int?>(null) }

    val statsByHour = remember(hourlyStats) {
        hourlyStats.associateBy { it.hour }
    }
    val peakMinute = remember(hourlyStats) {
        hourlyStats.maxOfOrNull {
            maxOf(it.focusMinutes, it.productiveAppMinutes, it.distractingMinutes)
        }?.coerceAtLeast(15) ?: 60
    }

    PinSoftCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hourly Activity",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendDot(color = focusColor, label = "Focus")
                    LegendDot(color = productiveColor, label = "Productive")
                    LegendDot(color = distColor, label = "Distract")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = selectedHour,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hour_readout"
            ) { hour ->
                if (hour != null) {
                    val stat = statsByHour[hour]
                    val fMins = stat?.focusMinutes ?: 0
                    val pMins = stat?.productiveAppMinutes ?: 0
                    val dMins = stat?.distractingMinutes ?: 0
                    val startLabel = String.format(Locale.getDefault(), "%02d:00", hour)
                    val endLabel = String.format(Locale.getDefault(), "%02d:00", (hour + 1) % 24)
                    Surface(
                        onClick = {
                            haptic.lightClick()
                            selectedHour = null
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$startLabel–$endLabel • ${fMins}m focus • ${pMins}m prod • ${dMins}m dist",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear selection",
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Tap or slide across bars to inspect an hour",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .pointerInput(hourlyStats) {
                        detectTapGestures { offset ->
                            if (size.width <= 0) return@detectTapGestures
                            val hour = ((offset.x / size.width.toFloat()) * 24f).toInt().coerceIn(0, 23)
                            haptic.lightClick()
                            selectedHour = if (selectedHour == hour) null else hour
                        }
                    }
                    .pointerInput(hourlyStats) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val hour = ((change.position.x / size.width.toFloat()) * 24f).toInt().coerceIn(0, 23)
                            if (selectedHour != hour) {
                                haptic.lightClick()
                                selectedHour = hour
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height - 16f
                val maxMinutes = peakMinute.toFloat()
                val slotWidth = w / 24f
                val barW = (slotWidth * 0.25f).coerceAtLeast(2f)

                drawLine(
                    color = gridColor.copy(alpha = 0.2f),
                    start = Offset(0f, h * 0.5f),
                    end = Offset(w, h * 0.5f),
                    strokeWidth = 1f
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h),
                    end = Offset(w, h),
                    strokeWidth = 1.2f
                )

                selectedHour?.let { activeHour ->
                    drawRoundRect(
                        color = focusColor.copy(alpha = 0.11f),
                        topLeft = Offset(activeHour * slotWidth, 0f),
                        size = Size(slotWidth, h),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }

                for (hour in 0..23) {
                    val stat = statsByHour[hour]
                    val hourX = hour * slotWidth
                    val alphaMultiplier = if (selectedHour == null || selectedHour == hour) 1f else 0.32f
                    val focusH = (((stat?.focusMinutes ?: 0).toFloat() / maxMinutes) * h).coerceAtLeast(0f)
                    val prodH = (((stat?.productiveAppMinutes ?: 0).toFloat() / maxMinutes) * h).coerceAtLeast(0f)
                    val distH = (((stat?.distractingMinutes ?: 0).toFloat() / maxMinutes) * h).coerceAtLeast(0f)

                    if (focusH > 0f) {
                        val drawH = focusH.coerceAtLeast(4f)
                        drawRoundRect(
                            color = focusColor.copy(alpha = alphaMultiplier),
                            topLeft = Offset(hourX + 1.5f, h - drawH),
                            size = Size(barW, drawH),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }

                    if (prodH > 0f) {
                        val drawH = prodH.coerceAtLeast(4f)
                        drawRoundRect(
                            color = productiveColor.copy(alpha = alphaMultiplier),
                            topLeft = Offset(hourX + barW + 2.5f, h - drawH),
                            size = Size(barW, drawH),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }

                    if (distH > 0f) {
                        val drawH = distH.coerceAtLeast(4f)
                        drawRoundRect(
                            color = distColor.copy(alpha = alphaMultiplier),
                            topLeft = Offset(hourX + (barW * 2f) + 3.5f, h - drawH),
                            size = Size(barW, drawH),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("00:00", "06:00", "12:00", "18:00", "23:00").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
    }
}

@Composable
fun UsageFilterStrip(
    selectedFilter: UsageFilter,
    onSelectFilter: (UsageFilter) -> Unit,
    allCount: Int,
    productiveCount: Int,
    distractingCount: Int,
    leakCount: Int,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(UsageFilter.entries) { filter ->
            val count = when (filter) {
                UsageFilter.ALL -> allCount
                UsageFilter.PRODUCTIVE -> productiveCount
                UsageFilter.DISTRACTING -> distractingCount
                UsageFilter.IN_FOCUS -> leakCount
            }
            val selected = selectedFilter == filter
            val bgColor by animateColorAsState(
                targetValue = when {
                    selected && filter == UsageFilter.DISTRACTING -> MaterialTheme.colorScheme.errorContainer
                    selected && filter == UsageFilter.PRODUCTIVE -> MaterialTheme.colorScheme.secondaryContainer
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "filter_bg"
            )
            val textColor = when {
                selected && filter == UsageFilter.DISTRACTING -> MaterialTheme.colorScheme.onErrorContainer
                selected && filter == UsageFilter.PRODUCTIVE -> MaterialTheme.colorScheme.onSecondaryContainer
                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                onClick = {
                    haptic.lightClick()
                    onSelectFilter(filter)
                },
                shape = CircleShape,
                color = bgColor,
                border = if (selected) {
                    BorderStroke(
                        1.dp,
                        when (filter) {
                            UsageFilter.DISTRACTING -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            UsageFilter.PRODUCTIVE -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        }
                    )
                } else null,
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Text(
                    text = "${filter.label} ($count)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = textColor,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun AppUsageCard(
    info: AppUsageInfo,
    maxUsageMillis: Long,
    onInspect: () -> Unit,
    onSetCategory: (AppUsageCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val inSessionMins = info.inSessionTimeMillis / 60_000L
    val shareFraction = if (maxUsageMillis > 0L) {
        (info.totalTimeMillis.toFloat() / maxUsageMillis.toFloat()).coerceIn(0.04f, 1f)
    } else 0f
    val animatedShare by animateFloatAsState(
        targetValue = shareFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "app_share"
    )

    val accentColor by animateColorAsState(
        targetValue = when (info.category) {
            AppUsageCategory.PRODUCTIVE -> MaterialTheme.colorScheme.secondary
            AppUsageCategory.DISTRACTING -> MaterialTheme.colorScheme.error
            AppUsageCategory.NEUTRAL -> MaterialTheme.colorScheme.primary
        },
        label = "usage_bar_color"
    )

    PinSoftCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        onClick = {
            haptic.lightClick()
            onInspect()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogoBadge(
                packageName = info.packageName,
                appName = info.appName,
                size = 44.dp,
                cornerRadius = 12.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = info.appName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = formatUsageDurationMillis(info.totalTimeMillis),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = when (info.category) {
                            AppUsageCategory.PRODUCTIVE -> MaterialTheme.colorScheme.secondary
                            AppUsageCategory.DISTRACTING -> MaterialTheme.colorScheme.error
                            AppUsageCategory.NEUTRAL -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                LinearProgressIndicator(
                    progress = { animatedShare },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when {
                        info.isProductive -> {
                            Text(
                                text = if (inSessionMins > 0L) "Productive • ${inSessionMins}m in focus" else "Productive app",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        inSessionMins > 0L -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${inSessionMins}m in focus",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        info.isDistracting -> {
                            Text(
                                text = "Distracting • Shielded",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            )
                        }
                        else -> {
                            Text(
                                text = "Tap for hourly details",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Dual 1-tap category pill: Left = Productive, Right = Distracting
            val prodBg by animateColorAsState(
                targetValue = if (info.isProductive) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "prod_pill_bg"
            )
            val distBg by animateColorAsState(
                targetValue = if (info.isDistracting) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "dist_pill_bg"
            )
            val prodTint = if (info.isProductive) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            val distTint = if (info.isDistracting) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.height(40.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(38.dp)
                            .fillMaxHeight()
                            .background(prodBg)
                            .clickable {
                                haptic.toggleCheck()
                                val next = if (info.isProductive) {
                                    AppUsageCategory.NEUTRAL
                                } else {
                                    AppUsageCategory.PRODUCTIVE
                                }
                                onSetCategory(next)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = "Mark as Productive app",
                            tint = prodTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(38.dp)
                            .fillMaxHeight()
                            .background(distBg)
                            .clickable {
                                haptic.toggleCheck()
                                val next = if (info.isDistracting) {
                                    AppUsageCategory.NEUTRAL
                                } else {
                                    AppUsageCategory.DISTRACTING
                                }
                                onSetCategory(next)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = "Mark as Distracting app",
                            tint = distTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUsageInspectorSheet(
    info: AppUsageInfo,
    hourlyMinutes: List<Int>,
    onDismiss: () -> Unit,
    onSetCategory: (AppUsageCategory) -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val focusMins = info.inSessionTimeMillis / 60_000L
    val freeMins = info.outSessionTimeMillis / 60_000L
    val focusLeakPct = if (info.totalTimeMillis > 0L) {
        ((info.inSessionTimeMillis.toFloat() / info.totalTimeMillis.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else 0

    val peakEntry = remember(hourlyMinutes) {
        hourlyMinutes.withIndex().maxByOrNull { it.value }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppLogoBadge(
                    packageName = info.packageName,
                    appName = info.appName,
                    size = 56.dp,
                    cornerRadius = 16.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.appName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = info.packageName,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InspectorStatTile(
                    label = "Total Screen",
                    value = formatUsageDurationMillis(info.totalTimeMillis),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                InspectorStatTile(
                    label = "In Focus",
                    value = "${focusMins}m ($focusLeakPct%)",
                    valueColor = when {
                        info.isProductive -> MaterialTheme.colorScheme.secondary
                        focusMins > 0L -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f)
                )
                InspectorStatTile(
                    label = "Outside Focus",
                    value = formatUsageMinutes(freeMins),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "24h App Timeline",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        if (peakEntry != null && peakEntry.value > 0) {
                            Text(
                                text = "Peak ${String.format(Locale.getDefault(), "%02d:00", peakEntry.index)} (${peakEntry.value}m)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val barColor = when (info.category) {
                        AppUsageCategory.PRODUCTIVE -> MaterialTheme.colorScheme.secondary
                        AppUsageCategory.DISTRACTING -> MaterialTheme.colorScheme.error
                        AppUsageCategory.NEUTRAL -> MaterialTheme.colorScheme.primary
                    }
                    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    val maxMins = (hourlyMinutes.maxOrNull() ?: 0).coerceAtLeast(10).toFloat()

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        val slotW = size.width / 24f
                        val barW = (slotW * 0.6f).coerceAtLeast(3f)
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1f
                        )
                        for (h in 0..23) {
                            val mins = hourlyMinutes.getOrElse(h) { 0 }
                            val ratio = mins.toFloat() / maxMins
                            val barH = if (mins > 0) (ratio * (size.height - 6f)).coerceAtLeast(4f) else 2f
                            drawRoundRect(
                                color = if (mins > 0) barColor else trackColor,
                                topLeft = Offset(h * slotW + (slotW - barW) / 2f, size.height - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("00h", "06h", "12h", "18h", "23h").forEach {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "App Classification",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (info.category) {
                    AppUsageCategory.PRODUCTIVE -> "Counts toward your combined Productive Balance and is excluded from Focus Shield blocks."
                    AppUsageCategory.NEUTRAL -> "Tracked in screen time without shifting Productive vs. Distracting balance."
                    AppUsageCategory.DISTRACTING -> "Counts against Productive Balance and is blocked by Focus Shield."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryOptionButton(
                    label = "Productive",
                    icon = Icons.Rounded.TaskAlt,
                    selected = info.category == AppUsageCategory.PRODUCTIVE,
                    selectedBg = MaterialTheme.colorScheme.secondaryContainer,
                    selectedFg = MaterialTheme.colorScheme.onSecondaryContainer,
                    borderAccent = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        haptic.toggleCheck()
                        onSetCategory(AppUsageCategory.PRODUCTIVE)
                    },
                    modifier = Modifier.weight(1f)
                )
                CategoryOptionButton(
                    label = "Neutral",
                    icon = Icons.Rounded.RadioButtonUnchecked,
                    selected = info.category == AppUsageCategory.NEUTRAL,
                    selectedBg = MaterialTheme.colorScheme.primaryContainer,
                    selectedFg = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderAccent = MaterialTheme.colorScheme.primary,
                    onClick = {
                        haptic.lightClick()
                        onSetCategory(AppUsageCategory.NEUTRAL)
                    },
                    modifier = Modifier.weight(1f)
                )
                CategoryOptionButton(
                    label = "Distracting",
                    icon = Icons.Rounded.Security,
                    selected = info.category == AppUsageCategory.DISTRACTING,
                    selectedBg = MaterialTheme.colorScheme.errorContainer,
                    selectedFg = MaterialTheme.colorScheme.onErrorContainer,
                    borderAccent = MaterialTheme.colorScheme.error,
                    onClick = {
                        haptic.toggleCheck()
                        onSetCategory(AppUsageCategory.DISTRACTING)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    haptic.lightClick()
                    runCatching {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", info.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "System App Info",
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open System App Info", maxLines = 1)
            }
        }
    }
}

@Composable
private fun CategoryOptionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    borderAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) selectedBg else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) borderAccent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) selectedFg else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InspectorStatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
