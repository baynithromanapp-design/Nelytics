package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.NelyticsApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores unread important notifications and reschedules background sync
 * after the phone restarts (per user's After Reboot preference).
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? NelyticsApplication ?: return
        LiveSyncJobService.schedulePeriodicSync(context.applicationContext)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                AnalyticsNotifier.restoreAfterReboot(
                    context = context.applicationContext,
                    settingsStore = app.container.settingsStore,
                    notificationDao = app.container.notificationDao,
                )
            }
            pending.finish()
        }
    }
}
