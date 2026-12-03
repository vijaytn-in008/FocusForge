package com.focusforge.app.scheduling

import android.content.Context

data class SkipRecord(
    val blockId: Long,
    val dateKey: String,
    val reason: String,
    val timestamp: Long
)

/**
 * Persists per-date skip overrides (`yyyy-MM-dd`) with mandatory valid reasons,
 * plus explicit block-start confirmations so KoorVaal never merely assumes a block started.
 */
object SkippedBlockStorage {
    private const val PREFS_NAME = "focusforge_skipped_blocks"
    private const val KEY_SKIP_REASONS = "skip_reasons_json"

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

    fun setSkipWithReason(context: Context, blockId: Long, dateKey: String, reason: String) {
        if (blockId <= 0L || reason.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet("skip_$blockId", emptySet()) ?: emptySet()).toMutableSet()
        current.add(dateKey)

        val arr = try {
            org.json.JSONArray(prefs.getString(KEY_SKIP_REASONS, "[]") ?: "[]")
        } catch (_: Exception) {
            org.json.JSONArray()
        }
        val filtered = org.json.JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optLong("blockId") == blockId && obj.optString("dateKey") == dateKey) continue
            filtered.put(obj)
        }
        filtered.put(
            org.json.JSONObject().apply {
                put("blockId", blockId)
                put("dateKey", dateKey)
                put("reason", reason.trim())
                put("timestamp", System.currentTimeMillis())
            }
        )
        prefs.edit()
            .putStringSet("skip_$blockId", current)
            .putString(KEY_SKIP_REASONS, filtered.toString())
            .apply()
    }

    fun clearSkipForDate(context: Context, blockId: Long, dateKey: String) {
        if (blockId <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet("skip_$blockId", emptySet()) ?: emptySet()).toMutableSet()
        current.remove(dateKey)
        prefs.edit().putStringSet("skip_$blockId", current).apply()
    }

    fun toggleSkipForDate(context: Context, blockId: Long, dateKey: String): Boolean {
        return if (isSkippedOnDate(context, blockId, dateKey)) {
            clearSkipForDate(context, blockId, dateKey)
            false
        } else {
            setSkipWithReason(context, blockId, dateKey, "Planned commitment")
            true
        }
    }

    fun getSkipReason(context: Context, blockId: Long, dateKey: String): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = try {
            org.json.JSONArray(prefs.getString(KEY_SKIP_REASONS, "[]") ?: "[]")
        } catch (_: Exception) {
            null
        }
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optLong("blockId") == blockId && obj.optString("dateKey") == dateKey) {
                    return obj.optString("reason").takeIf { it.isNotBlank() }
                }
            }
        }
        return if (isSkippedOnDate(context, blockId, dateKey)) "Skipped" else null
    }

    fun getRecentSkipRecords(context: Context, daysBack: Int = 7): List<SkipRecord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cutoff = System.currentTimeMillis() - daysBack * 24L * 60L * 60L * 1000L
        val arr = try {
            org.json.JSONArray(prefs.getString(KEY_SKIP_REASONS, "[]") ?: "[]")
        } catch (_: Exception) {
            return emptyList()
        }
        val out = mutableListOf<SkipRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ts = obj.optLong("timestamp", 0L)
            if (ts >= cutoff) {
                out.add(
                    SkipRecord(
                        blockId = obj.optLong("blockId"),
                        dateKey = obj.optString("dateKey"),
                        reason = obj.optString("reason"),
                        timestamp = ts
                    )
                )
            }
        }
        return out.sortedByDescending { it.timestamp }
    }

    fun recordBlockStarted(context: Context, blockId: Long, dateKey: String) {
        if (blockId <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet("started_$blockId", emptySet()) ?: emptySet()).toMutableSet()
        current.add(dateKey)
        prefs.edit().putStringSet("started_$blockId", current).apply()
    }

    fun isBlockStartedOnDate(context: Context, blockId: Long, dateKey: String): Boolean {
        if (blockId <= 0L) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet("started_$blockId", emptySet()) ?: emptySet()
        return dateKey in set
    }
}
