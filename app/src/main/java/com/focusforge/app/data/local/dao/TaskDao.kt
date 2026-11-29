package com.focusforge.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TaskUpdateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deleted = 0 ORDER BY CASE WHEN status = 'OPEN' OR status = 'IN_PROGRESS' THEN 0 ELSE 1 END, dueDate ASC, createdAt DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND scheduledBlockId = :blockId")
    fun getTasksForBlock(blockId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteTask(id: Long, now: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskUpdate(update: TaskUpdateEntity): Long

    @Query("SELECT * FROM task_updates WHERE taskId = :taskId AND deleted = 0 ORDER BY createdAt DESC")
    fun getUpdatesForTask(taskId: Long): Flow<List<TaskUpdateEntity>>
}
