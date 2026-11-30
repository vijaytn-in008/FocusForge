package com.focusforge.app.scheduling

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.focusforge.app.FocusForgeApp
import com.focusforge.app.MainActivity
import com.focusforge.app.R
import com.focusforge.app.ReminderPopupActivity
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.service.TimerService
import com.focusforge.app.util.NotificationIconHelper
import com.focusforge.app.util.ReminderMessageFormatter

/**
 * Handles notification-only reminders (when user chooses Notification instead of Full-Screen)
 * and optional strict auto-start of the focus timer/activity.
 */
class ReminderNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(ReminderPopupActivity.EXTRA_KIND) ?: "Reminder"
        val title = intent.getStringExtra(ReminderPopupActivity.EXTRA_TITLE) ?: "KoorVaal"
        val subtitle = intent.getStringExtra(ReminderPopupActivity.EXTRA_SUBTITLE) ?: ""
        val autoStart = intent.getBooleanExtra(ReminderPopupActivity.EXTRA_AUTO_START_TIMER, false)
        val durationMin = intent.getIntExtra(ReminderPopupActivity.EXTRA_DURATION_MINUTES, 25).coerceAtLeast(1)
        val sessionTypeStr = intent.getStringExtra(ReminderPopupActivity.EXTRA_SESSION_TYPE) ?: SessionType.DEEP.name
        val sessionType = SessionType.entries.firstOrNull { it.name == sessionTypeStr } ?: SessionType.DEEP

        val dynamicMessage = ReminderMessageFormatter.format(
            template = ReminderMessageFormatter.getReminderTemplate(context),
            userName = ReminderMessageFormatter.getSavedUserName(context),
            taskOrBlock = title,
            activity = subtitle.ifBlank { title },
            streakDays = ReminderMessageFormatter.getSavedStreakDays(context)
        )

        ReminderPopupActivity.playCompletionAlert(context)

        if (autoStart) {
            TimerService.startTimer(
                context = context,
                subject = title,
                topic = subtitle,
                durationSeconds = durationMin * 60,
                sessionType = sessionType
            )
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            title.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(context, FocusForgeApp.ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(NotificationIconHelper.launcherBitmap(context))
            .setColor(0xFF10B981.toInt())
            .setContentTitle("$kind: $title")
            .setContentText(dynamicMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(dynamicMessage))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        nm.notify(8500 + (title.hashCode() and 0x3FF), notif)
    }
}
