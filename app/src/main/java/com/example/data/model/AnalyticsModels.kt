package com.example.data.model

import com.squareup.moshi.JsonClass

object UnityConfig {
    const val GAME_ID = "800534255"
    const val ORGANIZATION_CORE_ID = "11270749429576"
    const val PLACEMENT_REWARDED = "BP_Rewarded_Android"
    const val PLACEMENT_INTERSTITIAL = "BP_Interstitial_Android"
    const val PLACEMENT_BANNER = "BP_Banner_Android"
    const val NELIPLAY_PACKAGE = "com.nelitv.app"
    const val NELYTICS_PACKAGE = "com.neliplay.nelytics"
    const val HEARTBEAT_INACTIVITY_MINUTES = 5
}

enum class DateRangeFilter(val apiValue: String, val shortLabel: String, val displayLabel: String) {
    TODAY("today", "Today", "Today"),
    YESTERDAY("yesterday", "Yest", "Yesterday"),
    LAST_7D("last_7d", "7D", "Last 7 Days"),
    LAST_30D("last_30d", "1M", "Last 1 Month"),
    LAST_90D("last_90d", "3M", "Last 3 Months"),
    LAST_180D("last_180d", "6M", "Last 6 Months"),
    THIS_MONTH("this_month", "MTD", "This Month"),
    LAST_MONTH("last_month", "Last Mo", "Last Month"),
    THIS_YEAR("this_year", "1Y", "1 Year"),
    ALL_TIME("all_time", "All", "All History"),
    CUSTOM("custom", "Custom", "Custom Range"),
    ;

    companion object {
        val dashboardEntries: List<DateRangeFilter> = listOf(
            TODAY,
            LAST_7D,
            LAST_30D,
            LAST_90D,
            LAST_180D,
            THIS_YEAR,
            ALL_TIME,
            CUSTOM,
        )
    }
}

enum class SourceStatus(val label: String) {
    CONNECTED("Connected"),
    PARTIAL("Partial"),
    NOT_CONFIGURED("Not Configured"),
    ERROR("Connection Error"),
}

@JsonClass(generateAdapter = true)
data class IntegrationSource(
    val id: String,
    val name: String,
    val status: SourceStatus,
    val summary: String,
    val missingRequirement: String,
    val lastSyncEpochMs: Long? = null,
)

@JsonClass(generateAdapter = true)
data class TimeSeriesPoint(
    val label: String,
    val value: Double,
    val secondaryValue: Double? = null,
)

@JsonClass(generateAdapter = true)
data class OverviewMetrics(
    val totalUsers: Long? = null,
    val totalUsersDeltaPct: Double? = null,
    val totalRegisteredUsers: Long? = null,
    val registeredDeltaPct: Double? = null,
    val uniqueLoginUsers: Long? = null,
    val uniqueLoginDeltaPct: Double? = null,
    val dau: Long? = null,
    val wau: Long? = null,
    val mau: Long? = null,
    val currentlyActiveUsers: Long? = null,
    val guestUsers: Long? = null,
    val totalSessions: Long? = null,
    val newSignups: Long? = null,
    val totalContentViews: Long? = null,
    val totalMoviePlays: Long? = null,
    val totalDownloads: Long? = null,
    val unityRevenueUsd: Double? = null,
    val unityRevenueDeltaPct: Double? = null,
    val userActivitySeries: List<TimeSeriesPoint> = emptyList(),
    val revenueSeries: List<TimeSeriesPoint> = emptyList(),
    val heartbeatThresholdMinutes: Int = UnityConfig.HEARTBEAT_INACTIVITY_MINUTES,
    val dataNotes: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UserAnalytics(
    val totalRegisteredAccounts: Long? = null,
    val totalSignups: Long? = null,
    val newRegistrationsToday: Long? = null,
    val newRegistrationsWeek: Long? = null,
    val newRegistrationsMonth: Long? = null,
    val registrationGrowthPct: Double? = null,
    val totalUniqueLoginUsers: Long? = null,
    val totalLoginEvents: Long? = null,
    val dailyUniqueLoginUsers: Long? = null,
    val weeklyUniqueLoginUsers: Long? = null,
    val monthlyUniqueLoginUsers: Long? = null,
    val returningUsers: Long? = null,
    val failedLoginAttempts: Long? = null,
    val avgLoginFrequency: Double? = null,
    val lastSuccessfulLoginIso: String? = null,
    val dau: Long? = null,
    val wau: Long? = null,
    val mau: Long? = null,
    val currentlyActiveUsers: Long? = null,
    val returningActiveUsers: Long? = null,
    val newActiveUsers: Long? = null,
    val guestUsers: Long? = null,
    val registrationSeries: List<TimeSeriesPoint> = emptyList(),
    val loginSeries: List<TimeSeriesPoint> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UserDetailRecord(
    val internalUserId: String,
    val registeredAtIso: String? = null,
    val lastLoginIso: String? = null,
    val country: String? = null,
    val deviceType: String? = null,
    val appVersion: String? = null,
    val accountStatus: String? = null,
    val totalSessions: Long? = null,
    val totalMoviePlays: Long? = null,
    val totalDownloads: Long? = null,
    val lastActivityIso: String? = null,
)

@JsonClass(generateAdapter = true)
data class CountryMetric(
    val countryCode: String,
    val countryName: String,
    val regionGroup: String, // "East Africa", "Other Africa", "International"
    val totalUsers: Long? = null,
    val registeredUsers: Long? = null,
    val uniqueLoginUsers: Long? = null,
    val activeUsers: Long? = null,
    val newRegistrations: Long? = null,
    val movieViews: Long? = null,
    val downloads: Long? = null,
    val revenueUsd: Double? = null,
    val sharePct: Double? = null,
)

@JsonClass(generateAdapter = true)
data class DeviceMetric(
    val label: String,
    val category: String, // "manufacturer", "model", "android_version", "resolution", "language"
    val userCount: Long? = null,
    val sharePct: Double? = null,
)

@JsonClass(generateAdapter = true)
data class AppVersionMetric(
    val versionName: String,
    val versionCode: Int? = null,
    val userCount: Long? = null,
    val sharePct: Double? = null,
    val outdated: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class LiveActivityEvent(
    val id: String,
    val category: String, // "session", "app_open", "registration", "login", "movie_play", "search", "download", "error"
    val title: String,
    val detail: String,
    val countryCode: String? = null,
    val timestampIso: String,
    val platform: String = "APP", // "APP" or "WEB"
    val activeUsersCount: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class RealtimeCountryActive(
    val countryCode: String,
    val countryName: String,
    val activeUsers: Long,
)

data class RealtimePulseSnapshot(
    val totalActiveUsers: Long? = null,
    val appActiveUsers: Long? = null,
    val webActiveUsers: Long? = null,
    val countries: List<RealtimeCountryActive> = emptyList(),
    val events: List<LiveActivityEvent> = emptyList(),
    val minutesSeries: List<TimeSeriesPoint> = emptyList(),
    val fetchedAtEpochMs: Long? = null,
)

data class VisitorPeriodSummary(
    val todayUsers: Long? = null,
    val yesterdayUsers: Long? = null,
    val last7dUsers: Long? = null,
    val last30dUsers: Long? = null,
    val thisYearUsers: Long? = null,
    val updatedAtEpochMs: Long? = null,
)

@JsonClass(generateAdapter = true)
data class ContentPerformanceItem(
    val contentId: String,
    val tmdbId: String? = null,
    val title: String,
    val contentType: String, // "movie", "series", "episode", "short_drama"
    val language: String? = null,
    val country: String? = null,
    val opens: Long? = null,
    val plays: Long? = null,
    val completions: Long? = null,
    val abandonments: Long? = null,
    val playbackErrors: Long? = null,
    val avgWatchDurationSec: Long? = null,
    val milestone25Pct: Double? = null,
    val milestone50Pct: Double? = null,
    val milestone75Pct: Double? = null,
    val milestone100Pct: Double? = null,
)

@JsonClass(generateAdapter = true)
data class SearchQueryMetric(
    val query: String,
    val countryCode: String? = null,
    val totalSearches: Long? = null,
    val zeroResults: Boolean = false,
    val clicks: Long? = null,
    val playsFromSearch: Long? = null,
    val conversionPct: Double? = null,
)

@JsonClass(generateAdapter = true)
data class DownloadAnalytics(
    val totalAttempts: Long? = null,
    val successfulDownloads: Long? = null,
    val failedDownloads: Long? = null,
    val cancelledDownloads: Long? = null,
    val rewardedUnlocks: Long? = null,
    val successRatePct: Double? = null,
    val failureRatePct: Double? = null,
    val byCountry: List<CountryMetric> = emptyList(),
    val byContentType: List<DeviceMetric> = emptyList(),
    val byAppVersion: List<AppVersionMetric> = emptyList(),
    val topContent: List<ContentPerformanceItem> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RetentionMetrics(
    val dau: Long? = null,
    val wau: Long? = null,
    val mau: Long? = null,
    val stickinessRatioPct: Double? = null,
    val avgSessionsPerUser: Double? = null,
    val avgSessionDurationSec: Long? = null,
    val returningUsers: Long? = null,
    val newUsers: Long? = null,
    val d1RetentionPct: Double? = null,
    val d7RetentionPct: Double? = null,
    val d30RetentionPct: Double? = null,
    val cohortAvailable: Boolean = false,
    val cohortNote: String? = null,
    val trendSeries: List<TimeSeriesPoint> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UnityPlacementStat(
    val placementId: String,
    val format: String, // "Rewarded", "Interstitial", "Banner"
    val requests: Long? = null,
    val starts: Long? = null,
    val impressions: Long? = null,
    val revenueUsd: Double? = null,
    val ecpmUsd: Double? = null,
    val fillRatePct: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UnityMonetizationSummary(
    val gameId: String = UnityConfig.GAME_ID,
    val organizationCoreId: String = UnityConfig.ORGANIZATION_CORE_ID,
    val revenueTodayUsd: Double? = null,
    val revenueYesterdayUsd: Double? = null,
    val revenueLast7dUsd: Double? = null,
    val revenueLast30dUsd: Double? = null,
    val revenueThisMonthUsd: Double? = null,
    val revenueLastMonthUsd: Double? = null,
    val revenueThisYearUsd: Double? = null,
    val revenueAllTimeUsd: Double? = null,
    val totalRequests: Long? = null,
    val totalStarts: Long? = null,
    val totalImpressions: Long? = null,
    val observedEcpmUsd: Double? = null,
    val fillRatePct: Double? = null,
    val arpuUsd: Double? = null,
    val forecastMonthUsd: Double? = null,
    val placements: List<UnityPlacementStat> = defaultPlacements(),
    val dailyRevenueSeries: List<TimeSeriesPoint> = emptyList(),
    val byCountry: List<CountryMetric> = emptyList(),
    val apiConfigured: Boolean = false,
) {
    companion object {
        fun defaultPlacements(): List<UnityPlacementStat> = listOf(
            UnityPlacementStat(UnityConfig.PLACEMENT_REWARDED, "Rewarded"),
            UnityPlacementStat(UnityConfig.PLACEMENT_INTERSTITIAL, "Interstitial"),
            UnityPlacementStat(UnityConfig.PLACEMENT_BANNER, "Banner"),
        )
    }
}

@JsonClass(generateAdapter = true)
data class TechnicalHealthMetrics(
    val totalCrashes: Long? = null,
    val crashFreeUsersPct: Double? = null,
    val crashFreeSessionsPct: Double? = null,
    val playbackErrors: Long? = null,
    val apiErrors: Long? = null,
    val networkFailures: Long? = null,
    val byAppVersion: List<AppVersionMetric> = emptyList(),
    val byDevice: List<DeviceMetric> = emptyList(),
    val crashlyticsConnected: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class HealthPingResponse(
    val status: String? = null,
    val version: String? = null,
    val firebaseAdminConnected: Boolean = false,
    val ga4Connected: Boolean = false,
    val unityStatsConnected: Boolean = false,
    val crashlyticsConnected: Boolean = false,
    val lastSyncEpochMs: Long? = null,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class SyncResponse(
    val ok: Boolean = false,
    val syncedAtEpochMs: Long? = null,
    val message: String? = null,
)

data class ExchangeRateConfig(
    val usdToTzsRate: Double = 2620.0,
    val updatedDateIso: String = "Manual — not set",
    val sourceLabel: String = "Owner manual entry",
)

data class BackendSettings(
    val backendBaseUrl: String = "",
    val adminBearerToken: String = "",
    val directUnityApiKey: String = "",
    val directGa4PropertyId: String = "553290538",
    val directServiceAccountJson: String = "",
    val directServiceAccountEmail: String = "",
    val autoRefreshSeconds: Int = 60,
    val dataRetentionDays: Int = 365,
    val exchangeRate: ExchangeRateConfig = ExchangeRateConfig(),
    val lastSyncEpochMs: Long? = null,
    val defaultDateRange: DateRangeFilter = DateRangeFilter.LAST_30D,
)

data class DashboardSnapshot(
    val range: DateRangeFilter = DateRangeFilter.LAST_30D,
    val customStartDateIso: String? = null,
    val customEndDateIso: String? = null,
    val overview: OverviewMetrics = OverviewMetrics(),
    val users: UserAnalytics = UserAnalytics(),
    val countries: List<CountryMetric> = defaultPriorityCountries(),
    val devices: List<DeviceMetric> = emptyList(),
    val appVersions: List<AppVersionMetric> = emptyList(),
    val liveEvents: List<LiveActivityEvent> = emptyList(),
    val realtimeCountries: List<RealtimeCountryActive> = emptyList(),
    val webRealtimeCountries: List<RealtimeCountryActive> = emptyList(),
    val realtimeMinutesSeries: List<TimeSeriesPoint> = emptyList(),
    val visitorPeriods: VisitorPeriodSummary = VisitorPeriodSummary(),
    val content: List<ContentPerformanceItem> = emptyList(),
    val searches: List<SearchQueryMetric> = emptyList(),
    val downloads: DownloadAnalytics = DownloadAnalytics(),
    val retention: RetentionMetrics = RetentionMetrics(),
    val unity: UnityMonetizationSummary = UnityMonetizationSummary(),
    val adsterra: AdsterraMonetizationSummary = AdsterraMonetizationSummary(),
    val harakaPay: HarakaPaySummary = HarakaPaySummary(),
    val gitHubReleases: GitHubReleasesSummary = GitHubReleasesSummary(),
    val website: WebsiteAnalyticsSummary = WebsiteAnalyticsSummary(),
    val technicalHealth: TechnicalHealthMetrics = TechnicalHealthMetrics(),
    val integrations: List<IntegrationSource> = defaultIntegrations(),
    val isBackendReachable: Boolean = false,
    val lastError: String? = null,
    val lastUpdatedEpochMs: Long? = null,
) {
    companion object {
        fun defaultPriorityCountries(): List<CountryMetric> = listOf(
            CountryMetric("TZ", "Tanzania", "East Africa"),
            CountryMetric("KE", "Kenya", "East Africa"),
            CountryMetric("UG", "Uganda", "East Africa"),
            CountryMetric("AF", "Other Africa", "Other Africa"),
            CountryMetric("INTL", "International", "International"),
        )

        fun defaultIntegrations(): List<IntegrationSource> = listOf(
            IntegrationSource(
                id = "backend_api",
                name = "Nelytics Secure Backend",
                status = SourceStatus.NOT_CONFIGURED,
                summary = "HTTPS API gateway for all NeliPlay telemetry & monetization",
                missingRequirement = "Enter your deployed HTTPS backend URL & Admin token in Settings.",
            ),
            IntegrationSource(
                id = "firebase_admin",
                name = "Firebase Admin SDK (NeliPlay Auth)",
                status = SourceStatus.NOT_CONFIGURED,
                summary = "Reads registered accounts from com.nelitv.app safely server-side",
                missingRequirement = "Configure service account credentials on backend (.env), never inside APK.",
            ),
            IntegrationSource(
                id = "ga4_data_api",
                name = "GA4 Data API",
                status = SourceStatus.NOT_CONFIGURED,
                summary = "App activity, sessions, countries, devices, content & downloads",
                missingRequirement = "Grant service account Viewer access on NeliPlay's GA4 property.",
            ),
            IntegrationSource(
                id = "unity_stats",
                name = "Unity Monetization Stats API",
                status = SourceStatus.NOT_CONFIGURED,
                summary = "Game ID ${UnityConfig.GAME_ID} • Org ${UnityConfig.ORGANIZATION_CORE_ID}",
                missingRequirement = "Store Unity Stats API key in backend secrets only.",
            ),
            IntegrationSource(
                id = "crashlytics",
                name = "Firebase Crashlytics",
                status = SourceStatus.NOT_CONFIGURED,
                summary = "Crashes, crash-free users, crash-free sessions & error clusters",
                missingRequirement = "Enable Crashlytics export to BigQuery or backend API.",
            ),
        )
    }
}
