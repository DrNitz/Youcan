package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mascots")
data class MascotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val relationshipId: String,
    val toneId: String,
    val customLine: String = "",
    val imagePath: String? = null,
    val thumbPath: String? = null,
    val isPrebuilt: Boolean = false,
    val stickerOutlineEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)
