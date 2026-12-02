package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "break_passes",
    indices = [Index(value = ["startedAtMillis"])]
)
data class BreakPassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val grantedSeconds: Int,
    val actualSeconds: Int,
    val endedEarly: Boolean = false
)
