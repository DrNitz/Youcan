package com.drnitz.youcan.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.local.dao.BreakPassDao
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.domain.model.StreakData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    sessionRepo: SessionRepository,
    streakRepo: StreakRepository,
    preferences: AppPreferences,
    breakPassDao: BreakPassDao
) : ViewModel() {

    val sessions: StateFlow<List<FocusSessionEntity>> = sessionRepo.allSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val breakPasses: StateFlow<List<BreakPassEntity>> = breakPassDao.getAllBreakPasses().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val streakData: StateFlow<StreakData> = preferences.userPreferencesFlow
        .flatMapLatest { prefs ->
            streakRepo.observeStreakData(prefs.dailyStudyGoalMinutes)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StreakData()
        )
}
