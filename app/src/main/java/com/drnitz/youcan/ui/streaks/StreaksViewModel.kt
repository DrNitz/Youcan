package com.drnitz.youcan.ui.streaks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StreakInsightsSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StreaksViewModel(
    private val streakRepo: StreakRepository,
    private val sessionRepo: SessionRepository,
    preferences: AppPreferences
) : ViewModel() {

    val streakData: StateFlow<StreakData> = preferences.userPreferencesFlow
        .flatMapLatest { prefs ->
            streakRepo.observeStreakData(prefs.dailyStudyGoalMinutes)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StreakData()
        )

    val sessions: StateFlow<List<FocusSessionEntity>> = sessionRepo.allSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val insights: StateFlow<StreakInsightsSnapshot> = combine(
        sessions,
        streakData,
        streakRepo.allFreezes
    ) { allSessions, streak, freezes ->
        StreakRepository.computeStreakInsights(
            sessions = allSessions,
            streakData = streak,
            freezes = freezes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StreakInsightsSnapshot()
    )

    fun freezeStreak(date: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            streakRepo.applyStreakFreeze(date)
        }
    }

    fun logManualSession(subject: String, minutes: Int, note: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            sessionRepo.logSession(
                startTime = now - (minutes * 60 * 1000L),
                endTime = now,
                durationSeconds = minutes * 60,
                subject = subject,
                note = note,
                isCompleted = true,
                isManual = true
            )
        }
    }

    fun deleteSession(session: FocusSessionEntity) {
        viewModelScope.launch {
            sessionRepo.deleteSession(session)
        }
    }
}
