package com.drnitz.youcan.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.BackupRepository
import com.drnitz.youcan.data.repository.BackupStats
import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.WorkspacePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

class SettingsViewModel(
    private val preferences: AppPreferences,
    private val backupRepository: BackupRepository? = null
) : ViewModel() {

    val userPreferences: StateFlow<UserPreferences> = preferences.userPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val _backupStats = MutableStateFlow<BackupStats?>(null)
    val backupStats: StateFlow<BackupStats?> = _backupStats.asStateFlow()

    init {
        refreshBackupStats()
    }

    fun refreshBackupStats() {
        if (backupRepository == null) return
        viewModelScope.launch {
            try {
                _backupStats.value = backupRepository.getStats()
            } catch (_: Exception) {
            }
        }
    }

    fun exportBackup(outputStream: OutputStream, onResult: (Result<Int>) -> Unit) {
        if (backupRepository == null) {
            onResult(Result.failure(IllegalStateException("Backup repository not available")))
            return
        }
        viewModelScope.launch {
            val result = backupRepository.exportBackupJson(outputStream)
            refreshBackupStats()
            onResult(result)
        }
    }

    fun importBackup(inputStream: InputStream, onResult: (Result<Int>) -> Unit) {
        if (backupRepository == null) {
            onResult(Result.failure(IllegalStateException("Backup repository not available")))
            return
        }
        viewModelScope.launch {
            val result = backupRepository.importBackupJson(inputStream)
            refreshBackupStats()
            onResult(result)
        }
    }

    fun updateTimerDurations(focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) {
        viewModelScope.launch {
            preferences.updateTimerDurations(focus, shortBreak, longBreak, cycles)
        }
    }

    fun updateDailyGoal(goalMinutes: Int) {
        viewModelScope.launch {
            preferences.updateDailyGoal(goalMinutes)
        }
    }

    fun updateBackground(type: BackgroundType, customUri: String, blur: Float, dim: Float) {
        viewModelScope.launch {
            preferences.updateBackground(type, customUri, blur, dim)
        }
    }

    fun selectLiveWallpaper(presetId: String) {
        viewModelScope.launch {
            preferences.selectLiveWallpaper(presetId)
        }
    }

    fun updateAlerts(sound: Boolean, vibration: Boolean) {
        viewModelScope.launch {
            preferences.updateAlerts(sound, vibration)
        }
    }

    fun setFloatingDockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFloatingDockEnabled(enabled)
        }
    }

    fun setIslandPillEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setIslandPillEnabled(enabled)
        }
    }

    fun setAmoledMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAmoledMode(enabled)
        }
    }

    fun setFocusScreensaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFocusScreensaverEnabled(enabled)
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setReducedMotion(enabled)
        }
    }

    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch {
            preferences.setClockStyle(style)
        }
    }

    fun setPomodoroTheme(theme: PomodoroTheme) {
        viewModelScope.launch {
            preferences.setPomodoroTheme(theme)
        }
    }

    fun setThemeStyle(style: ThemeStyle) {
        viewModelScope.launch {
            preferences.setThemeStyle(style)
        }
    }

    fun setQuoteCategory(category: QuoteCategory) {
        viewModelScope.launch {
            preferences.setQuoteCategory(category)
        }
    }

    fun setDarkMode(mode: String) {
        viewModelScope.launch {
            preferences.setDarkMode(mode)
        }
    }

    fun setDarkMode(isDark: Boolean) {
        viewModelScope.launch {
            preferences.setDarkMode(isDark)
        }
    }

    fun setNeuralAsrEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNeuralAsrEnabled(enabled)
        }
    }

    fun setShowMascotOnTimer(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowMascotOnTimer(enabled)
        }
    }

    fun setShowMascotOnBlocker(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowMascotOnBlocker(enabled)
        }
    }

    fun setShowMascotInNotifications(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowMascotInNotifications(enabled)
        }
    }

    fun applyWorkspacePreset(preset: WorkspacePreset) {
        viewModelScope.launch {
            preferences.applyWorkspacePreset(preset)
        }
    }

    fun setFeatureModuleOrder(order: List<AppFeatureModule>) {
        viewModelScope.launch {
            preferences.setFeatureModuleOrder(order)
        }
    }

    fun setFeatureModuleEnabled(module: AppFeatureModule, enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFeatureModuleEnabled(module, enabled)
        }
    }
}
