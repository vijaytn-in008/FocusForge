package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class TaskStatus {
    OPEN,
    DONE,
    IN_PROGRESS,
    BLOCKED,
    DROPPED
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val dueDate: String? = null,          // yyyy-MM-dd or null (Inbox)
    val scheduledBlockId: Long? = null,
    val scheduledDate: String? = null,    // yyyy-MM-dd
    val activityId: Long? = null,
    val status: String = TaskStatus.OPEN.name,
    val reminderAtMillis: Long? = null,
    val doneAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    val focusType: String = "DEEP_WORK",
    val activityIdsCsv: String = "",
    val blockedAppsCsv: String = "",
    val nextSteps: String = ""
)

@Entity(tableName = "task_updates")
data class TaskUpdateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val taskId: Long,
    val progressNote: String? = null,
    val status: String,
    val nextAction: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    val focusType: String = "DEEP_WORK",
    val activityIdsCsv: String = "",
    val blockedAppsCsv: String = "",
    val nextSteps: String = ""
)
