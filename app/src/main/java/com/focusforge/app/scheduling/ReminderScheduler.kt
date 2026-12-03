package com.focusforge.app.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.focusforge.app.ReminderPopupActivity
import com.focusforge.app.data.model.SessionType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules full-screen reminder pop-ups for Tasks, Events, and Activities.
 * Uses direct Activity PendingIntents (no notification trampoline) and respects
 * Android 12+ exact-alarm rules with graceful inexact fallback on API 33+.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleReminder(
        requestCode: Int,
        triggerAtMillis: Long,
        kind: String,
        title: String,
        subtitle: String,
        autoStartTimer: Boolean = false,
        durationMinutes: Int = 25,
        sessionType: SessionType = SessionType.DEEP,
        soundMode: String = "DEFAULT",
        soundUri: String? = null,
        notificationOnly: Boolean = false
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        persistPendingReminder(
            context = context,
            requestCode = requestCode,
            triggerAtMillis = triggerAtMillis,
            kind = kind,
            title = title,
            subtitle = subtitle,
            autoStartTimer = autoStartTimer,
            durationMinutes = durationMinutes,
            sessionType = sessionType.name,
            soundMode = soundMode,
            soundUri = soundUri,
            notificationOnly = notificationOnly
        )
        scheduleAlarm(
            context = context,
            requestCode = requestCode,
            triggerAtMillis = triggerAtMillis,
            kind = kind,
            title = title,
            subtitle = subtitle,
            autoStartTimer = autoStartTimer,
            durationMinutes = durationMinutes,
            sessionType = sessionType,
            soundMode = soundMode,
            soundUri = soundUri,
            notificationOnly = notificationOnly
        )
    }

    companion object {
        private const val PREFS_NAME = "koorvaal_pending_reminders"
        private const val KEY_JSON = "pending_json"

        fun scheduleAlarm(
            context: Context,
            requestCode: Int,
            triggerAtMillis: Long,
            kind: String,
            title: String,
            subtitle: String,
            autoStartTimer: Boolean,
            durationMinutes: Int,
            sessionType: SessionType,
            soundMode: String,
            soundUri: String?,
            notificationOnly: Boolean
        ) {
            if (triggerAtMillis <= System.currentTimeMillis()) return
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val targetClass = if (notificationOnly) {
                ReminderNotificationReceiver::class.java
            } else {
                ReminderAlarmReceiver::class.java
            }
            val intent = Intent(context, targetClass).apply {
                putExtra(ReminderPopupActivity.EXTRA_KIND, kind)
                putExtra(ReminderPopupActivity.EXTRA_TITLE, title)
                putExtra(ReminderPopupActivity.EXTRA_SUBTITLE, subtitle)
                putExtra(ReminderPopupActivity.EXTRA_AUTO_START_TIMER, autoStartTimer)
                putExtra(ReminderPopupActivity.EXTRA_DURATION_MINUTES, durationMinutes.coerceAtLeast(1))
                putExtra(ReminderPopupActivity.EXTRA_SESSION_TYPE, sessionType.name)
                putExtra(ReminderPopupActivity.EXTRA_SOUND_MODE, soundMode)
                putExtra(ReminderPopupActivity.EXTRA_SOUND_URI, soundUri)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (!notificationOnly) {
                    val showIntent = Intent(context, ReminderPopupActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtras(intent)
                    }
                    val showPi = PendingIntent.getActivity(
                        context,
                        requestCode + 50000,
                        showIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showPi), pi)
                } else {
                    when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                        }
                        Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 && am.canScheduleExactAlarms() -> {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                        }
                        else -> {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                        }
                    }
                }
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }

        fun persistPendingReminder(
            context: Context,
            requestCode: Int,
            triggerAtMillis: Long,
            kind: String,
            title: String,
            subtitle: String,
            autoStartTimer: Boolean,
            durationMinutes: Int,
            sessionType: String,
            soundMode: String,
            soundUri: String?,
            notificationOnly: Boolean
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val arr = try {
                org.json.JSONArray(prefs.getString(KEY_JSON, "[]") ?: "[]")
            } catch (_: Exception) {
                org.json.JSONArray()
            }
            val filtered = org.json.JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optInt("requestCode") != requestCode && obj.optLong("triggerAtMillis") > now) {
                    filtered.put(obj)
                }
            }
            filtered.put(
                org.json.JSONObject().apply {
                    put("requestCode", requestCode)
                    put("triggerAtMillis", triggerAtMillis)
                    put("kind", kind)
                    put("title", title)
                    put("subtitle", subtitle)
                    put("autoStartTimer", autoStartTimer)
                    put("durationMinutes", durationMinutes)
                    put("sessionType", sessionType)
                    put("soundMode", soundMode)
                    put("soundUri", soundUri ?: "")
                    put("notificationOnly", notificationOnly)
                }
            )
            prefs.edit().putString(KEY_JSON, filtered.toString()).apply()
        }

        fun rescheduleAllPendingAfterBoot(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val arr = try {
                org.json.JSONArray(prefs.getString(KEY_JSON, "[]") ?: "[]")
            } catch (_: Exception) {
                org.json.JSONArray()
            }
            val kept = org.json.JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val triggerAt = obj.optLong("triggerAtMillis")
                if (triggerAt > now) {
                    kept.put(obj)
                    val sType = SessionType.entries.firstOrNull { it.name == obj.optString("sessionType") } ?: SessionType.DEEP
                    scheduleAlarm(
                        context = context,
                        requestCode = obj.optInt("requestCode"),
                        triggerAtMillis = triggerAt,
                        kind = obj.optString("kind", "Reminder"),
                        title = obj.optString("title", "KoorVaal"),
                        subtitle = obj.optString("subtitle", ""),
                        autoStartTimer = obj.optBoolean("autoStartTimer", false),
                        durationMinutes = obj.optInt("durationMinutes", 25),
                        sessionType = sType,
                        soundMode = obj.optString("soundMode", "DEFAULT"),
                        soundUri = obj.optString("soundUri", "").takeIf { it.isNotBlank() },
                        notificationOnly = obj.optBoolean("notificationOnly", false)
                    )
                }
            }
            prefs.edit().putString(KEY_JSON, kept.toString()).apply()
        }
    }
}
