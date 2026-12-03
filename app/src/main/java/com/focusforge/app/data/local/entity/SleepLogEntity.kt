package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "sleep_logs")
data class SleepLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val blockRunId: Long? = null,
    val date: String, // yyyy-MM-dd (wake-up date)
    val completedAsScheduled: Boolean,
    val asleepTimeMillis: Long,
    val awakeTimeMillis: Long,
    val sleepMinutes: Int,
    val qualityRating: Int = 4,
    val qualityNote: String = "",
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false
)
