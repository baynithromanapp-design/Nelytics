package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.NelyticsDatabase
import com.example.data.local.SettingsStore
import com.example.data.repository.NelyticsRepository
import com.example.notifications.AnalyticsNotifier
import com.example.notifications.LiveSyncJobService

class NelyticsAppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val database: NelyticsDatabase by lazy { NelyticsDatabase.getInstance(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val notificationDao by lazy { database.notificationDao() }
    val repository: NelyticsRepository by lazy {
        NelyticsRepository(
            payoutDao = database.payoutDao(),
            settingsStore = settingsStore,
            harakaPayDao = database.harakaPayDao(),
            visitorHistoryDao = database.visitorHistoryDao(),
        )
    }
}

class NelyticsApplication : Application() {
    lateinit var container: NelyticsAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = NelyticsAppContainer(this)
        AnalyticsNotifier.ensureChannels(this)
        LiveSyncJobService.schedulePeriodicSync(this)
    }
}
