package com.drnitz.youcan.ui.blocker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.BlockedAppItem
import com.drnitz.youcan.domain.model.DistractionPreset
import com.drnitz.youcan.service.blocker.AppBlockerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppBlockerViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences: AppPreferences = (application as YoucanApplication).preferences
    private val database: YoucanDatabase = YoucanDatabase.getInstance(application)
    private val usageRepository: UsageRepository = UsageRepository(
        application,
        database.distractingAppDao(),
        SessionRepository(database.sessionDao())
    )

    val userPreferences: StateFlow<UserPreferences> = preferences.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isServiceRunning: StateFlow<Boolean> = AppBlockerService.isServiceRunning

    private val _rawInstalledApps = MutableStateFlow<List<BlockedAppItem>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val filteredApps: StateFlow<List<BlockedAppItem>> = combine(_rawInstalledApps, _searchQuery) { apps, query ->
        if (query.isBlank()) {
            apps
        } else {
            val q = query.trim().lowercase()
            apps.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadApps()
    }

    fun loadApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            val apps = usageRepository.getInstalledLaunchableApps()
            _rawInstalledApps.value = apps
            _isLoading.value = false
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setAppBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAppBlockerEnabled(enabled)
            val context = getApplication<Application>()
            if (enabled) {
                if (PermissionHelper.hasOverlayPermission(context) && PermissionHelper.hasUsageStatsPermission(context)) {
                    AppBlockerService.start(context)
                }
            } else {
                AppBlockerService.stop(context)
            }
        }
    }

    fun setBlockDuringFocusOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBlockDuringFocusOnly(enabled)
            val context = getApplication<Application>()
            if (!enabled && userPreferences.value.appBlockerEnabled) {
                if (PermissionHelper.hasOverlayPermission(context) && PermissionHelper.hasUsageStatsPermission(context)) {
                    AppBlockerService.start(context)
                }
            }
        }
    }

    fun setEmergencyPassEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEmergencyPassEnabled(enabled)
        }
    }

    fun setEmergencyPassMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.setEmergencyPassMinutes(minutes)
        }
    }

    fun setFloatingBreakTimerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFloatingBreakTimerEnabled(enabled)
        }
    }

    fun setShowQuoteOnBlock(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowQuoteOnBlock(enabled)
        }
    }

    fun toggleAppBlocked(item: BlockedAppItem, isBlocked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            usageRepository.setDistracting(item.packageName, item.appName, isBlocked)
            _rawInstalledApps.value = _rawInstalledApps.value.map {
                if (it.packageName == item.packageName) it.copy(isBlocked = isBlocked) else it
            }
        }
    }

    fun applyPreset(preset: DistractionPreset, enable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            usageRepository.applyDistractionPreset(preset, enable)
            loadApps()
        }
    }
}
