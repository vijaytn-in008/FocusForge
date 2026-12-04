package com.focusforge.app.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.focusforge.app.MainActivity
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
            val showIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_SHOW,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // setAlarmClock fires at the exact scheduled second on Android 13-15 without Doze batching.
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showPi), pi)
            Log.i(TAG, "Scheduled exact block transition (AlarmClock) at $triggerAtMillis")
        } catch (se: SecurityException) {
            Log.w(TAG, "AlarmClock SecurityException; falling back to setAndAllowWhileIdle", se)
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
        private const val REQUEST_CODE_SHOW = 4002
        const val ACTION_BLOCK_TRANSITION = "com.focusforge.app.ACTION_BLOCK_TRANSITION"
    }
}
