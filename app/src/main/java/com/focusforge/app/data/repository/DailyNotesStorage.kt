package com.focusforge.app.data.repository

import android.content.Context
import com.focusforge.app.scheduling.ActivityProgressCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DailyNoteEntry(
    val id: String,
    val dateKey: String,
    val text: String,
    val createdAt: Long
)

object DailyNotesStorage {
    private const val PREFS = "koorvaal_daily_notes"
    private const val KEY_JSON = "notes_json"

    fun loadAll(context: Context): List<DailyNoteEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DailyNoteEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            dateKey = o.optString("dateKey", ""),
                            text = o.optString("text", ""),
                            createdAt = o.optLong("createdAt", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun loadForToday(context: Context): List<DailyNoteEntry> {
        val today = ActivityProgressCalculator.dateKey(System.currentTimeMillis())
        return loadAll(context).filter { it.dateKey == today }
    }

    fun addNote(context: Context, text: String, dateKey: String = ActivityProgressCalculator.dateKey(System.currentTimeMillis())): List<DailyNoteEntry> {
        val clean = text.trim()
        if (clean.isEmpty()) return loadForToday(context)
        val current = loadAll(context).toMutableList()
        current.add(
            0,
            DailyNoteEntry(
                id = UUID.randomUUID().toString(),
                dateKey = dateKey,
                text = clean,
                createdAt = System.currentTimeMillis()
            )
        )
        saveAll(context, current)
        return current.filter { it.dateKey == dateKey }
    }

    fun deleteNote(context: Context, noteId: String): List<DailyNoteEntry> {
        val today = ActivityProgressCalculator.dateKey(System.currentTimeMillis())
        val updated = loadAll(context).filterNot { it.id == noteId }
        saveAll(context, updated)
        return updated.filter { it.dateKey == today }
    }

    fun exportJsonArray(context: Context): JSONArray {
        return JSONArray().apply {
            loadAll(context).forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("dateKey", n.dateKey)
                    put("text", n.text)
                    put("createdAt", n.createdAt)
                })
            }
        }
    }

    fun importJsonArray(context: Context, arr: JSONArray?) {
        if (arr == null) return
        val existing = loadAll(context).associateBy { it.id }.toMutableMap()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val text = o.optString("text", "").trim()
            if (text.isNotEmpty()) {
                existing[id] = DailyNoteEntry(
                    id = id,
                    dateKey = o.optString("dateKey", ""),
                    text = text,
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }
        saveAll(context, existing.values.sortedByDescending { it.createdAt })
    }

    private fun saveAll(context: Context, list: List<DailyNoteEntry>) {
        val arr = JSONArray().apply {
            list.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("dateKey", n.dateKey)
                    put("text", n.text)
                    put("createdAt", n.createdAt)
                })
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, arr.toString())
            .apply()
    }
}
