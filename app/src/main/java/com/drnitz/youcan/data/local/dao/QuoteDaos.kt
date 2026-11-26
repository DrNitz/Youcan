package com.drnitz.youcan.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteQuoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteQuoteEntity): Long

    @Delete
    suspend fun deleteFavorite(favorite: FavoriteQuoteEntity)

    @Query("DELETE FROM favorite_quotes WHERE quoteText = :text AND author = :author")
    suspend fun deleteByTextAndAuthor(text: String, author: String)

    @Query("SELECT * FROM favorite_quotes ORDER BY favoritedAt DESC")
    fun getAllFavorites(): Flow<List<FavoriteQuoteEntity>>

    @Query("SELECT * FROM favorite_quotes ORDER BY favoritedAt DESC")
    suspend fun getAllFavoritesSync(): List<FavoriteQuoteEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_quotes WHERE quoteText = :text AND author = :author)")
    suspend fun isFavorited(text: String, author: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_quotes WHERE quoteText = :text AND author = :author)")
    fun isFavoritedFlow(text: String, author: String): Flow<Boolean>
}

@Dao
interface UserMantraDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMantra(mantra: UserMantraEntity): Long

    @Update
    suspend fun updateMantra(mantra: UserMantraEntity)

    @Delete
    suspend fun deleteMantra(mantra: UserMantraEntity)

    @Query("SELECT * FROM user_mantras ORDER BY createdAt DESC")
    fun getAllMantras(): Flow<List<UserMantraEntity>>

    @Query("SELECT * FROM user_mantras ORDER BY createdAt DESC")
    suspend fun getAllMantrasSync(): List<UserMantraEntity>

    @Query("SELECT * FROM user_mantras WHERE isActive = 1 ORDER BY createdAt DESC")
    fun getActiveMantras(): Flow<List<UserMantraEntity>>
}
