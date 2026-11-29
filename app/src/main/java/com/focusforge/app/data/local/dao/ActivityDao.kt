package com.focusforge.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityGoalHistoryEntity
import com.focusforge.app.data.local.entity.ActivityLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities WHERE deleted = 0 AND archived = 0 ORDER BY createdAt ASC")
    fun getActiveActivities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: ActivityEntity): Long

    @Update
    suspend fun updateActivity(activity: ActivityEntity)

    @Query("SELECT * FROM activity_logs WHERE deleted = 0 AND date >= :startDate AND date <= :endDate ORDER BY createdAt DESC")
    fun getLogsInDateRange(startDate: String, endDate: String): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE deleted = 0 ORDER BY createdAt DESC")
    fun getAllLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE activityId = :activityId AND blockRunId = :blockRunId AND deleted = 0 LIMIT 1")
    suspend fun getLogForBlockRun(activityId: Long, blockRunId: Long): ActivityLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Query("SELECT * FROM activity_goal_history WHERE deleted = 0 AND weekStart = :weekStart")
    fun getGoalHistoryForWeek(weekStart: String): Flow<List<ActivityGoalHistoryEntity>>

    @Query("SELECT * FROM activity_goal_history WHERE activityId = :activityId AND weekStart = :weekStart AND deleted = 0 LIMIT 1")
    suspend fun getGoalHistory(activityId: Long, weekStart: String): ActivityGoalHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalHistory(history: ActivityGoalHistoryEntity): Long
}
