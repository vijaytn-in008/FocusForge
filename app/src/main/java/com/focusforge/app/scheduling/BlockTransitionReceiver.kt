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
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.service.TimerService
import com.focusforge.app.service.TimerStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives scheduled block transition alarms and time/timezone changes,
 * syncs [PolicyBridge] with the current time, and posts a non-trampoline
 * notification when a new block starts.
 */
@AndroidEntryPoint
class BlockTransitionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var policyBridge: PolicyBridge

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = policyBridge.syncWithCurrentTime()
                if (active != null && active.block.id != policyBridge.getLastNotifiedBlockId()) {
                    policyBridge.setLastNotifiedBlockId(active.block.id)
                    if (active.policy.timerAutoSuggest &&
                        TimerService.timerState.value.status == TimerStatus.IDLE
                    ) {
                        val sessionType = if (active.blockType == BlockType.SHALLOW_WORK) {
                            SessionType.SHALLOW
                        } else {
                            SessionType.DEEP
                        }
                        val focusInterval = active.block.focusIntervalMin
                        val breakInterval = (active.block.breakIntervalMin ?: 5).coerceAtLeast(1)
                        val isPomodoro = focusInterval != null && focusInterval > 0 && active.durationMinutes > focusInterval
                        val focusCycles = if (isPomodoro) {
                            val cycleLen = focusInterval!! + breakInterval
                            ((active.durationMinutes + breakInterval) / cycleLen).coerceAtLeast(1)
                        } else 1
                        val firstDurationSec = if (isPomodoro) focusInterval!! * 60 else active.durationMinutes * 60
                        TimerService.startTimer(
                            context = context,
                            subject = active.block.name,
                            topic = active.block.purpose,
                            durationSeconds = firstDurationSec,
                            sessionType = sessionType,
                            pomodoroFocusSessions = focusCycles,
                            pomodoroBreaksCount = (focusCycles - 1).coerceAtLeast(0),
                            pomodoroBreakSeconds = breakInterval * 60
                        )
                    }
                    postBlockStartedNotification(context, active)
                } else if (active == null) {
                    policyBridge.setLastNotifiedBlockId(-1L)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postBlockStartedNotification(context: Context, resolved: ResolvedBlock) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val destination = if (resolved.policy.timerAutoSuggest &&
            TimerService.timerState.value.status == TimerStatus.IDLE
        ) {
            "timer"
        } else {
            "schedule"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_DESTINATION, destination)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            4002,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${resolved.displayEmoji} ${resolved.displayCategoryName}: ${resolved.block.name}"
        val body = buildString {
            if (resolved.block.purpose.isNotBlank()) {
                append(resolved.block.purpose)
            } else {
                append("Shield: ${resolved.policy.shieldProfile.name}")
            }
            if (resolved.policy.timerAutoSuggest && TimerService.timerState.value.status == TimerStatus.IDLE) {
                append(" • Tap to start ${resolved.durationMinutes}m timer")
            }
        }

        val builder = NotificationCompat.Builder(context, FocusForgeApp.BLOCK_TRANSITION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(com.focusforge.app.util.NotificationIconHelper.launcherBitmap(context))
            .setColor(0xFF10B981.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        nm.notify(NOTIFICATION_ID_BLOCK_TRANSITION, builder.build())
    }

    companion object {
        private const val NOTIFICATION_ID_BLOCK_TRANSITION = 4101
    }
}
