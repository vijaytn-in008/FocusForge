package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class BlockAttendance {
    UNANSWERED,
    ATTENDED,
    PARTLY,
    NOT_ATTENDED
}

@Entity(tableName = "block_runs")
data class BlockRunEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val blockId: Long,
    val date: String, // yyyy-MM-dd
    val startedAt: Long,
    val endedAt: Long? = null,
    val attendance: String = BlockAttendance.UNANSWERED.name,
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false
)
