package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "custom_block_categories")
data class CustomBlockCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val emoji: String = "📌",
    val colorHex: Long = 0xFF10B981L,
    val defaultShieldProfile: String = "RELAXED",
    val defaultDnsDistraction: Boolean = false,
    val defaultTimerAutoSuggest: Boolean = true,
    val defaultDndEnabled: Boolean = false,
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false
)
