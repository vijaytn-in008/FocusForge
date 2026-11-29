package com.focusforge.app.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Standard flavor notification-silencing helper backed by Do Not Disturb policy access
 * (ACCESS_NOTIFICATION_POLICY). Degrades gracefully when policy access is not granted.
 */
enum class DndFilterMode(val label: String) {
    PRIORITY("Priority (Keep Important Calls)"),
    ALARMS("Alarms Only"),
    OFF("Off (Never Auto-DND)")
}

object NotificationSilenceManager {
    private const val PREFS_NAME = "focusforge_dnd_state"
    private const val KEY_DID_ENABLE_DND = "did_enable_dnd"
    private const val KEY_PREVIOUS_FILTER = "previous_filter"
    private const val KEY_DND_MODE = "dnd_mode"

    const val permissionTitle: String = "Do Not Disturb Access"
    const val permissionDescription: String =
        "Silences distracting notifications during focus blocks while letting important calls & priority contacts through."

    fun isPermissionGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun getPermissionIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }

    fun getPrioritySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
    }

    fun getDndMode(context: Context): DndFilterMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DND_MODE, DndFilterMode.PRIORITY.name)
        return DndFilterMode.entries.firstOrNull { it.name == raw } ?: DndFilterMode.PRIORITY
    }

    fun setDndMode(context: Context, mode: DndFilterMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DND_MODE, mode.name).apply()
        if (mode == DndFilterMode.OFF) {
            syncFocusState(context, false)
        }
    }

    @Synchronized
    fun syncFocusState(context: Context, isFocusActive: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            return
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val didEnableDnd = prefs.getBoolean(KEY_DID_ENABLE_DND, false)
        val mode = getDndMode(context)
        val shouldSilence = isFocusActive && mode != DndFilterMode.OFF

        try {
            if (shouldSilence) {
                val targetFilter = if (mode == DndFilterMode.ALARMS) {
                    NotificationManager.INTERRUPTION_FILTER_ALARMS
                } else {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                }
                val currentFilter = nm.currentInterruptionFilter
                if (!didEnableDnd) {
                    prefs.edit()
                        .putInt(KEY_PREVIOUS_FILTER, currentFilter)
                        .putBoolean(KEY_DID_ENABLE_DND, true)
                        .apply()
                }
                if (currentFilter != targetFilter) {
                    nm.setInterruptionFilter(targetFilter)
                }
            } else if (didEnableDnd) {
                val previousFilter = prefs.getInt(
                    KEY_PREVIOUS_FILTER,
                    NotificationManager.INTERRUPTION_FILTER_ALL
                )
                prefs.edit()
                    .putBoolean(KEY_DID_ENABLE_DND, false)
                    .apply()
                nm.setInterruptionFilter(previousFilter)
            }
        } catch (_: SecurityException) {
            // Degrade gracefully if DND policy access was revoked
        } catch (_: Exception) {
            // Degrade gracefully on OEM-specific interruption filter quirks
        }
    }
}
