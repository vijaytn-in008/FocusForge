package com.focusforge.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusforge.app.data.local.entity.TimeBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeBlockDao {

    @Query("SELECT * FROM time_blocks WHERE deleted = 0 ORDER BY startMinuteOfDay ASC, id ASC")
    fun getAllBlocks(): Flow<List<TimeBlockEntity>>

    @Query("SELECT * FROM time_blocks WHERE isEnabled = 1 AND deleted = 0 ORDER BY startMinuteOfDay ASC, id ASC")
    fun getEnabledBlocks(): Flow<List<TimeBlockEntity>>

    @Query("SELECT * FROM time_blocks WHERE isEnabled = 1 AND deleted = 0 ORDER BY startMinuteOfDay ASC, id ASC")
    suspend fun getEnabledBlocksSync(): List<TimeBlockEntity>

    @Query("SELECT * FROM time_blocks WHERE id = :id LIMIT 1")
    suspend fun getBlockById(id: Long): TimeBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: TimeBlockEntity): Long

    @Update
    suspend fun updateBlock(block: TimeBlockEntity)

    @Delete
    suspend fun deleteBlock(block: TimeBlockEntity)

    @Query("UPDATE time_blocks SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteBlockById(id: Long, now: Long = System.currentTimeMillis())
}
