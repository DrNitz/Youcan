package com.drnitz.youcan.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drnitz.youcan.data.local.entity.CountdownDailyStarEntity
import com.drnitz.youcan.data.local.entity.CountdownPhaseEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CountdownDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCountdown(countdown: ExamCountdownEntity): Long

    @Update
    suspend fun updateCountdown(countdown: ExamCountdownEntity)

    @Delete
    suspend fun deleteCountdown(countdown: ExamCountdownEntity)

    @Query("SELECT * FROM exam_countdowns ORDER BY targetEpochMillis ASC")
    fun getAllCountdowns(): Flow<List<ExamCountdownEntity>>

    @Query("SELECT * FROM exam_countdowns ORDER BY targetEpochMillis ASC")
    suspend fun getAllCountdownsSync(): List<ExamCountdownEntity>

    @Query("SELECT * FROM exam_countdowns WHERE targetEpochMillis >= :nowMillis ORDER BY targetEpochMillis ASC LIMIT 1")
    fun getNearestUpcomingCountdown(nowMillis: Long): Flow<ExamCountdownEntity?>

    @Query("SELECT * FROM exam_countdowns WHERE targetEpochMillis >= :nowMillis ORDER BY targetEpochMillis ASC LIMIT 1")
    suspend fun getNearestUpcomingCountdownSync(nowMillis: Long): ExamCountdownEntity?

    @Query("SELECT * FROM exam_countdowns WHERE targetEpochMillis >= :nowMillis ORDER BY targetEpochMillis ASC")
    suspend fun getAllUpcomingCountdownsSync(nowMillis: Long): List<ExamCountdownEntity>

    @Query("SELECT * FROM exam_countdowns WHERE id = :id LIMIT 1")
    suspend fun getCountdownById(id: Long): ExamCountdownEntity?

    // Phase breakdown queries
    @Query("SELECT * FROM countdown_phases ORDER BY countdownId ASC, orderIndex ASC")
    fun getAllPhases(): Flow<List<CountdownPhaseEntity>>

    @Query("SELECT * FROM countdown_phases ORDER BY countdownId ASC, orderIndex ASC")
    suspend fun getAllPhasesSync(): List<CountdownPhaseEntity>

    @Query("SELECT * FROM countdown_phases WHERE countdownId = :countdownId ORDER BY orderIndex ASC")
    suspend fun getPhasesForCountdownSync(countdownId: Long): List<CountdownPhaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhases(phases: List<CountdownPhaseEntity>)

    @Query("DELETE FROM countdown_phases WHERE countdownId = :countdownId")
    suspend fun deletePhasesForCountdown(countdownId: Long)

    // Persistent daily star history queries
    @Query("SELECT * FROM countdown_daily_stars ORDER BY dateEpochDay ASC")
    fun getAllDailyStars(): Flow<List<CountdownDailyStarEntity>>

    @Query("SELECT * FROM countdown_daily_stars ORDER BY dateEpochDay ASC")
    suspend fun getAllDailyStarsSync(): List<CountdownDailyStarEntity>

    @Query("SELECT * FROM countdown_daily_stars WHERE countdownId = :countdownId ORDER BY dateEpochDay ASC")
    suspend fun getDailyStarsForCountdownSync(countdownId: Long): List<CountdownDailyStarEntity>

    @Query("SELECT * FROM countdown_daily_stars WHERE countdownId = :countdownId AND dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun getDailyStarSync(countdownId: Long, dateEpochDay: Long): CountdownDailyStarEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyStar(star: CountdownDailyStarEntity)
}
