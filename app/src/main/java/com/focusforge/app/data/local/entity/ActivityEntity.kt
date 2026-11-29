package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class ActivityGoalType {
    NONE,
    TIMES_PER_WEEK,
    MINUTES_PER_WEEK
}

enum class ActivityLogSource {
    EVENT_AUTO,
    QUICK_TAP,
    TIMER
}

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val goalType: String = ActivityGoalType.NONE.name,
    val goalValue: Int? = null,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    val focusType: String = "DEEP_WORK",
    val blockedAppsCsv: String = "",
    val nextSteps: String = ""
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val activityId: Long,
    val date: String, // yyyy-MM-dd
    val minutes: Int? = null,
    val source: String = ActivityLogSource.QUICK_TAP.name,
    val blockRunId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    val focusType: String = "DEEP_WORK",
    val blockedAppsCsv: String = "",
    val nextSteps: String = ""
)

@Entity(tableName = "activity_goal_history")
data class ActivityGoalHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val activityId: Long,
    val weekStart: String, // yyyy-MM-dd (Monday)
    val goalValue: Int,
    val nextGoalValue: Int? = null,
    val dismissedAt: Long? = null,
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    val focusType: String = "DEEP_WORK",
    val blockedAppsCsv: String = "",
    val nextSteps: String = ""
)
