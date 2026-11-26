package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_mantras")
data class UserMantraEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)
