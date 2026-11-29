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
        soundUri: String? = null
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(context, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderPopupActivity.EXTRA_KIND, kind)
            putExtra(ReminderPopupActivity.EXTRA_TITLE, title)
            putExtra(ReminderPopupActivity.EXTRA_SUBTITLE, subtitle)
            putExtra(ReminderPopupActivity.EXTRA_AUTO_START_TIMER, autoStartTimer)
            putExtra(ReminderPopupActivity.EXTRA_DURATION_MINUTES, durationMinutes.coerceAtLeast(1))
            putExtra(ReminderPopupActivity.EXTRA_SESSION_TYPE, sessionType.name)
            putExtra(ReminderPopupActivity.EXTRA_SOUND_MODE, soundMode)
            putExtra(ReminderPopupActivity.EXTRA_SOUND_URI, soundUri)
        }
        val pi = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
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
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }
}
