package com.focusforge.app.util

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Resolves personalized hooks and optional user-customizable messages for
 * full-screen reminders, app/site block pop-ups, and session completions.
 */
object ReminderMessageFormatter {
    private const val PREFS_NAME = "koorvaal_message_prefs"
    private const val KEY_REMINDER_TEMPLATE = "reminder_template"
    private const val KEY_COMPLETION_TEMPLATE = "completion_template"
    private const val KEY_APP_BLOCK_TEMPLATE = "app_block_template"

    const val DEFAULT_REMINDER_TEMPLATE = "{name}, protect your {streak}-day streak — time for {task}"
    const val DEFAULT_COMPLETION_TEMPLATE = "{name}, great work on {task}! {streak}-day streak protected."

    /**
     * Returns only a user-entered custom reminder message (empty string if using the smart default).
     */
    fun getCustomReminderOverride(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_REMINDER_TEMPLATE, "")?.trim().orEmpty()
        return if (saved == DEFAULT_REMINDER_TEMPLATE) "" else saved
    }

    fun getReminderTemplate(context: Context): String {
        val custom = getCustomReminderOverride(context)
        return custom.ifBlank { DEFAULT_REMINDER_TEMPLATE }
    }

    fun setReminderTemplate(context: Context, template: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REMINDER_TEMPLATE, template.trim())
            .apply()
    }

    fun getCompletionTemplate(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_COMPLETION_TEMPLATE, "")?.trim().orEmpty()
        return if (saved.isBlank() || saved == DEFAULT_COMPLETION_TEMPLATE) "" else saved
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
        val safeName = userName.trim().ifBlank { "Friend" }
        val safeTask = taskOrBlock.trim().ifBlank { "your focus block" }
        val safeActivity = activity.trim().ifBlank { safeTask }
        if (template == DEFAULT_REMINDER_TEMPLATE) {
            return if (streakDays > 0) {
                "$safeName, your $streakDays-day streak is on the line — time for $safeTask."
            } else {
                "$safeName, show up for $safeTask now — start day 1 of your streak."
            }
        }
        return template
            .replace("{name}", safeName, ignoreCase = true)
            .replace("{task}", safeTask, ignoreCase = true)
            .replace("{activity}", safeActivity, ignoreCase = true)
            .replace("{streak}", streakDays.coerceAtLeast(0).toString(), ignoreCase = true)
    }

    fun getCustomAppBlockOverride(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_APP_BLOCK_TEMPLATE, "")?.trim().orEmpty()
    }

    fun setAppBlockTemplate(context: Context, template: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_BLOCK_TEMPLATE, template.trim())
            .apply()
    }

    fun formatAppBlockHook(
        context: Context,
        activeWork: String,
        blockedTarget: String
    ): String {
        val safeName = getSavedUserName(context).ifBlank { "Friend" }
        val streak = getSavedStreakDays(context)
        val workLabel = activeWork.trim()
        val custom = getCustomAppBlockOverride(context)
        if (custom.isNotBlank()) {
            return format(custom, safeName, workLabel.ifBlank { blockedTarget }, blockedTarget, streak)
        }
        return when {
            workLabel.isNotBlank() && streak > 0 ->
                "$safeName, stay locked in on $workLabel. Don't trade your $streak-day streak for $blockedTarget."
            workLabel.isNotBlank() ->
                "$safeName, $blockedTarget is paused while you focus on $workLabel."
            streak > 0 ->
                "$safeName, protect your $streak-day streak — $blockedTarget is paused right now."
            else ->
                "$safeName, stay intentional — $blockedTarget is paused by your Shield rules."
        }
    }

    fun formatCompletionHook(context: Context, subject: String): String {
        val custom = getCompletionTemplate(context)
        val safeName = getSavedUserName(context).ifBlank { "Friend" }
        val streak = getSavedStreakDays(context)
        val safeSubject = subject.trim().ifBlank { "your session" }
        if (custom.isNotBlank()) {
            return format(custom, safeName, safeSubject, safeSubject, streak)
        }
        return if (streak > 0) {
            "Well done, $safeName! $safeSubject finished — $streak-day streak protected."
        } else {
            "Well done, $safeName! You showed up and finished $safeSubject."
        }
    }

    fun getSavedUserName(context: Context): String {
        val userPrefs = context.getSharedPreferences("focusforge_user_prefs", Context.MODE_PRIVATE)
        val primary = userPrefs.getString("key_user_name", "")?.trim().orEmpty()
        if (primary.isNotBlank()) return primary
        val legacyPrefs = context.getSharedPreferences("focusforge_prefs", Context.MODE_PRIVATE)
        return legacyPrefs.getString("user_name", "")?.trim().orEmpty()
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

    /**
     * Highlights the user's name in bold + vibrant accent color for natural, personal cues.
     */
    fun styleWithUserName(
        context: Context,
        message: String,
        highlightColor: Color
    ): AnnotatedString {
        val name = getSavedUserName(context).ifBlank { "Friend" }
        val idx = message.indexOf(name, ignoreCase = true)
        if (idx < 0) return AnnotatedString(message)
        return buildAnnotatedString {
            append(message.substring(0, idx))
            withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.ExtraBold)) {
                append(message.substring(idx, idx + name.length))
            }
            append(message.substring(idx + name.length))
        }
    }
}
