package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Recurring weekly calendar time block that drives FocusForge's central PolicyBridge.
 *
 * [daysOfWeek] stores comma-separated ISO-8601 day numbers ("1" = Monday .. "7" = Sunday).
 * [startMinuteOfDay] and [endMinuteOfDay] are minutes since midnight in [0..1439],
 * with [endMinuteOfDay] > [startMinuteOfDay] (no overnight spans in v1).
 */
@Entity(tableName = "time_blocks")
data class TimeBlockEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val purpose: String = "",
    val tasks: String = "",
    val blockType: String,
    val daysOfWeek: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val overrideShieldProfile: String? = null,
    val overrideDnsDistraction: Boolean? = null,
    val overrideDnsAdultExtended: Boolean? = null,
    val overrideTimerAutoSuggest: Boolean? = null,
    val overrideDndEnabled: Boolean? = null,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
