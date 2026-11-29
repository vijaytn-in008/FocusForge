package com.focusforge.app.scheduling

import android.content.Context

/**
 * Persists per-date skip overrides (`yyyy-MM-dd`) for recurring [TimeBlockEntity] items
 * so users can intentionally skip a single day (e.g., family function or commitment)
 * without disabling or altering their recurring schedule.
 */
object SkippedBlockStorage {
    private const val PREFS_NAME = "focusforge_skipped_blocks"

    fun isDaySkipped(context: Context, dateKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet("skip_whole_days", emptySet()) ?: emptySet()
        return dateKey in set
    }

    fun toggleSkipWholeDay(context: Context, dateKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet("skip_whole_days", emptySet()) ?: emptySet()).toMutableSet()
        val nowSkipped = if (dateKey in current) {
            current.remove(dateKey)
            false
        } else {
            current.add(dateKey)
            true
        }
        prefs.edit().putStringSet("skip_whole_days", current).apply()
        return nowSkipped
    }

    fun isSkippedOnDate(context: Context, blockId: Long, dateKey: String): Boolean {
        if (blockId <= 0L) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet("skip_$blockId", emptySet()) ?: emptySet()
        return dateKey in set
    }

    fun toggleSkipForDate(context: Context, blockId: Long, dateKey: String): Boolean {
        if (blockId <= 0L) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet("skip_$blockId", emptySet()) ?: emptySet()).toMutableSet()
        val nowSkipped = if (dateKey in current) {
            current.remove(dateKey)
            false
        } else {
            current.add(dateKey)
            true
        }
        prefs.edit().putStringSet("skip_$blockId", current).apply()
        return nowSkipped
    }
}
