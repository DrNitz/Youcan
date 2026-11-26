package com.drnitz.youcan.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_quotes")
data class FavoriteQuoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val quoteText: String,
    val author: String,
    val category: String = "GENERAL",
    val favoritedAt: Long = System.currentTimeMillis()
)
