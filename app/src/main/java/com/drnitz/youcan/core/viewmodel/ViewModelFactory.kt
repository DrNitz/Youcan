package com.drnitz.youcan.core.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.data.repository.CountdownRepository
import com.drnitz.youcan.data.repository.PlanRepository
import com.drnitz.youcan.data.repository.QuoteRepository
import com.drnitz.youcan.data.repository.ReminderRepository
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.ui.analytics.AnalyticsViewModel
import com.drnitz.youcan.ui.blocker.AppBlockerViewModel
import com.drnitz.youcan.ui.countdowns.CountdownsViewModel
import com.drnitz.youcan.ui.home.HomeViewModel
import com.drnitz.youcan.ui.mascot.MascotViewModel
import com.drnitz.youcan.ui.settings.SettingsViewModel
import com.drnitz.youcan.ui.streaks.StreaksViewModel
import com.drnitz.youcan.ui.tasks.TasksViewModel
import com.drnitz.youcan.ui.timer.TimerViewModel
import com.drnitz.youcan.ui.usage.UsageViewModel

class YoucanViewModelFactory(
    context: Context
) : ViewModelProvider.Factory {

    private val app = context.applicationContext as YoucanApplication
    private val sessionRepo by lazy { SessionRepository(app.database.sessionDao()) }
    private val streakRepo by lazy { StreakRepository(app.database.sessionDao(), app.database.streakFreezeDao(), app) }
    private val countdownRepo by lazy { CountdownRepository(app, app.database.countdownDao(), app.database.sessionDao()) }
    private val reminderRepo by lazy { ReminderRepository(app, app.database.reminderDao(), app.database.dailyPlanDao()) }
    private val planRepo by lazy { PlanRepository(app, app.database.dailyPlanDao(), app.database.reminderDao()) }
    private val quoteRepo by lazy { QuoteRepository(app.database.favoriteQuoteDao(), app.database.userMantraDao()) }
    private val usageRepo by lazy { UsageRepository(app, app.database.distractingAppDao(), sessionRepo) }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(TimerViewModel::class.java) -> {
                TimerViewModel(app.preferences) as T
            }
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                HomeViewModel(countdownRepo, planRepo, quoteRepo, streakRepo, sessionRepo, app.preferences, reminderRepo) as T
            }
            modelClass.isAssignableFrom(StreaksViewModel::class.java) -> {
                StreaksViewModel(streakRepo, sessionRepo, app.preferences) as T
            }
            modelClass.isAssignableFrom(CountdownsViewModel::class.java) -> {
                CountdownsViewModel(countdownRepo) as T
            }
            modelClass.isAssignableFrom(TasksViewModel::class.java) -> {
                TasksViewModel(planRepo, reminderRepo) as T
            }
            modelClass.isAssignableFrom(UsageViewModel::class.java) -> {
                UsageViewModel(app, usageRepo) as T
            }
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> {
                AnalyticsViewModel(sessionRepo, streakRepo, app.preferences, app.database.breakPassDao()) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(app.preferences, app.backupRepository) as T
            }
            modelClass.isAssignableFrom(AppBlockerViewModel::class.java) -> {
                AppBlockerViewModel(app) as T
            }
            modelClass.isAssignableFrom(MascotViewModel::class.java) -> {
                MascotViewModel(app, app.mascotRepository, app.mascotModelManager, app.preferences) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
