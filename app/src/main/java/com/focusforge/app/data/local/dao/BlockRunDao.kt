package com.focusforge.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusforge.app.data.local.entity.BlockRunEntity
import com.focusforge.app.data.local.entity.SleepLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockRunDao {
    @Query("SELECT * FROM block_runs WHERE deleted = 0 ORDER BY startedAt DESC")
    fun getAllRuns(): Flow<List<BlockRunEntity>>

    @Query("SELECT * FROM block_runs WHERE deleted = 0 AND date >= :startDate AND date <= :endDate ORDER BY startedAt DESC")
    fun getRunsInDateRange(startDate: String, endDate: String): Flow<List<BlockRunEntity>>

    @Query("SELECT * FROM block_runs WHERE blockId = :blockId AND date = :date AND deleted = 0 LIMIT 1")
    suspend fun getRunForBlockOnDate(blockId: Long, date: String): BlockRunEntity?

    @Query("SELECT * FROM block_runs WHERE id = :id LIMIT 1")
    suspend fun getRunById(id: Long): BlockRunEntity?

    @Query("SELECT * FROM block_runs WHERE deleted = 0 AND attendance = 'UNANSWERED' AND endedAt IS NOT NULL ORDER BY endedAt DESC LIMIT 1")
    fun observeLatestPendingAttendanceRun(): Flow<BlockRunEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: BlockRunEntity): Long

    @Update
    suspend fun updateRun(run: BlockRunEntity)

    @Query("UPDATE block_runs SET attendance = :attendance, updatedAt = :now WHERE id = :runId")
    suspend fun updateAttendance(runId: Long, attendance: String, now: Long = System.currentTimeMillis())

    // Sleep Logs
    @Query("SELECT * FROM sleep_logs WHERE deleted = 0 ORDER BY awakeTimeMillis DESC")
    fun getAllSleepLogs(): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs WHERE deleted = 0 AND date >= :startDate AND date <= :endDate ORDER BY awakeTimeMillis DESC")
    fun getSleepLogsInDateRange(startDate: String, endDate: String): Flow<List<SleepLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLog(log: SleepLogEntity): Long
}
