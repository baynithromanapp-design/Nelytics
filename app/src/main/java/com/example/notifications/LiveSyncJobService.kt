package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.NelyticsApplication
import com.example.data.model.DateRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LiveSyncJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val app = application as? NelyticsApplication ?: return false
        val container = app.container
        runningJob = scope.launch {
            runCatching {
                val snapshot = container.repository.fetchDashboard(DateRangeFilter.TODAY)
                if (snapshot.isBackendReachable) {
                    val rate = container.repository.getSettings().exchangeRate.usdToTzsRate
                    AnalyticsNotifier.evaluateAndNotify(
                        context = applicationContext,
                        settingsStore = container.settingsStore,
                        snapshot = snapshot,
                        notificationDao = container.notificationDao,
                        usdToTzsRate = rate,
                    )
                }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 90538

        fun schedulePeriodicSync(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val existing = scheduler.allPendingJobs.any { it.id == JOB_ID }
            if (existing) return

            val component = ComponentName(context, LiveSyncJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15L * 60L * 1000L) // OS minimum for battery-safe background sync
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(info) }
        }
    }
}
