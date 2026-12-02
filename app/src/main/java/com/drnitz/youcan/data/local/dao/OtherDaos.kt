package com.drnitz.youcan.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.DistractingAppEntity
import com.drnitz.youcan.data.local.entity.StreakFreezeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyPlanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: DailyPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<DailyPlanEntity>)

    @Update
    suspend fun updatePlan(plan: DailyPlanEntity)

    @Delete
    suspend fun deletePlan(plan: DailyPlanEntity)

    @Query(
        """
        SELECT * FROM daily_plans
        WHERE dateEpochDay = :epochDay
        ORDER BY CASE WHEN startMinuteOfDay IS NULL THEN 1 ELSE 0 END ASC,
                 startMinuteOfDay ASC,
                 id ASC
        """
    )
    fun getPlansForDay(epochDay: Long): Flow<List<DailyPlanEntity>>

    @Query(
        """
        SELECT * FROM daily_plans
        WHERE dateEpochDay = :epochDay
        ORDER BY CASE WHEN startMinuteOfDay IS NULL THEN 1 ELSE 0 END ASC,
                 startMinuteOfDay ASC,
                 id ASC
        """
    )
    suspend fun getPlansForDaySync(epochDay: Long): List<DailyPlanEntity>

    @Query("SELECT DISTINCT dateEpochDay FROM daily_plans WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay")
    fun getScheduledDateEpochDays(fromEpochDay: Long, toEpochDay: Long): Flow<List<Long>>

    @Query("SELECT * FROM daily_plans WHERE dateEpochDay >= :fromEpochDay ORDER BY dateEpochDay ASC, id ASC")
    fun getAllUpcomingTasks(fromEpochDay: Long): Flow<List<DailyPlanEntity>>

    @Query("SELECT * FROM daily_plans ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getAllPlansSync(): List<DailyPlanEntity>

    @Query("SELECT * FROM daily_plans WHERE hasReminder = 1 AND isCompleted = 0")
    suspend fun getAllTasksWithReminderSync(): List<DailyPlanEntity>

    @Query("SELECT * FROM daily_plans WHERE id = :id LIMIT 1")
    suspend fun getPlanById(id: Long): DailyPlanEntity?

    @Query("SELECT * FROM daily_plans WHERE seriesKey = :seriesKey AND dateEpochDay = :epochDay LIMIT 1")
    suspend fun findBySeriesAndDateSync(seriesKey: String, epochDay: Long): DailyPlanEntity?
}

@Dao
interface DistractingAppDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(app: DistractingAppEntity)

    @Delete
    suspend fun delete(app: DistractingAppEntity)

    @Query("SELECT * FROM distracting_apps ORDER BY appName ASC")
    fun getAllApps(): Flow<List<DistractingAppEntity>>

    @Query("SELECT * FROM distracting_apps")
    suspend fun getAllAppsSync(): List<DistractingAppEntity>

    @Query("SELECT isDistracting FROM distracting_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun isDistracting(pkg: String): Boolean?

    @Query("SELECT isProductive FROM distracting_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun isProductive(pkg: String): Boolean?
}

@Dao
interface StreakFreezeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFreeze(freeze: StreakFreezeEntity)

    @Query("SELECT * FROM streak_freezes ORDER BY dateEpochDay DESC")
    fun getAllFreezes(): Flow<List<StreakFreezeEntity>>

    @Query("SELECT * FROM streak_freezes")
    suspend fun getAllFreezesSync(): List<StreakFreezeEntity>

    @Query("SELECT COUNT(*) FROM streak_freezes WHERE dateEpochDay = :epochDay")
    suspend fun isFrozen(epochDay: Long): Int
}

@Dao
interface BreakPassDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBreakPass(entry: BreakPassEntity): Long

    @Query(
        """
        UPDATE break_passes
        SET endedAtMillis = :endedAtMillis,
            actualSeconds = :actualSeconds,
            endedEarly = :endedEarly
        WHERE id = :id
        """
    )
    suspend fun finalizeBreakPass(id: Long, endedAtMillis: Long, actualSeconds: Int, endedEarly: Boolean)

    @Query("SELECT * FROM break_passes ORDER BY startedAtMillis DESC")
    fun getAllBreakPasses(): Flow<List<BreakPassEntity>>

    @Query("SELECT * FROM break_passes ORDER BY startedAtMillis DESC")
    suspend fun getAllBreakPassesSync(): List<BreakPassEntity>
}
