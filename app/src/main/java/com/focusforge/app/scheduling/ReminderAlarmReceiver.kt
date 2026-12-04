package com.focusforge.app.scheduling

import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.focusforge.app.FocusForgeApp
import com.focusforge.app.R
import com.focusforge.app.ReminderPopupActivity
import com.focusforge.app.util.NotificationIconHelper
import com.focusforge.app.util.ReminderMessageFormatter

/**
 * Reliable full-screen reminder launcher.
 * Acquires a brief wake-lock, posts a high-priority `setFullScreenIntent` notification,
 * and launches [ReminderPopupActivity] directly when permitted so Android 12+ OEMs
 * never silently drop background reminder pop-ups.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(ReminderPopupActivity.EXTRA_KIND) ?: "Reminder"
        val title = intent.getStringExtra(ReminderPopupActivity.EXTRA_TITLE) ?: "KoorVaal"
        val subtitle = intent.getStringExtra(ReminderPopupActivity.EXTRA_SUBTITLE) ?: ""

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = try {
            pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "KoorVaal:ReminderWake"
            )?.apply { acquire(10_000L) }
        } catch (_: Exception) {
            null
        }

        try {
            val popupIntent = Intent(context, ReminderPopupActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtras(intent)
            }

            val reqCode = (title.hashCode() and 0x7FFF) + 9000
            val fullScreenPi = PendingIntent.getActivity(
                context,
                reqCode,
                popupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val dynamicMessage = ReminderMessageFormatter.format(
                template = ReminderMessageFormatter.getReminderTemplate(context),
                userName = ReminderMessageFormatter.getSavedUserName(context),
                taskOrBlock = title,
                activity = subtitle.ifBlank { title },
                streakDays = ReminderMessageFormatter.getSavedStreakDays(context)
            )

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notif = NotificationCompat.Builder(context, FocusForgeApp.ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setLargeIcon(NotificationIconHelper.launcherBitmap(context))
                .setColor(0xFF10B981.toInt())
                .setContentTitle("$kind: $title")
                .setContentText(dynamicMessage)
                .setStyle(NotificationCompat.BigTextStyle().bigText(dynamicMessage))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(fullScreenPi, true)
                .setAutoCancel(true)
                .build()
            nm?.notify(reqCode, notif)

            if (Settings.canDrawOverlays(context) || pm?.isInteractive == true) {
                var launched = false
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val opts = ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                            )
                        fullScreenPi.send(context, 0, null, null, null, null, opts.toBundle())
                        launched = true
                    }
                } catch (_: Exception) {}
                if (!launched) {
                    try {
                        context.startActivity(popupIntent)
                    } catch (_: Exception) {}
                }
            }
        } finally {
            try {
                if (wakeLock?.isHeld == true) wakeLock.release()
            } catch (_: Exception) {}
        }
    }
}
