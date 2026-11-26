package com.drnitz.youcan.ui.usage

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.AppUsageCategory
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.HourlyUsageStat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class UsageFilter(val label: String) {
    ALL("All"),
    PRODUCTIVE("Productive"),
    DISTRACTING("Distracting"),
    IN_FOCUS("Focus Leaks")
}

data class ProductiveBalanceSummary(
    val combinedProductiveMinutes: Long,
    val focusMinutes: Long,
    val productiveAppMinutes: Long,
    val distractingMinutes: Long,
    val productiveRatio: Float,
    val productivePercent: Int
)

class UsageViewModel(
    private val context: Context,
    private val usageRepo: UsageRepository
) : ViewModel() {

    private val _usageList = MutableStateFlow<List<AppUsageInfo>>(emptyList())
    val usageList: StateFlow<List<AppUsageInfo>> = _usageList.asStateFlow()

    private val _hasPermission = MutableStateFlow(PermissionHelper.hasUsageStatsPermission(context))
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _hourlyStats = MutableStateFlow<List<HourlyUsageStat>>(emptyList())
    val hourlyStats: StateFlow<List<HourlyUsageStat>> = _hourlyStats.asStateFlow()

    private val _todayFocusMinutes = MutableStateFlow(0L)
    val todayFocusMinutes: StateFlow<Long> = _todayFocusMinutes.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedFilter = MutableStateFlow(UsageFilter.ALL)
    val selectedFilter: StateFlow<UsageFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _inspectedApp = MutableStateFlow<AppUsageInfo?>(null)
    val inspectedApp: StateFlow<AppUsageInfo?> = _inspectedApp.asStateFlow()

    private val _inspectedAppHourly = MutableStateFlow<List<Int>>(emptyList())
    val inspectedAppHourly: StateFlow<List<Int>> = _inspectedAppHourly.asStateFlow()

    init {
        checkPermissionAndLoad()
    }

    fun checkPermissionAndLoad() {
        val granted = PermissionHelper.hasUsageStatsPermission(context)
        _hasPermission.value = granted
        loadForDate(_selectedDate.value, granted)
    }

    fun selectDate(date: LocalDate) {
        if (date.isAfter(LocalDate.now())) return
        _selectedDate.value = date
        _inspectedApp.value = null
        _inspectedAppHourly.value = emptyList()
        val granted = PermissionHelper.hasUsageStatsPermission(context)
        _hasPermission.value = granted
        loadForDate(date, granted)
    }

    fun setFilter(filter: UsageFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun inspectApp(info: AppUsageInfo) {
        _inspectedApp.value = info
        _inspectedAppHourly.value = emptyList()
        val date = _selectedDate.value
        viewModelScope.launch {
            val hourly = usageRepo.getAppHourlyBreakdown(info.packageName, date)
            if (_inspectedApp.value?.packageName == info.packageName) {
                _inspectedAppHourly.value = hourly
            }
        }
    }

    fun dismissAppInspector() {
        _inspectedApp.value = null
        _inspectedAppHourly.value = emptyList()
    }

    fun setAppCategory(info: AppUsageInfo, category: AppUsageCategory) {
        val date = _selectedDate.value
        val isDistracting = category == AppUsageCategory.DISTRACTING
        val isProductive = category == AppUsageCategory.PRODUCTIVE

        _inspectedApp.value?.let { current ->
            if (current.packageName == info.packageName) {
                _inspectedApp.value = current.copy(
                    isDistracting = isDistracting,
                    isProductive = isProductive
                )
            }
        }
        viewModelScope.launch {
            usageRepo.setAppCategory(info.packageName, info.appName, category)
            if (_hasPermission.value) {
                _usageList.value = usageRepo.getUsageForDay(date)
            }
            _hourlyStats.value = usageRepo.getHourlyStats(date)
        }
    }

    fun setDistracting(info: AppUsageInfo, isDistracting: Boolean) {
        setAppCategory(
            info = info,
            category = if (isDistracting) AppUsageCategory.DISTRACTING else AppUsageCategory.NEUTRAL
        )
    }

    fun applyPresets() {
        val date = _selectedDate.value
        viewModelScope.launch {
            usageRepo.applyCommonDistractionPresets()
            if (_hasPermission.value) {
                val updated = usageRepo.getUsageForDay(date)
                _usageList.value = updated
                _inspectedApp.value?.let { inspected ->
                    updated.find { it.packageName == inspected.packageName }?.let {
                        _inspectedApp.value = it
                    }
                }
            }
            _hourlyStats.value = usageRepo.getHourlyStats(date)
        }
    }

    private fun loadForDate(date: LocalDate, granted: Boolean) {
        viewModelScope.launch {
            _todayFocusMinutes.value = usageRepo.getTodayFocusMinutes(date)
            _hourlyStats.value = usageRepo.getHourlyStats(date)
            _usageList.value = if (granted) usageRepo.getUsageForDay(date) else emptyList()
        }
    }

    companion object {
        fun filterAndSearchUsage(
            apps: List<AppUsageInfo>,
            filter: UsageFilter,
            query: String
        ): List<AppUsageInfo> {
            val trimmed = query.trim().lowercase()
            return apps.filter { app ->
                val matchesFilter = when (filter) {
                    UsageFilter.ALL -> true
                    UsageFilter.PRODUCTIVE -> app.isProductive
                    UsageFilter.DISTRACTING -> app.isDistracting
                    UsageFilter.IN_FOCUS -> app.inSessionTimeMillis >= 60_000L
                }
                val matchesQuery = trimmed.isEmpty() ||
                    app.appName.lowercase().contains(trimmed) ||
                    app.packageName.lowercase().contains(trimmed)
                matchesFilter && matchesQuery
            }
        }

        fun computeProductiveBalance(
            focusMinutes: Long,
            productiveAppMinutes: Long,
            distractingMinutes: Long
        ): ProductiveBalanceSummary {
            val safeFocus = focusMinutes.coerceAtLeast(0L)
            val safeProductiveApps = productiveAppMinutes.coerceAtLeast(0L)
            val safeDistracting = distractingMinutes.coerceAtLeast(0L)
            val combinedProductive = safeFocus + safeProductiveApps
            val totalTracked = (combinedProductive + safeDistracting).coerceAtLeast(1L)
            val ratio = (combinedProductive.toFloat() / totalTracked.toFloat()).coerceIn(0f, 1f)
            return ProductiveBalanceSummary(
                combinedProductiveMinutes = combinedProductive,
                focusMinutes = safeFocus,
                productiveAppMinutes = safeProductiveApps,
                distractingMinutes = safeDistracting,
                productiveRatio = ratio,
                productivePercent = (ratio * 100).toInt()
            )
        }
    }
}
