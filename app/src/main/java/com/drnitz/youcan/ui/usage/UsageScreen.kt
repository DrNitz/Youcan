package com.drnitz.youcan.ui.usage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.domain.model.AppUsageCategory
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.HourlyUsageStat
import java.time.LocalDate

@Composable
fun UsageScreen(
    usageList: List<AppUsageInfo>,
    hasPermission: Boolean,
    hourlyStats: List<HourlyUsageStat> = emptyList(),
    todayFocusMinutes: Long = 0L,
    selectedDate: LocalDate = LocalDate.now(),
    selectedFilter: UsageFilter = UsageFilter.ALL,
    searchQuery: String = "",
    inspectedApp: AppUsageInfo? = null,
    inspectedAppHourly: List<Int> = emptyList(),
    onSelectDate: (LocalDate) -> Unit = {},
    onSelectFilter: (UsageFilter) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onInspectApp: (AppUsageInfo) -> Unit = {},
    onDismissInspector: () -> Unit = {},
    onRefreshUsage: () -> Unit = {},
    onToggleDistracting: (AppUsageInfo, Boolean) -> Unit,
    onSetAppCategory: (AppUsageInfo, AppUsageCategory) -> Unit = { info, cat ->
        onToggleDistracting(info, cat == AppUsageCategory.DISTRACTING)
    },
    onApplyPresets: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    // Auto-refresh immediately upon returning from Android Usage Access settings
    LifecycleResumeEffect(Unit) {
        onRefreshUsage()
        onPauseOrDispose { }
    }

    val totalScreenMinutes = remember(usageList) {
        usageList.sumOf { it.totalTimeMillis } / 60_000L
    }
    val productiveAppMinutes = remember(usageList) {
        usageList.filter { it.isProductive }.sumOf { it.totalTimeMillis } / 60_000L
    }
    val distractingMinutes = remember(usageList) {
        usageList.filter { it.isDistracting }.sumOf { it.totalTimeMillis } / 60_000L
    }
    val productiveCount = remember(usageList) { usageList.count { it.isProductive } }
    val distractingCount = remember(usageList) { usageList.count { it.isDistracting } }
    val leakCount = remember(usageList) { usageList.count { it.inSessionTimeMillis >= 60_000L } }
    val maxUsageMillis = remember(usageList) {
        usageList.maxOfOrNull { it.totalTimeMillis } ?: 0L
    }
    val filteredApps = remember(usageList, selectedFilter, searchQuery) {
        UsageViewModel.filterAndSearchUsage(usageList, selectedFilter, searchQuery)
    }

    val bottomClearance = rememberBottomOverlayClearance()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!hasPermission) {
                item {
                    UsagePermissionBanner(
                        onGrantClick = { PermissionHelper.openUsageAccessSettings(context) }
                    )
                }
            } else {
                item {
                    UsageDateStrip(
                        selectedDate = selectedDate,
                        onSelectDate = onSelectDate
                    )
                }

                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            FocusDistractionRatioCard(
                                focusMinutes = todayFocusMinutes,
                                productiveAppMinutes = productiveAppMinutes,
                                distractingMinutes = distractingMinutes,
                                totalScreenMinutes = totalScreenMinutes,
                                distractingAppCount = distractingCount,
                                onFilterProductive = {
                                    onSelectFilter(
                                        if (selectedFilter == UsageFilter.PRODUCTIVE) UsageFilter.ALL else UsageFilter.PRODUCTIVE
                                    )
                                },
                                onFilterDistracting = {
                                    onSelectFilter(
                                        if (selectedFilter == UsageFilter.DISTRACTING) UsageFilter.ALL else UsageFilter.DISTRACTING
                                    )
                                },
                                onAutoTagPresets = onApplyPresets,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            HourlyUsageCanvasHistogram(
                                hourlyStats = hourlyStats,
                                selectedDate = selectedDate,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    item {
                        FocusDistractionRatioCard(
                            focusMinutes = todayFocusMinutes,
                            productiveAppMinutes = productiveAppMinutes,
                            distractingMinutes = distractingMinutes,
                            totalScreenMinutes = totalScreenMinutes,
                            distractingAppCount = distractingCount,
                            onFilterProductive = {
                                onSelectFilter(
                                    if (selectedFilter == UsageFilter.PRODUCTIVE) UsageFilter.ALL else UsageFilter.PRODUCTIVE
                                )
                            },
                            onFilterDistracting = {
                                onSelectFilter(
                                    if (selectedFilter == UsageFilter.DISTRACTING) UsageFilter.ALL else UsageFilter.DISTRACTING
                                )
                            },
                            onAutoTagPresets = onApplyPresets
                        )
                    }

                    if (hourlyStats.isNotEmpty()) {
                        item {
                            HourlyUsageCanvasHistogram(
                                hourlyStats = hourlyStats,
                                selectedDate = selectedDate
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val titleText = if (selectedDate == LocalDate.now()) {
                                "Apps Used Today (${filteredApps.size})"
                            } else {
                                "Apps Used (${filteredApps.size})"
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            IconButton(
                                onClick = {
                                    if (searchExpanded && searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                    searchExpanded = !searchExpanded
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = if (searchExpanded) "Close Search" else "Search Apps",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = searchExpanded) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = { Text("Filter by app name...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        UsageFilterStrip(
                            selectedFilter = selectedFilter,
                            onSelectFilter = onSelectFilter,
                            allCount = usageList.size,
                            productiveCount = productiveCount,
                            distractingCount = distractingCount,
                            leakCount = leakCount
                        )
                    }
                }

                if (filteredApps.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when {
                                    usageList.isEmpty() -> "No app activity recorded for this day"
                                    searchQuery.isNotBlank() -> "No apps match \"$searchQuery\""
                                    selectedFilter == UsageFilter.PRODUCTIVE -> "No Productive apps tagged yet — tap the check badge on an app"
                                    selectedFilter == UsageFilter.DISTRACTING -> "No Distracting apps flagged yet"
                                    selectedFilter == UsageFilter.IN_FOCUS -> "Zero apps opened during focus sessions"
                                    else -> "No app usage recorded"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredApps,
                        key = { _, info -> info.packageName }
                    ) { _, info ->
                        AppUsageCard(
                            info = info,
                            maxUsageMillis = maxUsageMillis,
                            onInspect = { onInspectApp(info) },
                            onSetCategory = { category ->
                                onSetAppCategory(info, category)
                            }
                        )
                    }
                }
            }
        }
    }

    if (inspectedApp != null) {
        AppUsageInspectorSheet(
            info = inspectedApp,
            hourlyMinutes = inspectedAppHourly,
            onDismiss = onDismissInspector,
            onSetCategory = { category ->
                onSetAppCategory(inspectedApp, category)
            }
        )
    }
}
