package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackendSettings
import com.example.data.model.DateRangeFilter
import com.example.data.model.ExchangeRateConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nelyticsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nelytics_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
        val ADMIN_BEARER_TOKEN = stringPreferencesKey("admin_bearer_token")
        val DIRECT_UNITY_API_KEY = stringPreferencesKey("direct_unity_api_key")
        val DIRECT_GA4_PROPERTY_ID = stringPreferencesKey("direct_ga4_property_id")
        val DIRECT_SERVICE_ACCOUNT_JSON = stringPreferencesKey("direct_service_account_json")
        val DIRECT_SERVICE_ACCOUNT_EMAIL = stringPreferencesKey("direct_service_account_email")
        val AUTO_REFRESH_SEC = intPreferencesKey("auto_refresh_sec")
        val DATA_RETENTION_DAYS = intPreferencesKey("data_retention_days")
        val USD_TO_TZS_RATE = doublePreferencesKey("usd_to_tzs_rate")
        val RATE_DATE_ISO = stringPreferencesKey("rate_date_iso")
        val RATE_SOURCE = stringPreferencesKey("rate_source")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
        val DEFAULT_RANGE = stringPreferencesKey("default_range")
        val LAST_NOTIFIED_EARNINGS_TODAY = doublePreferencesKey("last_notified_earnings_today")
        val LAST_NOTIFIED_ADSTERRA_TODAY = doublePreferencesKey("last_notified_adsterra_today")
        val LAST_NOTIFIED_HARAKAPAY_BAL = doublePreferencesKey("last_notified_harakapay_bal")
        val LAST_NOTIFIED_HARAKAPAY_COUNT = intPreferencesKey("last_notified_harakapay_count")
        val LAST_NOTIFIED_TOTAL_USERS = longPreferencesKey("last_notified_total_users")
        val LAST_NOTIFIED_TODAY_VISITORS = longPreferencesKey("last_notified_today_visitors")
        val LAST_NOTIFIED_TODAY_VIEWS = longPreferencesKey("last_notified_today_views")
        val LAST_NOTIFIED_REGISTERED = longPreferencesKey("last_notified_registered")
        val LAST_NOTIFIED_ACTIVE_NOW = longPreferencesKey("last_notified_active_now")
        val LAST_NOTIFIED_DATE_KEY = stringPreferencesKey("last_notified_date_key")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_LOCK_SCREEN = booleanPreferencesKey("notif_lock_screen")
        val NOTIF_FLOATING_BANNER = booleanPreferencesKey("notif_floating_banner")
        val NOTIF_PANEL = booleanPreferencesKey("notif_panel")
        val NOTIF_IN_APP = booleanPreferencesKey("notif_in_app")
        val NOTIF_BANNER_DURATION_SEC = intPreferencesKey("notif_banner_duration_sec")
        val NOTIF_REVENUE = booleanPreferencesKey("notif_revenue")
        val NOTIF_HARAKAPAY = booleanPreferencesKey("notif_harakapay")
        val NOTIF_AUDIENCE = booleanPreferencesKey("notif_audience")
        val NOTIF_SOUND_MODE = stringPreferencesKey("notif_sound_mode")
        val NOTIF_GROUPING_MODE = stringPreferencesKey("notif_grouping_mode")
        val NOTIF_REBOOT_MODE = stringPreferencesKey("notif_reboot_mode")
    }

    data class NotificationPrefs(
        val enabled: Boolean = true,
        val lockScreenEnabled: Boolean = true,
        val floatingBannerEnabled: Boolean = true,
        val panelEnabled: Boolean = true,
        val inAppCenterEnabled: Boolean = true,
        val bannerDurationSeconds: Int = 3,
        val revenueEnabled: Boolean = true,
        val harakaPayEnabled: Boolean = true,
        val audienceEnabled: Boolean = true,
        val soundMode: String = "smart", // "smart" | "every" | "silent"
        val groupingMode: String = "individual", // "individual" | "grouped" | "summary"
        val rebootMode: String = "important", // "important" | "all_unread" | "none"
    )

    val notificationPrefsFlow: Flow<NotificationPrefs> = context.nelyticsDataStore.data.map { prefs ->
        NotificationPrefs(
            enabled = prefs[Keys.NOTIF_ENABLED] ?: true,
            lockScreenEnabled = prefs[Keys.NOTIF_LOCK_SCREEN] ?: true,
            floatingBannerEnabled = prefs[Keys.NOTIF_FLOATING_BANNER] ?: true,
            panelEnabled = prefs[Keys.NOTIF_PANEL] ?: true,
            inAppCenterEnabled = prefs[Keys.NOTIF_IN_APP] ?: true,
            bannerDurationSeconds = (prefs[Keys.NOTIF_BANNER_DURATION_SEC] ?: 3).coerceIn(2, 6),
            revenueEnabled = prefs[Keys.NOTIF_REVENUE] ?: true,
            harakaPayEnabled = prefs[Keys.NOTIF_HARAKAPAY] ?: true,
            audienceEnabled = prefs[Keys.NOTIF_AUDIENCE] ?: true,
            soundMode = prefs[Keys.NOTIF_SOUND_MODE] ?: "smart",
            groupingMode = prefs[Keys.NOTIF_GROUPING_MODE] ?: "individual",
            rebootMode = prefs[Keys.NOTIF_REBOOT_MODE] ?: "important",
        )
    }

    suspend fun getNotificationPrefs(): NotificationPrefs {
        var result = NotificationPrefs()
        context.nelyticsDataStore.edit { prefs ->
            result = NotificationPrefs(
                enabled = prefs[Keys.NOTIF_ENABLED] ?: true,
                lockScreenEnabled = prefs[Keys.NOTIF_LOCK_SCREEN] ?: true,
                floatingBannerEnabled = prefs[Keys.NOTIF_FLOATING_BANNER] ?: true,
                panelEnabled = prefs[Keys.NOTIF_PANEL] ?: true,
                inAppCenterEnabled = prefs[Keys.NOTIF_IN_APP] ?: true,
                bannerDurationSeconds = (prefs[Keys.NOTIF_BANNER_DURATION_SEC] ?: 3).coerceIn(2, 6),
                revenueEnabled = prefs[Keys.NOTIF_REVENUE] ?: true,
                harakaPayEnabled = prefs[Keys.NOTIF_HARAKAPAY] ?: true,
                audienceEnabled = prefs[Keys.NOTIF_AUDIENCE] ?: true,
                soundMode = prefs[Keys.NOTIF_SOUND_MODE] ?: "smart",
                groupingMode = prefs[Keys.NOTIF_GROUPING_MODE] ?: "individual",
                rebootMode = prefs[Keys.NOTIF_REBOOT_MODE] ?: "important",
            )
        }
        return result
    }

    suspend fun saveNotificationPrefs(p: NotificationPrefs) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.NOTIF_ENABLED] = p.enabled
            prefs[Keys.NOTIF_LOCK_SCREEN] = p.lockScreenEnabled
            prefs[Keys.NOTIF_FLOATING_BANNER] = p.floatingBannerEnabled
            prefs[Keys.NOTIF_PANEL] = p.panelEnabled
            prefs[Keys.NOTIF_IN_APP] = p.inAppCenterEnabled
            prefs[Keys.NOTIF_BANNER_DURATION_SEC] = p.bannerDurationSeconds.coerceIn(2, 6)
            prefs[Keys.NOTIF_REVENUE] = p.revenueEnabled
            prefs[Keys.NOTIF_HARAKAPAY] = p.harakaPayEnabled
            prefs[Keys.NOTIF_AUDIENCE] = p.audienceEnabled
            prefs[Keys.NOTIF_SOUND_MODE] = p.soundMode
            prefs[Keys.NOTIF_GROUPING_MODE] = p.groupingMode
            prefs[Keys.NOTIF_REBOOT_MODE] = p.rebootMode
        }
    }

    val settingsFlow: Flow<BackendSettings> = context.nelyticsDataStore.data.map { prefs ->
        val rangeName = prefs[Keys.DEFAULT_RANGE]
        BackendSettings(
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL].orEmpty(),
            adminBearerToken = prefs[Keys.ADMIN_BEARER_TOKEN].orEmpty(),
            directUnityApiKey = prefs[Keys.DIRECT_UNITY_API_KEY].orEmpty(),
            directGa4PropertyId = prefs[Keys.DIRECT_GA4_PROPERTY_ID] ?: "553290538",
            directServiceAccountJson = prefs[Keys.DIRECT_SERVICE_ACCOUNT_JSON].orEmpty(),
            directServiceAccountEmail = prefs[Keys.DIRECT_SERVICE_ACCOUNT_EMAIL].orEmpty(),
            autoRefreshSeconds = prefs[Keys.AUTO_REFRESH_SEC] ?: 60,
            dataRetentionDays = prefs[Keys.DATA_RETENTION_DAYS] ?: 365,
            exchangeRate = ExchangeRateConfig(
                usdToTzsRate = prefs[Keys.USD_TO_TZS_RATE] ?: 2620.0,
                updatedDateIso = prefs[Keys.RATE_DATE_ISO] ?: "Manual — not verified",
                sourceLabel = prefs[Keys.RATE_SOURCE] ?: "Owner manual entry",
            ),
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_EPOCH_MS],
            defaultDateRange = DateRangeFilter.entries.firstOrNull { it.name == rangeName }
                ?: DateRangeFilter.LAST_30D,
        )
    }

    suspend fun saveBackendConnection(url: String, token: String) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.BACKEND_BASE_URL] = url.trim().trimEnd('/')
            prefs[Keys.ADMIN_BEARER_TOKEN] = token.trim()
        }
    }

    suspend fun saveDirectUnityAndGa4(unityKey: String, ga4PropertyId: String) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.DIRECT_UNITY_API_KEY] = unityKey.trim()
            prefs[Keys.DIRECT_GA4_PROPERTY_ID] = ga4PropertyId.trim()
        }
    }

    suspend fun saveServiceAccount(rawJson: String, clientEmail: String) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.DIRECT_SERVICE_ACCOUNT_JSON] = rawJson
            prefs[Keys.DIRECT_SERVICE_ACCOUNT_EMAIL] = clientEmail
        }
    }

    suspend fun clearDirectCredentials() {
        context.nelyticsDataStore.edit { prefs ->
            prefs.remove(Keys.DIRECT_UNITY_API_KEY)
            prefs.remove(Keys.DIRECT_SERVICE_ACCOUNT_JSON)
            prefs.remove(Keys.DIRECT_SERVICE_ACCOUNT_EMAIL)
        }
    }

    suspend fun saveExchangeRate(rate: Double, dateIso: String, sourceLabel: String) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.USD_TO_TZS_RATE] = rate.coerceAtLeast(1.0)
            prefs[Keys.RATE_DATE_ISO] = dateIso.trim()
            prefs[Keys.RATE_SOURCE] = sourceLabel.trim()
        }
    }

    suspend fun saveAutoRefreshSeconds(seconds: Int) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.AUTO_REFRESH_SEC] = seconds
        }
    }

    suspend fun saveDataRetentionDays(days: Int) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.DATA_RETENTION_DAYS] = days
        }
    }

    suspend fun saveLastSync(epochMs: Long) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_EPOCH_MS] = epochMs
        }
    }

    suspend fun saveDefaultDateRange(range: DateRangeFilter) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RANGE] = range.name
        }
    }

    data class AlertBaseline(
        val dateKey: String = "",
        val earningsTodayUsd: Double = -1.0,
        val adsterraTodayUsd: Double = -1.0,
        val harakaPayTotalBalanceTzs: Double = -1.0,
        val harakaPayCompletedCount: Int = -1,
        val totalUsers: Long = -1L,
        val todayVisitors: Long = -1L,
        val todayViews: Long = -1L,
        val registeredUsers: Long = -1L,
        val activeNow: Long = -1L,
    )

    suspend fun getAlertBaseline(): AlertBaseline {
        var result = AlertBaseline()
        context.nelyticsDataStore.edit { prefs ->
            result = AlertBaseline(
                dateKey = prefs[Keys.LAST_NOTIFIED_DATE_KEY].orEmpty(),
                earningsTodayUsd = prefs[Keys.LAST_NOTIFIED_EARNINGS_TODAY] ?: -1.0,
                adsterraTodayUsd = prefs[Keys.LAST_NOTIFIED_ADSTERRA_TODAY] ?: -1.0,
                harakaPayTotalBalanceTzs = prefs[Keys.LAST_NOTIFIED_HARAKAPAY_BAL] ?: -1.0,
                harakaPayCompletedCount = prefs[Keys.LAST_NOTIFIED_HARAKAPAY_COUNT] ?: -1,
                totalUsers = prefs[Keys.LAST_NOTIFIED_TOTAL_USERS] ?: -1L,
                todayVisitors = prefs[Keys.LAST_NOTIFIED_TODAY_VISITORS] ?: -1L,
                todayViews = prefs[Keys.LAST_NOTIFIED_TODAY_VIEWS] ?: -1L,
                registeredUsers = prefs[Keys.LAST_NOTIFIED_REGISTERED] ?: -1L,
                activeNow = prefs[Keys.LAST_NOTIFIED_ACTIVE_NOW] ?: -1L,
            )
        }
        return result
    }

    suspend fun saveAlertBaseline(baseline: AlertBaseline) {
        context.nelyticsDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_DATE_KEY] = baseline.dateKey
            prefs[Keys.LAST_NOTIFIED_EARNINGS_TODAY] = baseline.earningsTodayUsd
            prefs[Keys.LAST_NOTIFIED_ADSTERRA_TODAY] = baseline.adsterraTodayUsd
            prefs[Keys.LAST_NOTIFIED_HARAKAPAY_BAL] = baseline.harakaPayTotalBalanceTzs
            prefs[Keys.LAST_NOTIFIED_HARAKAPAY_COUNT] = baseline.harakaPayCompletedCount
            prefs[Keys.LAST_NOTIFIED_TOTAL_USERS] = baseline.totalUsers
            prefs[Keys.LAST_NOTIFIED_TODAY_VISITORS] = baseline.todayVisitors
            prefs[Keys.LAST_NOTIFIED_TODAY_VIEWS] = baseline.todayViews
            prefs[Keys.LAST_NOTIFIED_REGISTERED] = baseline.registeredUsers
            prefs[Keys.LAST_NOTIFIED_ACTIVE_NOW] = baseline.activeNow
        }
    }
}
