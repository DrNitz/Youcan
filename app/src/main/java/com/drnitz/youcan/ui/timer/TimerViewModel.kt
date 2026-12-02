package com.drnitz.youcan.ui.timer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.service.timer.TimerStateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TimerViewModel(
    private val preferences: AppPreferences
) : ViewModel() {

    val snapshot: StateFlow<TimerSnapshot> = TimerStateManager.snapshot

    val userPreferences: StateFlow<UserPreferences> = preferences.userPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val _isDetailsRevealed = MutableStateFlow(false)
    val isDetailsRevealed: StateFlow<Boolean> = _isDetailsRevealed.asStateFlow()

    fun toggleDetailsRevealed() {
        _isDetailsRevealed.value = !_isDetailsRevealed.value
    }

    fun setDetailsRevealed(revealed: Boolean) {
        _isDetailsRevealed.value = revealed
    }

    fun startTimer(context: Context, subject: String = snapshot.value.subject, note: String = snapshot.value.note) {
        FocusTimerService.startTimer(context, subject, note)
    }

    fun pauseTimer(context: Context) {
        FocusTimerService.pauseTimer(context)
    }

    fun resumeTimer(context: Context) {
        FocusTimerService.resumeTimer(context)
    }

    fun stopTimer(context: Context) {
        FocusTimerService.stopTimer(context)
    }

    fun skipPhase(context: Context) {
        FocusTimerService.skipPhase(context)
    }

    fun setSubject(subject: String) {
        TimerStateManager.setSubject(subject)
    }

    fun setNote(note: String) {
        TimerStateManager.setNote(note)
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

    fun setQuoteCategory(category: QuoteCategory) {
        viewModelScope.launch {
            preferences.setQuoteCategory(category)
        }
    }

    fun setAppBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAppBlockerEnabled(enabled)
        }
    }

    fun updateFocusDuration(minutes: Int) {
        viewModelScope.launch {
            val current = userPreferences.value
            preferences.updateTimerDurations(
                focus = minutes,
                shortBreak = current.shortBreakMinutes,
                longBreak = current.longBreakMinutes,
                cycles = current.cyclesBeforeLongBreak
            )
        }
    }
}
