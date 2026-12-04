package com.focusforge.app.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focusforge.app.data.repository.BackupRestoreManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AutoBackupReceiver : BroadcastReceiver() {
    @Inject
    lateinit var backupRestoreManager: BackupRestoreManager

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (backupRestoreManager.isAutoBackupEnabled()) {
                    backupRestoreManager.runDailyAutoBackupIfDue(force = true)
                    backupRestoreManager.scheduleDailyAutoBackupAlarm()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
