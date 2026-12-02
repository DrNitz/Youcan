package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_plans",
    indices = [Index(value = ["dateEpochDay"])]
)
data class DailyPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dateEpochDay: Long, // LocalDate.toEpochDay()
    val task: String,
    val isCompleted: Boolean = false,
    val targetMinutes: Int = 0,
    val estimatedMinutes: Int = 0,
    val priority: String = "MEDIUM",
    val subtasksJson: String = "[]",
    val hasReminder: Boolean = false,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val categoryLabel: String = "",
    val seriesKey: String = "",
    val movedToDateEpochDay: Long? = null,
    val movedFromDateEpochDay: Long? = null,
    val linkedReminderId: Long? = null
)
