package com.focusforge.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.scheduling.ReminderScheduler
import com.focusforge.app.service.TimerService
import com.focusforge.app.service.TimerStatus
import com.focusforge.app.ui.theme.FocusForgeTheme

class ReminderPopupActivity : ComponentActivity() {

    private var activeRingtone: Ringtone? = null
    private var activeVibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val kind = intent?.getStringExtra(EXTRA_KIND) ?: "Reminder"
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Scheduled Focus"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: ""
        val autoStartTimer = intent?.getBooleanExtra(EXTRA_AUTO_START_TIMER, false) ?: false
        val durationMin = (intent?.getIntExtra(EXTRA_DURATION_MINUTES, 25) ?: 25).coerceAtLeast(1)
        val rawType = intent?.getStringExtra(EXTRA_SESSION_TYPE)
        val sessionType = SessionType.entries.firstOrNull { it.name == rawType } ?: SessionType.DEEP
        val soundMode = intent?.getStringExtra(EXTRA_SOUND_MODE) ?: "DEFAULT"
        val soundUri = intent?.getStringExtra(EXTRA_SOUND_URI)

        if (autoStartTimer && TimerService.timerState.value.status == TimerStatus.IDLE) {
            TimerService.startTimer(
                context = this,
                subject = title,
                topic = subtitle,
                durationSeconds = durationMin * 60,
                sessionType = sessionType
            )
        }

        startAlertSoundAndVibration(soundMode, soundUri)

        setContent {
            FocusForgeTheme {
                val ringtonePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                        }
                        saveCustomSoundUri(this@ReminderPopupActivity, pickedUri?.toString())
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = kind.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        val resolvedCue = com.focusforge.app.util.ReminderMessageFormatter.format(
                            template = com.focusforge.app.util.ReminderMessageFormatter.getReminderTemplate(this@ReminderPopupActivity),
                            userName = com.focusforge.app.util.ReminderMessageFormatter.getSavedUserName(this@ReminderPopupActivity),
                            taskOrBlock = title,
                            activity = subtitle.ifBlank { title },
                            streakDays = com.focusforge.app.util.ReminderMessageFormatter.getSavedStreakDays(this@ReminderPopupActivity)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val fullText = if (subtitle.isNotBlank()) "$resolvedCue\n$subtitle" else resolvedCue
                        Text(
                            text = com.focusforge.app.util.ReminderMessageFormatter.styleWithUserName(
                                context = this@ReminderPopupActivity,
                                message = fullText,
                                highlightColor = MaterialTheme.colorScheme.primary
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (autoStartTimer) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Timer auto-started (${durationMin}m)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = androidx.compose.ui.text.buildAnnotatedString {
                                    append("ACTION: ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary))
                                    append("Tap Start Now")
                                    pop()
                                    append(" to record your start & count toward your ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary))
                                    append("Emerald Streak")
                                    pop()
                                    append(".")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = {
                                stopAlertSoundAndVibration()
                                // Explicitly record that user started the activity/timer
                                getSharedPreferences("koorvaal_activity_starts", MODE_PRIVATE)
                                    .edit()
                                    .putLong("last_confirmed_start_title_${title.hashCode()}", System.currentTimeMillis())
                                    .apply()
                                if (!autoStartTimer && TimerService.timerState.value.status == TimerStatus.IDLE) {
                                    TimerService.startTimer(
                                        context = this@ReminderPopupActivity,
                                        subject = title,
                                        topic = subtitle,
                                        durationSeconds = durationMin * 60,
                                        sessionType = sessionType
                                    )
                                }
                                startActivity(
                                    Intent(this@ReminderPopupActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                        putExtra(MainActivity.EXTRA_NAV_DESTINATION, "timer")
                                    }
                                )
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (autoStartTimer) "Open Timer" else "Start Now")
                        }
                        if (!autoStartTimer) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    stopAlertSoundAndVibration()
                                    val snoozeAt = System.currentTimeMillis() + 5 * 60_000L
                                    val snoozeCode = ("snooze_${title}_${snoozeAt / 60000}").hashCode()
                                    ReminderScheduler.scheduleAlarm(
                                        context = this@ReminderPopupActivity,
                                        requestCode = snoozeCode,
                                        triggerAtMillis = snoozeAt,
                                        kind = kind,
                                        title = title,
                                        subtitle = subtitle,
                                        autoStartTimer = false,
                                        durationMinutes = durationMin,
                                        sessionType = sessionType,
                                        soundMode = soundMode,
                                        soundUri = soundUri,
                                        notificationOnly = false
                                    )
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delay 5m (Remind Until Ready)")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                stopAlertSoundAndVibration()
                                finish()
                            }
                        ) {
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                stopAlertSoundAndVibration()
                                val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose Reminder Sound")
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                }
                                ringtonePicker.launch(pickerIntent)
                            }
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Reminder Sound")
                        }
                    }
                }
            }
        }
    }

    private fun startAlertSoundAndVibration(itemSoundMode: String, itemSoundUri: String?) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val applyAll = prefs.getBoolean(KEY_APPLY_TO_ALL, false)
        val effectiveMode = if (applyAll || itemSoundMode == "DEFAULT") {
            prefs.getString(KEY_GLOBAL_SOUND_MODE, itemSoundMode) ?: itemSoundMode
        } else {
            itemSoundMode
        }
        val effectiveUriStr = when {
            effectiveMode == "CUSTOM" && !itemSoundUri.isNullOrBlank() && !applyAll -> itemSoundUri
            effectiveMode == "CUSTOM" -> prefs.getString(KEY_CUSTOM_SOUND_URI, itemSoundUri)
            else -> null
        }

        if (effectiveMode != "VIBRATION") {
            try {
                val soundUri = if (effectiveMode == "CUSTOM" && !effectiveUriStr.isNullOrBlank()) {
                    Uri.parse(effectiveUriStr)
                } else {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                }
                if (soundUri != null) {
                    activeRingtone = RingtoneManager.getRingtone(this, soundUri)?.apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            isLooping = true
                        }
                        audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        play()
                    }
                }
            } catch (_: Exception) {
                // Fall back to vibration if ringtone playback is unavailable
            }
        }

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            activeVibrator = vibrator
            val pattern = longArrayOf(0L, 500L, 300L, 500L, 300L)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } catch (_: Exception) {
        }
    }

    private fun stopAlertSoundAndVibration() {
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {
        }
        try {
            activeVibrator?.cancel()
            activeVibrator = null
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        stopAlertSoundAndVibration()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_AUTO_START_TIMER = "extra_auto_start_timer"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_SESSION_TYPE = "extra_session_type"
        const val EXTRA_SOUND_MODE = "extra_sound_mode"
        const val EXTRA_SOUND_URI = "extra_sound_uri"

        private const val PREFS_NAME = "focusforge_reminder_prefs"
        private const val KEY_CUSTOM_SOUND_URI = "custom_sound_uri"
        private const val KEY_GLOBAL_SOUND_MODE = "global_sound_mode"
        private const val KEY_APPLY_TO_ALL = "apply_sound_to_all"

        fun saveCustomSoundUri(context: Context, uriString: String?) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CUSTOM_SOUND_URI, uriString)
                .apply()
        }

        fun saveGlobalSoundPreference(context: Context, mode: String, uriString: String?, applyToAll: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_GLOBAL_SOUND_MODE, mode)
                .putString(KEY_CUSTOM_SOUND_URI, uriString)
                .putBoolean(KEY_APPLY_TO_ALL, applyToAll)
                .apply()
        }

        fun playCompletionAlert(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val mode = prefs.getString(KEY_GLOBAL_SOUND_MODE, "DEFAULT") ?: "DEFAULT"
            val customUri = prefs.getString(KEY_CUSTOM_SOUND_URI, null)
            if (mode != "VIBRATION") {
                try {
                    val uri = if (mode == "CUSTOM" && !customUri.isNullOrBlank()) {
                        Uri.parse(customUri)
                    } else {
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    }
                    if (uri != null) {
                        RingtoneManager.getRingtone(context, uri)?.play()
                    }
                } catch (_: Exception) {}
            }
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.vibrate(VibrationEffect.createOneShot(450L, VibrationEffect.DEFAULT_AMPLITUDE))
            } catch (_: Exception) {}
        }
    }
}
