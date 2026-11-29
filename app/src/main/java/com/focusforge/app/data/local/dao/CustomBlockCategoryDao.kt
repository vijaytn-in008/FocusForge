package com.focusforge.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomBlockCategoryDao {
    @Query("SELECT * FROM custom_block_categories WHERE deleted = 0 ORDER BY id ASC")
    fun getAllCategories(): Flow<List<CustomBlockCategoryEntity>>

    @Query("SELECT * FROM custom_block_categories WHERE deleted = 0 ORDER BY id ASC")
    suspend fun getAllCategoriesSync(): List<CustomBlockCategoryEntity>

    @Query("SELECT * FROM custom_block_categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomBlockCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CustomBlockCategoryEntity): Long

    @Update
    suspend fun update(category: CustomBlockCategoryEntity)

    @Query("UPDATE custom_block_categories SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long = System.currentTimeMillis())
}
