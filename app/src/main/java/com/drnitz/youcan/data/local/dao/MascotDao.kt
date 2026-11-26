package com.drnitz.youcan.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drnitz.youcan.data.local.entity.MascotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MascotDao {

    @Query("SELECT * FROM mascots ORDER BY isPrebuilt DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<MascotEntity>>

    @Query("SELECT * FROM mascots ORDER BY isPrebuilt DESC, createdAtMillis DESC")
    suspend fun getAllSync(): List<MascotEntity>

    @Query("SELECT * FROM mascots WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<MascotEntity?>

    @Query("SELECT * FROM mascots WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: Long): MascotEntity?

    @Query("SELECT * FROM mascots WHERE isPrebuilt = 1 LIMIT 1")
    suspend fun getPrebuiltSync(): MascotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MascotEntity): Long

    @Update
    suspend fun update(entity: MascotEntity)

    @Delete
    suspend fun delete(entity: MascotEntity)
}
