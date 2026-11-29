package com.focusforge.app.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the next [BlockTransitionReceiver] alarm via [AlarmManager].
 *
 * Android 12+ (API 31-32): checks [AlarmManager.canScheduleExactAlarms] before calling
 * [AlarmManager.setExactAndAllowWhileIdle].
 * Android 13+ (API 33+): uses [AlarmManager.setAndAllowWhileIdle] (graceful inexact fallback)
 * matching manifest `SCHEDULE_EXACT_ALARM` `maxSdkVersion="32"`.
 */
@Singleton
class BlockScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleAt(triggerAtMillis: Long) {
        val am = alarmManager ?: return
        val pi = transitionPendingIntent()

        try {
            when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
                Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 -> {
                    if (am.canScheduleExactAlarms()) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                    } else {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                        Log.w(TAG, "Exact alarm unavailable on API 31-32; using inexact fallback.")
                    }
                }
                else -> {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            }
            Log.i(TAG, "Scheduled next block transition at $triggerAtMillis")
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm SecurityException; falling back to inexact", se)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancelScheduledTransition() {
        alarmManager?.cancel(transitionPendingIntent())
    }

    private fun transitionPendingIntent(): PendingIntent {
        val intent = Intent(context, BlockTransitionReceiver::class.java).apply {
            action = ACTION_BLOCK_TRANSITION
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BLOCK_TRANSITION,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val TAG = "BlockScheduler"
        private const val REQUEST_CODE_BLOCK_TRANSITION = 4001
        const val ACTION_BLOCK_TRANSITION = "com.focusforge.app.ACTION_BLOCK_TRANSITION"
    }
}
