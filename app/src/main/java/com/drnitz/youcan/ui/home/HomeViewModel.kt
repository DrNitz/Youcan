package com.drnitz.youcan.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.repository.CountdownRepository
import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.data.repository.QuoteRepository
import com.drnitz.youcan.data.repository.ReminderRepository
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.domain.model.SubTask
import com.drnitz.youcan.domain.model.TaskItem
import com.drnitz.youcan.domain.model.TaskPriority
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val countdownRepo: CountdownRepository,
    private val planRepo: PlanRepository,
    private val quoteRepo: QuoteRepository,
    private val streakRepo: StreakRepository,
    private val sessionRepo: SessionRepository,
    private val appPreferences: AppPreferences,
    private val reminderRepo: ReminderRepository? = null
) : ViewModel() {

    val allReminders: StateFlow<List<StudyReminderItem>> = (reminderRepo?.allReminders ?: kotlinx.coroutines.flow.emptyFlow())
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val nearestCountdown: StateFlow<CountdownItem?> = countdownRepo.observeNearestCountdown().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val allCountdowns: StateFlow<List<CountdownItem>> = countdownRepo.allCountdowns.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val streakData: StateFlow<StreakData> = appPreferences.userPreferencesFlow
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

    val todayPlans: StateFlow<List<TaskItem>> = planRepo.getPlansForDay(LocalDate.now()).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedDate = kotlinx.coroutines.flow.MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate

    val selectedDatePlans: StateFlow<List<TaskItem>> = _selectedDate
        .flatMapLatest { date -> planRepo.getPlansForDay(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allUpcomingTasks: StateFlow<List<TaskItem>> = planRepo.getAllUpcomingTasks(LocalDate.now().minusDays(7)).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    val favoriteQuotes: StateFlow<List<FavoriteQuoteEntity>> = quoteRepo.getAllFavorites().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val userMantras: StateFlow<List<UserMantraEntity>> = quoteRepo.getAllMantras().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun togglePlan(plan: TaskItem) {
        viewModelScope.launch {
            planRepo.togglePlanCompletion(plan)
        }
    }

    fun deletePlan(plan: TaskItem) {
        viewModelScope.launch {
            planRepo.deletePlan(plan)
        }
    }

    fun addTask(
        task: String,
        date: LocalDate,
        targetMinutes: Int,
        hasReminder: Boolean,
        reminderHour: Int?,
        reminderMinute: Int?,
        priority: TaskPriority = TaskPriority.MEDIUM,
        estimatedMinutes: Int = targetMinutes,
        subtasks: List<SubTask> = emptyList(),
        startMinuteOfDay: Int? = null,
        endMinuteOfDay: Int? = null,
        categoryLabel: String = ""
    ) {
        viewModelScope.launch {
            planRepo.addTask(
                date = date,
                task = task,
                targetMinutes = targetMinutes,
                hasReminder = hasReminder,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                priority = priority,
                estimatedMinutes = estimatedMinutes,
                subtasks = subtasks,
                startMinuteOfDay = startMinuteOfDay,
                endMinuteOfDay = endMinuteOfDay,
                categoryLabel = categoryLabel
            )
        }
    }

    fun copyPlanToTomorrow() {
        viewModelScope.launch {
            planRepo.copyPlansToDate(LocalDate.now(), LocalDate.now().plusDays(1))
        }
    }

    fun toggleFavoriteQuote(text: String, author: String, category: String = "GENERAL") {
        viewModelScope.launch {
            quoteRepo.toggleFavorite(text, author, category)
        }
    }

    fun removeFavoriteQuote(entity: FavoriteQuoteEntity) {
        viewModelScope.launch {
            quoteRepo.removeFavorite(entity)
        }
    }

    fun addUserMantra(text: String) {
        viewModelScope.launch {
            quoteRepo.addMantra(text)
        }
    }

    fun deleteUserMantra(mantra: UserMantraEntity) {
        viewModelScope.launch {
            quoteRepo.deleteMantra(mantra)
        }
    }

    fun toggleUserMantra(mantra: UserMantraEntity) {
        viewModelScope.launch {
            quoteRepo.toggleMantra(mantra)
        }
    }

    fun setQuoteCategory(category: QuoteCategory) {
        viewModelScope.launch {
            appPreferences.setQuoteCategory(category)
        }
    }

    fun addCountdown(
        title: String,
        targetEpochMillis: Long,
        subject: String,
        offsets: List<Int> = emptyList(),
        dailyTargetMinutes: Int = 0,
        phases: List<com.drnitz.youcan.domain.model.CountdownPhaseItem> = emptyList()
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

    fun toggleReminder(id: Long) {
        viewModelScope.launch {
            reminderRepo?.toggleReminder(id)
        }
    }

    fun addReminder(title: String, hour: Int, minute: Int, daysOfWeek: List<Int>, oneOffDate: LocalDate? = null) {
        viewModelScope.launch {
            reminderRepo?.addReminder(title, hour, minute, daysOfWeek, oneOffDate)
        }
    }
}
