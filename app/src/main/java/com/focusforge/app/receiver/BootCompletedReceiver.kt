package com.focusforge.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focusforge.app.data.repository.UserPreferencesRepository
import com.focusforge.app.enforcement.DnsVpnService
import com.focusforge.app.scheduling.PolicyBridge
import com.focusforge.app.service.AppBlockerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Listens for system boot completion and automatically resumes AppBlockerService,
 * DnsVpnService, and scheduled calendar transitions.
 */
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var policyBridge: PolicyBridge

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val prefs = context.getSharedPreferences("focusforge_prefs", Context.MODE_PRIVATE)
            val isBlockerEnabled = prefs.getBoolean("app_blocker_enabled", false)

            val policyPrefs = context.getSharedPreferences("focusforge_policy_prefs", Context.MODE_PRIVATE)
            val isDnsEnabled = policyPrefs.getBoolean("dns_protection_enabled", false)

            if (isBlockerEnabled) {
                try { AppBlockerService.start(context) } catch (_: Exception) {}
            }
            if (isDnsEnabled) {
                try { DnsVpnService.start(context) } catch (_: Exception) {}
            }

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    policyBridge.syncWithCurrentTime()
                    com.focusforge.app.scheduling.ReminderScheduler.rescheduleAllPendingAfterBoot(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
