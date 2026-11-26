package com.drnitz.youcan.ui.countdowns

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.repository.CountdownRepository
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CountdownsViewModel(
    private val countdownRepo: CountdownRepository
) : ViewModel() {

    val countdowns: StateFlow<List<CountdownItem>> = countdownRepo.allCountdowns.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun addCountdown(
        title: String,
        targetEpochMillis: Long,
        subject: String,
        offsets: List<Int>,
        dailyTargetMinutes: Int = 0,
        phases: List<CountdownPhaseItem> = emptyList()
    ) {
        viewModelScope.launch {
            countdownRepo.addCountdown(
                title = title,
                targetEpochMillis = targetEpochMillis,
                subject = subject,
                offsets = offsets,
                dailyTargetMinutes = dailyTargetMinutes,
                phases = phases
            )
        }
    }

    fun updateCountdown(item: CountdownItem) {
        viewModelScope.launch {
            countdownRepo.updateCountdown(item)
        }
    }

    fun deleteCountdown(item: CountdownItem) {
        viewModelScope.launch {
            countdownRepo.deleteCountdown(item)
        }
    }

    fun toggleReminderOffset(item: CountdownItem, offsetMinutes: Int) {
        viewModelScope.launch {
            val currentOffsets = item.reminderOffsetsMinutes.toMutableList()
            if (currentOffsets.contains(offsetMinutes)) {
                currentOffsets.remove(offsetMinutes)
            } else {
                currentOffsets.add(offsetMinutes)
            }
            countdownRepo.updateCountdown(item.copy(reminderOffsetsMinutes = currentOffsets.sortedDescending()))
        }
    }
}
