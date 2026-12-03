package com.focusforge.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Recurring weekly calendar time block that drives FocusForge's central PolicyBridge.
 *
 * [daysOfWeek] stores comma-separated ISO-8601 day numbers ("1" = Monday .. "7" = Sunday).
 * [startMinuteOfDay] and [endMinuteOfDay] are minutes since midnight in [0..1439].
 * When [endMinuteOfDay] < [startMinuteOfDay], the block spans overnight into the next day.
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
    val createdAt: Long = System.currentTimeMillis(),
    // Phase 4.5 / v7 extensions (sync-ready)
    val activityId: Long? = null,
    val customCategoryId: Long? = null,
    val reminderMinuteOfDay: Int? = null,
    val uuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "",
    val deleted: Boolean = false,
    // Phase 4.6 / v8 extensions
    val specificDate: String? = null, // yyyy-MM-dd for temporary single-day blocks
    val focusType: String = "DEEP_WORK",
    val activityIdsCsv: String = "",
    val blockedAppsCsv: String = "",
    val focusIntervalMin: Int? = null,
    val breakIntervalMin: Int? = null,
    val reminderSoundMode: String = "DEFAULT", // DEFAULT | CUSTOM | VIBRATION
    val reminderSoundUri: String? = null,
    val location: String = ""
) {
    val isOvernight: Boolean
        get() = endMinuteOfDay < startMinuteOfDay

    val durationMinutes: Int
        get() = if (endMinuteOfDay > startMinuteOfDay) {
            endMinuteOfDay - startMinuteOfDay
        } else if (endMinuteOfDay < startMinuteOfDay) {
            (1440 - startMinuteOfDay) + endMinuteOfDay
        } else {
            1
        }
}
