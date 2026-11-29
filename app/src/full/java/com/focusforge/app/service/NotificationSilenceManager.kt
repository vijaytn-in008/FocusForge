package com.focusforge.app.service

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/**
 * Full flavor notification-silencing helper backed by NotificationListenerService.
 */
enum class DndFilterMode(val label: String) {
    PRIORITY("Priority (Keep Important Calls)"),
    ALARMS("Alarms Only"),
    OFF("Off (Never Auto-DND)")
}

object NotificationSilenceManager {
    const val permissionTitle: String = "Notification Silencing"
    const val permissionDescription: String =
        "Mutes notifications from blocked apps during active focus hours."

    fun isPermissionGranted(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun getPermissionIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    fun getPrioritySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
    }

    fun getDndMode(context: Context): DndFilterMode = DndFilterMode.PRIORITY

    fun setDndMode(context: Context, mode: DndFilterMode) {}

    fun syncFocusState(context: Context, isFocusActive: Boolean) {
        // Handled per-blocked-app by FocusNotificationListenerService in full flavor
    }
}
