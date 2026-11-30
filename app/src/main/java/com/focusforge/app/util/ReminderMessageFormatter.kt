package com.focusforge.app.util

import android.content.Context
import com.focusforge.app.scheduling.StreakCalculator

/**
 * Resolves user-customizable dynamic cue templates for reminders and session completions.
 * Supported placeholders: {name}, {task}, {activity}, {streak}.
 */
object ReminderMessageFormatter {
    private const val PREFS_NAME = "koorvaal_message_prefs"
    private const val KEY_REMINDER_TEMPLATE = "reminder_template"
    private const val KEY_COMPLETION_TEMPLATE = "completion_template"

    const val DEFAULT_REMINDER_TEMPLATE = "{name}, protect your {streak}-day streak — time for {task}"
    const val DEFAULT_COMPLETION_TEMPLATE = "{name}, great work on {task}! {streak}-day streak protected."

    fun getReminderTemplate(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_REMINDER_TEMPLATE, DEFAULT_REMINDER_TEMPLATE)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_REMINDER_TEMPLATE
    }

    fun setReminderTemplate(context: Context, template: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REMINDER_TEMPLATE, template.trim())
            .apply()
    }

    fun getCompletionTemplate(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_COMPLETION_TEMPLATE, DEFAULT_COMPLETION_TEMPLATE)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_COMPLETION_TEMPLATE
    }

    fun setCompletionTemplate(context: Context, template: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COMPLETION_TEMPLATE, template.trim())
            .apply()
    }

    fun format(
        template: String,
        userName: String,
        taskOrBlock: String,
        activity: String,
        streakDays: Int
    ): String {
        val safeName = userName.trim().ifBlank { "Scholar" }
        val safeTask = taskOrBlock.trim().ifBlank { "your focus block" }
        val safeActivity = activity.trim().ifBlank { safeTask }
        return template
            .replace("{name}", safeName, ignoreCase = true)
            .replace("{task}", safeTask, ignoreCase = true)
            .replace("{activity}", safeActivity, ignoreCase = true)
            .replace("{streak}", streakDays.coerceAtLeast(0).toString(), ignoreCase = true)
    }

    fun getSavedUserName(context: Context): String {
        val prefs = context.getSharedPreferences("focusforge_prefs", Context.MODE_PRIVATE)
        return prefs.getString("user_name", "")?.trim().orEmpty()
    }

    fun getSavedStreakDays(context: Context): Int {
        val prefs = context.getSharedPreferences("koorvaal_streak_cache", Context.MODE_PRIVATE)
        return prefs.getInt("current_streak_days", 0)
    }

    fun cacheStreakDays(context: Context, streakDays: Int) {
        context.getSharedPreferences("koorvaal_streak_cache", Context.MODE_PRIVATE)
            .edit()
            .putInt("current_streak_days", streakDays)
            .apply()
    }
}
