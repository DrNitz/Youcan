package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "exam_countdowns")
data class ExamCountdownEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val targetEpochMillis: Long,
    val subject: String = "",
    val reminderOffsetsMinutes: String = "1440,60",
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val dailyTargetMinutes: Int = 0,
    val startEpochMillis: Long = createdAtEpochMillis
)

@Entity(
    tableName = "countdown_phases",
    foreignKeys = [
        ForeignKey(
            entity = ExamCountdownEntity::class,
            parentColumns = ["id"],
            childColumns = ["countdownId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["countdownId"])]
)
data class CountdownPhaseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val countdownId: Long,
    val orderIndex: Int,
    val title: String,
    val durationDays: Int,
    val colorHex: Long = 0xFF7EB09B
)

@Entity(
    tableName = "countdown_daily_stars",
    foreignKeys = [
        ForeignKey(
            entity = ExamCountdownEntity::class,
            parentColumns = ["id"],
            childColumns = ["countdownId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["countdownId", "dateEpochDay"], unique = true)]
)
data class CountdownDailyStarEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val countdownId: Long,
    val dateEpochDay: Long,
    val focusedMinutes: Int,
    val targetMinutes: Int,
    val phaseTitle: String = "",
    val earnedStar: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
