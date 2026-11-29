package com.focusforge.app.data.repository

import com.focusforge.app.data.local.dao.TimeBlockDao
import com.focusforge.app.data.local.entity.TimeBlockEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface TimeBlockRepository {
    fun getAllBlocks(): Flow<List<TimeBlockEntity>>
    fun getEnabledBlocks(): Flow<List<TimeBlockEntity>>
    suspend fun getEnabledBlocksSync(): List<TimeBlockEntity>
    suspend fun getBlockById(id: Long): TimeBlockEntity?
    suspend fun saveBlock(block: TimeBlockEntity): Long
    suspend fun deleteBlock(id: Long)
}

@Singleton
class TimeBlockRepositoryImpl @Inject constructor(
    private val timeBlockDao: TimeBlockDao
) : TimeBlockRepository {

    override fun getAllBlocks(): Flow<List<TimeBlockEntity>> = timeBlockDao.getAllBlocks()

    override fun getEnabledBlocks(): Flow<List<TimeBlockEntity>> = timeBlockDao.getEnabledBlocks()

    override suspend fun getEnabledBlocksSync(): List<TimeBlockEntity> =
        timeBlockDao.getEnabledBlocksSync()

    override suspend fun getBlockById(id: Long): TimeBlockEntity? =
        timeBlockDao.getBlockById(id)

    override suspend fun saveBlock(block: TimeBlockEntity): Long {
        return if (block.id == 0L) {
            timeBlockDao.insertBlock(block)
        } else {
            timeBlockDao.updateBlock(block)
            block.id
        }
    }

    override suspend fun deleteBlock(id: Long) {
        timeBlockDao.deleteBlockById(id)
    }
}
