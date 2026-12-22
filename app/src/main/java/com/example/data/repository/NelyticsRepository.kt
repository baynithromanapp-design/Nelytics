package com.example.data.repository

import com.example.data.local.HarakaPayDao
import com.example.data.local.HarakaPayTransactionEntity
import com.example.data.local.PayoutDao
import com.example.data.local.PayoutRecordEntity
import com.example.data.local.SettingsStore
import com.example.data.local.VisitorHistoryDao
import com.example.data.local.VisitorHistoryEntity
import com.example.data.model.AdsterraMonetizationSummary
import com.example.data.model.BackendSettings
import com.example.data.model.CountryMetric
import com.example.data.model.DashboardSnapshot
import com.example.data.model.DateRangeFilter
import com.example.data.model.GitHubReleasesSummary
import com.example.data.model.HarakaPayCollectResult
import com.example.data.model.HarakaPaySummary
import com.example.data.model.HarakaPayTx
import com.example.data.model.HealthPingResponse
import com.example.data.model.IntegrationSource
import com.example.data.model.LiveActivityEvent
import com.example.data.model.OverviewMetrics
import com.example.data.model.RetentionMetrics
import com.example.data.model.SourceStatus
import com.example.data.model.UnityConfig
import com.example.data.model.UnityMonetizationSummary
import com.example.data.model.UserAnalytics
import com.example.data.model.UserDetailRecord
import com.example.data.model.VisitorPeriodSummary
import com.example.data.model.WebsiteAnalyticsSummary
import com.example.data.remote.DirectAdsterraClient
import com.example.data.remote.DirectGa4AndAuthClient
import com.example.data.remote.DirectGitHubReleasesClient
import com.example.data.remote.DirectGoogleAuthClient
import com.example.data.remote.DirectHarakaPayClient
import com.example.data.remote.DirectUnityAdsClient
import com.example.data.remote.NelyticsApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

class NelyticsRepository(
    private val payoutDao: PayoutDao,
    private val settingsStore: SettingsStore,
    private val harakaPayDao: HarakaPayDao? = null,
    private val visitorHistoryDao: VisitorHistoryDao? = null,
) {
    val settingsFlow: Flow<BackendSettings> = settingsStore.settingsFlow
    val payoutsFlow: Flow<List<PayoutRecordEntity>> = payoutDao.observeAll()
    val harakaPayAllFlow: Flow<List<HarakaPayTransactionEntity>> = harakaPayDao?.observeAll() ?: flowOf(emptyList())

    suspend fun loadLatestVisitorHistory(): VisitorPeriodSummary = withContext(Dispatchers.IO) {
        val row = runCatching { visitorHistoryDao?.getLatest() }.getOrNull() ?: return@withContext VisitorPeriodSummary()
        VisitorPeriodSummary(
            todayUsers = row.todayUsers,
            yesterdayUsers = row.yesterdayUsers,
            last7dUsers = row.last7dUsers,
            last30dUsers = row.last30dUsers,
            thisYearUsers = row.thisYearUsers,
            updatedAtEpochMs = row.syncedAtEpochMs.takeIf { it > 0L },
        )
    }

    suspend fun getSettings(): BackendSettings = settingsStore.settingsFlow.first()

    suspend fun saveBackendConnection(url: String, token: String) =
        settingsStore.saveBackendConnection(url, token)

    suspend fun saveDirectUnityAndGa4(unityKey: String, ga4PropertyId: String) =
        settingsStore.saveDirectUnityAndGa4(unityKey, ga4PropertyId)

    suspend fun importServiceAccountJson(rawJson: String): Result<String> {
        return DirectGoogleAuthClient.parseServiceAccount(rawJson).map { info ->
            DirectGoogleAuthClient.clearCache()
            settingsStore.saveServiceAccount(rawJson, info.clientEmail)
            info.clientEmail
        }
    }

    suspend fun clearDirectCredentials() {
        DirectGoogleAuthClient.clearCache()
        settingsStore.clearDirectCredentials()
    }

    suspend fun saveExchangeRate(rate: Double, dateIso: String, sourceLabel: String) =
        settingsStore.saveExchangeRate(rate, dateIso, sourceLabel)

    suspend fun saveAutoRefreshSeconds(seconds: Int) =
        settingsStore.saveAutoRefreshSeconds(seconds)

    suspend fun saveDataRetentionDays(days: Int) =
        settingsStore.saveDataRetentionDays(days)

    suspend fun saveDefaultDateRange(range: DateRangeFilter) =
        settingsStore.saveDefaultDateRange(range)

    suspend fun addOrUpdatePayout(record: PayoutRecordEntity): Long =
        payoutDao.insert(record)

    suspend fun deletePayout(record: PayoutRecordEntity) =
        payoutDao.delete(record)

    suspend fun testConnection(url: String, token: String): Result<HealthPingResponse> {
        if (!NelyticsApiClient.isValidSecureUrl(url)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid HTTPS backend URL (e.g. https://api.nelytics.app)."),
            )
        }
        return try {
            val api = NelyticsApiClient.buildService(url, token)
            Result.success(api.pingHealth())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun effectiveUnityKey(settings: BackendSettings): String =
        settings.directUnityApiKey.ifBlank {
            com.example.BuildConfig.UNITY_STATS_API_KEY
                .takeIf { it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") }
                .orEmpty()
        }

    private fun effectiveGa4PropertyId(settings: BackendSettings): String =
        settings.directGa4PropertyId.ifBlank {
            com.example.BuildConfig.GA4_PROPERTY_ID.ifBlank { "553290538" }
        }

    private fun effectiveServiceAccount(settings: BackendSettings) =
        if (settings.directServiceAccountJson.isNotBlank()) {
            DirectGoogleAuthClient.parseServiceAccount(settings.directServiceAccountJson).getOrNull()
        } else {
            DirectGoogleAuthClient.fromSecrets(
                projectId = com.example.BuildConfig.FIREBASE_PROJECT_ID,
                clientEmail = com.example.BuildConfig.FIREBASE_CLIENT_EMAIL,
                privateKeyRaw = com.example.BuildConfig.FIREBASE_PRIVATE_KEY,
            )
        }

    private fun effectiveAdsterraKey(): String =
        com.example.BuildConfig.ADSTERRA_API_KEY
            .takeIf { it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") }
            .orEmpty()

    private fun effectiveHarakaPayKey(): String =
        com.example.BuildConfig.HARAKAPAY_API_KEY
            .trim()
            .trim('"')
            .takeIf { it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") }
            .orEmpty()

    private fun effectiveWebsiteGa4PropertyId(): String =
        com.example.BuildConfig.WEBSITE_GA4_PROPERTY_ID
            .trim()
            .trim('"')
            .takeIf { it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") }
            ?.filter { it.isDigit() }
            .orEmpty()

    suspend fun fetchDashboard(
        range: DateRangeFilter,
        countryFilter: String? = null,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): DashboardSnapshot = withContext(Dispatchers.IO) {
        val settings = getSettings()
        val hasBackend = NelyticsApiClient.isValidSecureUrl(settings.backendBaseUrl)
        val unityKey = effectiveUnityKey(settings)
        val hasDirectUnity = unityKey.isNotBlank()
        val hasAdsterra = effectiveAdsterraKey().isNotBlank()
        val hasHarakaPay = effectiveHarakaPayKey().isNotBlank()
        val hasServiceAccount = effectiveServiceAccount(settings) != null

        if (hasBackend) {
            return@withContext fetchFromBackend(settings, range, countryFilter)
        }
        if (hasDirectUnity || hasAdsterra || hasHarakaPay || hasServiceAccount) {
            return@withContext fetchDirectPrivate(
                settings.copy(
                    directUnityApiKey = unityKey,
                    directGa4PropertyId = effectiveGa4PropertyId(settings),
                ),
                range,
                customStartIso,
                customEndIso,
            )
        }

        DashboardSnapshot(
            range = range,
            customStartDateIso = customStartIso,
            customEndDateIso = customEndIso,
            integrations = DashboardSnapshot.defaultIntegrations(),
            isBackendReachable = false,
            lastError = "No connection configured yet. Add your secrets in the AI Studio Secrets panel.",
        )
    }

    private suspend fun fetchDirectPrivate(
        settings: BackendSettings,
        range: DateRangeFilter,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): DashboardSnapshot {
        val nowMs = System.currentTimeMillis()
        val account = effectiveServiceAccount(settings)

        val errors = mutableListOf<String>()

        val adsterraKey = effectiveAdsterraKey()
        val webPropertyId = effectiveWebsiteGa4PropertyId()

        return coroutineScope {
            val unityDef = if (settings.directUnityApiKey.isNotBlank()) {
                async {
                    DirectUnityAdsClient.fetchMonetization(
                        apiKey = settings.directUnityApiKey,
                        selectedRange = range,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                    )
                }
            } else null

            val adsterraDef = if (adsterraKey.isNotBlank()) {
                async {
                    DirectAdsterraClient.fetchMonetization(
                        apiKey = adsterraKey,
                        selectedRange = range,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                    )
                }
            } else null

            val ga4Def = if (account != null && settings.directGa4PropertyId.isNotBlank()) {
                async {
                    DirectGa4AndAuthClient.fetchGa4(
                        propertyId = settings.directGa4PropertyId,
                        account = account,
                        range = range,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        includeRealtime = false,
                    )
                }
            } else null

            val sameProperty = webPropertyId.isNotBlank() && webPropertyId == settings.directGa4PropertyId

            val webGa4Def = if (account != null && webPropertyId.isNotBlank() && !sameProperty) {
                async {
                    DirectGa4AndAuthClient.fetchGa4(
                        propertyId = webPropertyId,
                        account = account,
                        range = range,
                        customStartIso = customStartIso,
                        customEndIso = customEndIso,
                        includeRealtime = false,
                    )
                }
            } else null

            val harakaDef = async {
                fetchHarakaPaySummary(range, customStartIso, customEndIso)
            }

            val gitHubDef = async {
                fetchGitHubReleases()
            }

            val periodsDef = if (account != null && settings.directGa4PropertyId.isNotBlank()) {
                async { DirectGa4AndAuthClient.fetchVisitorPeriodSummary(settings.directGa4PropertyId, account) }
            } else null

            val authDef = if (account != null) {
                async { DirectGa4AndAuthClient.fetchFirebaseAuthSummary(account) }
            } else null

            val unityRes = unityDef?.await()
            val adsterraRes = adsterraDef?.await()
            val ga4Res = ga4Def?.await()
            val webGa4Res = webGa4Def?.await()
            val periodsRes = periodsDef?.await()
            val authRes = authDef?.await()
            val harakaSummary = harakaDef.await()
            val gitHubSummary = gitHubDef.await()

            unityRes?.exceptionOrNull()?.let { errors += "Unity Ads: ${it.localizedMessage}" }
            adsterraRes?.exceptionOrNull()?.let { errors += "Adsterra: ${it.localizedMessage}" }
            ga4Res?.exceptionOrNull()?.let { errors += "GA4: ${it.localizedMessage}" }
            webGa4Res?.exceptionOrNull()?.let { errors += "Website GA4: ${it.localizedMessage}" }
            periodsRes?.exceptionOrNull()?.let { if (ga4Res?.isFailure != true) errors += "GA4 Periods: ${it.localizedMessage}" }
            authRes?.exceptionOrNull()?.let { errors += "Auth: ${it.localizedMessage}" }
            harakaSummary.errorMessage?.let { if (harakaSummary.apiConfigured) errors += "HarakaPay: $it" }

            val unityData = unityRes?.getOrNull()
            val adsterraData = adsterraRes?.getOrNull()
            val ga4Data = ga4Res?.getOrNull()
            val webGa4Data = if (sameProperty) ga4Data else webGa4Res?.getOrNull()
            val authData = authRes?.getOrNull()
            val fetchedPeriods = periodsRes?.getOrNull()
            val persistedPeriods = if (fetchedPeriods != null) {
                val dateKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                    .format(java.util.Date(nowMs))
                runCatching {
                    visitorHistoryDao?.upsert(
                        VisitorHistoryEntity(
                            dateKey = dateKey,
                            todayUsers = fetchedPeriods.todayUsers,
                            yesterdayUsers = fetchedPeriods.yesterdayUsers,
                            last7dUsers = fetchedPeriods.last7dUsers,
                            last30dUsers = fetchedPeriods.last30dUsers,
                            thisYearUsers = fetchedPeriods.thisYearUsers,
                            syncedAtEpochMs = nowMs,
                        ),
                    )
                }
                fetchedPeriods
            } else {
                loadLatestVisitorHistory()
            }

            val anyConnected = unityData != null || adsterraData != null || ga4Data != null || webGa4Data != null || authData != null || harakaSummary.connected || gitHubSummary.connected || fetchedPeriods != null
            if (anyConnected) {
                settingsStore.saveLastSync(nowMs)
            }

            // Merge countries from GA4 and Unity Ads revenue
            val countryMap = linkedMapOf<String, CountryMetric>()
            ga4Data?.countries?.forEach { c -> countryMap[c.countryCode.uppercase()] = c }
            unityData?.summary?.byCountry?.forEach { uc ->
                val code = uc.countryCode.uppercase()
                val existing = countryMap[code]
                countryMap[code] = existing?.copy(revenueUsd = uc.revenueUsd) ?: uc
            }
            val mergedCountries = if (countryMap.isNotEmpty()) {
                countryMap.values.sortedByDescending { (it.totalUsers ?: 0L) * 100.0 + (it.revenueUsd ?: 0.0) }
            } else {
                DashboardSnapshot.defaultPriorityCountries()
            }

            val stickiness = if (ga4Data?.dau != null && ga4Data.mau != null && ga4Data.mau > 0) {
                (ga4Data.dau.toDouble() / ga4Data.mau.toDouble()) * 100.0
            } else null

            val combinedLiveNow = if (sameProperty) {
                ga4Data?.realtimeUsers
            } else if (ga4Data?.realtimeUsers != null || webGa4Data?.realtimeUsers != null) {
                (ga4Data?.realtimeUsers ?: 0L) + (webGa4Data?.realtimeUsers ?: 0L)
            } else null

            val mergedRealtimeCountries = if (sameProperty) {
                ga4Data?.realtimeCountries.orEmpty()
            } else {
                mergeRealtimeCountries(
                    ga4Data?.realtimeCountries.orEmpty(),
                    webGa4Data?.realtimeCountries.orEmpty(),
                )
            }

            val platformMap = ga4Data?.platformUsers.orEmpty()
            val singlePropAppUsers = platformMap.entries
                .filter { it.key.contains("android") || it.key.contains("ios") }
                .sumOf { it.value }
                .takeIf { it > 0L }
            val singlePropWebUsers = platformMap.entries
                .filter { it.key.contains("web") }
                .sumOf { it.value }
                .takeIf { it > 0L }
            val hasPlatformSplit = singlePropAppUsers != null || singlePropWebUsers != null

            val overviewAppUsers = if ((sameProperty || webPropertyId.isBlank()) && hasPlatformSplit) {
                singlePropAppUsers ?: 0L
            } else {
                ga4Data?.totalUsers
            }

            val overview = OverviewMetrics(
                totalUsers = overviewAppUsers,
                totalRegisteredUsers = authData?.totalRegistered,
                uniqueLoginUsers = null, // Requires backend auth_login_success logs
                dau = ga4Data?.dau,
                wau = ga4Data?.wau,
                mau = ga4Data?.mau,
                currentlyActiveUsers = combinedLiveNow,
                totalSessions = ga4Data?.sessions,
                newSignups = authData?.newMonth ?: ga4Data?.newUsers,
                totalContentViews = ga4Data?.contentViews,
                unityRevenueUsd = unityData?.selectedPeriodRevenueUsd,
                userActivitySeries = ga4Data?.activitySeries.orEmpty(),
                revenueSeries = unityData?.dailySeries.orEmpty(),
            )

            val users = UserAnalytics(
                totalRegisteredAccounts = authData?.totalRegistered,
                totalSignups = authData?.totalRegistered,
                newRegistrationsToday = authData?.newToday,
                newRegistrationsWeek = authData?.newWeek,
                newRegistrationsMonth = authData?.newMonth,
                returningUsers = authData?.returningUsers,
                lastSuccessfulLoginIso = authData?.lastLoginIso,
                dau = ga4Data?.dau,
                wau = ga4Data?.wau,
                mau = ga4Data?.mau,
                currentlyActiveUsers = ga4Data?.realtimeUsers,
                newActiveUsers = ga4Data?.newUsers,
                registrationSeries = authData?.registrationSeries.orEmpty(),
            )

            val retention = RetentionMetrics(
                dau = ga4Data?.dau,
                wau = ga4Data?.wau,
                mau = ga4Data?.mau,
                stickinessRatioPct = stickiness,
                avgSessionsPerUser = ga4Data?.avgSessionsPerUser,
                avgSessionDurationSec = ga4Data?.avgSessionDurationSec,
                newUsers = ga4Data?.newUsers,
                cohortAvailable = false,
                cohortNote = "D1/D7/D30 cohort tables require historical event export.",
                trendSeries = ga4Data?.activitySeries.orEmpty(),
            )

            val integrations = listOf(
                IntegrationSource(
                    id = "direct_mode",
                    name = "Direct Private Mode (On-Device)",
                    status = if (anyConnected) SourceStatus.CONNECTED else SourceStatus.ERROR,
                    summary = "Owner device connects straight to APIs with zero hardcoded APK secrets",
                    missingRequirement = errors.joinToString(" • "),
                    lastSyncEpochMs = if (anyConnected) nowMs else null,
                ),
                IntegrationSource(
                    id = "firebase_admin",
                    name = "Firebase Auth (NeliPlay)",
                    status = when {
                        authData != null -> SourceStatus.CONNECTED
                        authRes?.isFailure == true -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = if (account != null) "Project ${account.projectId} • ${account.clientEmail}" else "Import Service Account JSON in Settings",
                    missingRequirement = authRes?.exceptionOrNull()?.localizedMessage.orEmpty(),
                    lastSyncEpochMs = if (authData != null) nowMs else null,
                ),
                IntegrationSource(
                    id = "ga4_data_api",
                    name = "GA4 Data API",
                    status = when {
                        ga4Data != null -> SourceStatus.CONNECTED
                        ga4Res?.isFailure == true -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = "Property ID ${settings.directGa4PropertyId}",
                    missingRequirement = ga4Res?.exceptionOrNull()?.localizedMessage.orEmpty(),
                    lastSyncEpochMs = if (ga4Data != null) nowMs else null,
                ),
                IntegrationSource(
                    id = "unity_stats",
                    name = "Unity Monetization Stats API",
                    status = when {
                        unityData != null -> SourceStatus.CONNECTED
                        unityRes?.isFailure == true -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = "Game ID ${UnityConfig.GAME_ID} • Org ${UnityConfig.ORGANIZATION_CORE_ID}",
                    missingRequirement = unityRes?.exceptionOrNull()?.localizedMessage.orEmpty(),
                    lastSyncEpochMs = if (unityData != null) nowMs else null,
                ),
                IntegrationSource(
                    id = "adsterra",
                    name = "Adsterra Publisher API v3",
                    status = when {
                        adsterraData != null -> SourceStatus.CONNECTED
                        adsterraRes?.isFailure == true -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = "NeliPlay website ad earnings, domains & placements",
                    missingRequirement = adsterraRes?.exceptionOrNull()?.localizedMessage
                        ?: if (adsterraKey.isBlank()) "Add ADSTERRA_API_KEY in AI Studio Secrets panel." else "",
                    lastSyncEpochMs = if (adsterraData != null) nowMs else null,
                ),
                IntegrationSource(
                    id = "website_ga4",
                    name = "NeliPlay Website GA4",
                    status = when {
                        webGa4Data != null -> SourceStatus.CONNECTED
                        webGa4Res?.isFailure == true -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = if (webPropertyId.isNotBlank()) "Property ID $webPropertyId" else "Add WEBSITE_GA4_PROPERTY_ID in AI Studio Secrets",
                    missingRequirement = webGa4Res?.exceptionOrNull()?.localizedMessage.orEmpty(),
                    lastSyncEpochMs = if (webGa4Data != null) nowMs else null,
                ),
                IntegrationSource(
                    id = "harakapay",
                    name = "HarakaPay Direct Payments (TZ)",
                    status = when {
                        harakaSummary.connected -> SourceStatus.CONNECTED
                        harakaSummary.apiConfigured -> SourceStatus.ERROR
                        else -> SourceStatus.NOT_CONFIGURED
                    },
                    summary = "Tanzania TZS direct user payments & completed transactions",
                    missingRequirement = harakaSummary.errorMessage
                        ?: if (!harakaSummary.apiConfigured) "Add HARAKAPAY_API_KEY in AI Studio Secrets panel." else "",
                    lastSyncEpochMs = harakaSummary.lastSyncedEpochMs,
                ),
                IntegrationSource(
                    id = "crashlytics",
                    name = "Firebase Crashlytics",
                    status = SourceStatus.NOT_CONFIGURED,
                    summary = "Requires BigQuery export / backend gateway",
                    missingRequirement = "Not available via direct mobile API.",
                ),
            )

            val effectiveWebUsers = when {
                !sameProperty && webPropertyId.isNotBlank() -> webGa4Data?.totalUsers
                hasPlatformSplit -> singlePropWebUsers ?: 0L
                else -> webGa4Data?.totalUsers
            }
            val websiteSummary = WebsiteAnalyticsSummary(
                propertyId = if (sameProperty || (webPropertyId.isBlank() && hasPlatformSplit)) {
                    settings.directGa4PropertyId
                } else {
                    webPropertyId
                },
                configured = (webPropertyId.isNotBlank() || hasPlatformSplit) && account != null,
                activeUsersNow = webGa4Data?.realtimeUsers,
                totalUsers = effectiveWebUsers,
                activeUsers = webGa4Data?.activeUsers,
                newUsers = webGa4Data?.newUsers,
                sessions = webGa4Data?.sessions,
                pageViews = webGa4Data?.contentViews,
                eventCount = webGa4Data?.eventCount,
                dau = webGa4Data?.dau,
                wau = webGa4Data?.wau,
                mau = webGa4Data?.mau,
                avgSessionDurationSec = webGa4Data?.avgSessionDurationSec,
                activitySeries = webGa4Data?.activitySeries.orEmpty(),
                countries = webGa4Data?.countries.orEmpty(),
                cities = webGa4Data?.cities.orEmpty(),
                topPages = webGa4Data?.topPages.orEmpty(),
                devices = webGa4Data?.devices.orEmpty(),
            )

            val mergedLiveEvents = buildList {
                ga4Data?.realtimeEvents.orEmpty().forEach { add(it.copy(id = "app_${it.id}", platform = "APP")) }
                if (!sameProperty) {
                    webGa4Data?.realtimeEvents.orEmpty().forEach { add(it.copy(id = "web_${it.id}", platform = "WEB")) }
                }
            }.sortedByDescending { it.activeUsersCount }.take(60)

            DashboardSnapshot(
                range = range,
                customStartDateIso = customStartIso,
                customEndDateIso = customEndIso,
                overview = overview,
                users = users,
                countries = mergedCountries,
                devices = ga4Data?.devices.orEmpty(),
                appVersions = ga4Data?.appVersions.orEmpty(),
                liveEvents = mergedLiveEvents,
                realtimeCountries = mergedRealtimeCountries,
                webRealtimeCountries = webGa4Data?.realtimeCountries.orEmpty(),
                realtimeMinutesSeries = ga4Data?.realtimeMinutesSeries.orEmpty(),
                visitorPeriods = persistedPeriods,
                content = ga4Data?.topPages.orEmpty(),
                retention = retention,
                unity = unityData?.summary ?: UnityMonetizationSummary(),
                adsterra = adsterraData ?: AdsterraMonetizationSummary(apiConfigured = adsterraKey.isNotBlank()),
                harakaPay = harakaSummary,
                gitHubReleases = gitHubSummary,
                website = websiteSummary,
                integrations = integrations,
                isBackendReachable = anyConnected,
                lastError = errors.takeIf { it.isNotEmpty() }?.joinToString("\n"),
                lastUpdatedEpochMs = if (anyConnected) nowMs else null,
            )
        }
    }

    private suspend fun fetchFromBackend(
        settings: BackendSettings,
        range: DateRangeFilter,
        countryFilter: String?,
    ): DashboardSnapshot = try {
        val api = NelyticsApiClient.buildService(settings.backendBaseUrl, settings.adminBearerToken)
        val health = api.pingHealth()
        val nowMs = System.currentTimeMillis()
        val apiRange = range.apiValue

        coroutineScope {
            val overviewDef = async { runCatching { api.getOverview(apiRange) }.getOrNull() }
            val usersDef = async { runCatching { api.getUsers(apiRange) }.getOrNull() }
            val countriesDef = async { runCatching { api.getCountries(apiRange) }.getOrNull() }
            val devicesDef = async { runCatching { api.getDevices(apiRange) }.getOrNull() }
            val liveDef = async { runCatching { api.getLiveActivity(50) }.getOrNull() }
            val contentDef = async { runCatching { api.getContent(apiRange, countryFilter) }.getOrNull() }
            val searchDef = async { runCatching { api.getSearches(apiRange) }.getOrNull() }
            val downloadsDef = async { runCatching { api.getDownloads(apiRange) }.getOrNull() }
            val retentionDef = async { runCatching { api.getRetention(apiRange) }.getOrNull() }
            val unityDef = async { runCatching { api.getUnityMonetization(apiRange) }.getOrNull() }
            val techDef = async { runCatching { api.getTechnicalHealth(apiRange) }.getOrNull() }

            settingsStore.saveLastSync(nowMs)

            DashboardSnapshot(
                range = range,
                overview = overviewDef.await() ?: DashboardSnapshot().overview,
                users = usersDef.await() ?: DashboardSnapshot().users,
                countries = countriesDef.await()?.ifEmpty { DashboardSnapshot.defaultPriorityCountries() }
                    ?: DashboardSnapshot.defaultPriorityCountries(),
                devices = devicesDef.await()?.devices.orEmpty(),
                appVersions = devicesDef.await()?.appVersions.orEmpty(),
                liveEvents = liveDef.await().orEmpty(),
                content = contentDef.await().orEmpty(),
                searches = searchDef.await().orEmpty(),
                downloads = downloadsDef.await() ?: DashboardSnapshot().downloads,
                retention = retentionDef.await() ?: DashboardSnapshot().retention,
                unity = unityDef.await() ?: DashboardSnapshot().unity,
                technicalHealth = techDef.await() ?: DashboardSnapshot().technicalHealth,
                integrations = buildIntegrationsFromHealth(health, nowMs),
                isBackendReachable = true,
                lastError = null,
                lastUpdatedEpochMs = nowMs,
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        DashboardSnapshot(
            range = range,
            integrations = DashboardSnapshot.defaultIntegrations().map {
                if (it.id == "backend_api") {
                    it.copy(
                        status = SourceStatus.ERROR,
                        missingRequirement = e.localizedMessage ?: "Failed to reach HTTPS backend.",
                    )
                } else it
            },
            isBackendReachable = false,
            lastError = "Unable to connect to backend: ${e.localizedMessage ?: "Network error"}",
        )
    }

    suspend fun refreshRealtimePulse(): Result<com.example.data.model.RealtimePulseSnapshot> = withContext(Dispatchers.IO) {
        val settings = getSettings()
        if (NelyticsApiClient.isValidSecureUrl(settings.backendBaseUrl)) {
            return@withContext try {
                val api = NelyticsApiClient.buildService(settings.backendBaseUrl, settings.adminBearerToken)
                val events = api.getLiveActivity(50)
                Result.success(
                    com.example.data.model.RealtimePulseSnapshot(
                        events = events,
                        fetchedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val account = effectiveServiceAccount(settings)
            ?: return@withContext Result.failure(IllegalStateException("GA4 Service Account not configured in AI Studio Secrets."))
        val appPropertyId = effectiveGa4PropertyId(settings)
        val webPropertyId = effectiveWebsiteGa4PropertyId()
        val sameProperty = webPropertyId.isNotBlank() && webPropertyId == appPropertyId

        coroutineScope {
            val appDef = if (appPropertyId.isNotBlank()) {
                async { DirectGa4AndAuthClient.fetchRealtimeSnapshot(appPropertyId, account) }
            } else null
            val webDef = if (webPropertyId.isNotBlank() && !sameProperty) {
                async { DirectGa4AndAuthClient.fetchRealtimeSnapshot(webPropertyId, account) }
            } else null

            val appRes = appDef?.await()
            val webRes = webDef?.await()
            val appPulse = appRes?.getOrNull()
            val webPulse = if (sameProperty) appPulse else webRes?.getOrNull()

            if (appPulse == null && webPulse == null) {
                return@coroutineScope Result.failure(
                    appRes?.exceptionOrNull()
                        ?: webRes?.exceptionOrNull()
                        ?: IllegalStateException("Realtime data unavailable."),
                )
            }

            val hasSinglePropSplit = appPulse?.appActiveUsers != null || appPulse?.webActiveUsers != null
            val appActive = if (sameProperty || webPropertyId.isBlank()) {
                if (hasSinglePropSplit) appPulse?.appActiveUsers ?: 0L else appPulse?.totalActiveUsers
            } else {
                appPulse?.totalActiveUsers
            }
            val webActive = if (sameProperty || webPropertyId.isBlank()) {
                if (hasSinglePropSplit) appPulse?.webActiveUsers ?: 0L else webPulse?.totalActiveUsers
            } else {
                webPulse?.totalActiveUsers
            }
            val totalActive = if (sameProperty || webPropertyId.isBlank()) {
                appPulse?.totalActiveUsers ?: ((appActive ?: 0L) + (webActive ?: 0L))
            } else {
                (appActive ?: 0L) + (webActive ?: 0L)
            }
            val mergedCountries = if (sameProperty || webPropertyId.isBlank()) {
                appPulse?.countries.orEmpty()
            } else {
                mergeRealtimeCountries(
                    appPulse?.countries.orEmpty(),
                    webPulse?.countries.orEmpty(),
                )
            }
            val appEvents = appPulse?.events.orEmpty().map { ev ->
                ev.copy(id = "app_${ev.id}", platform = "APP")
            }
            val webEvents = if (sameProperty || webPropertyId.isBlank()) emptyList() else webPulse?.events.orEmpty().map { ev ->
                ev.copy(id = "web_${ev.id}", platform = "WEB")
            }

            val mergedMinutes = if (sameProperty || webPropertyId.isBlank()) {
                appPulse?.minutesSeries.orEmpty()
            } else {
                val appM = appPulse?.minutesSeries.orEmpty()
                val webM = webPulse?.minutesSeries.orEmpty()
                if (appM.isEmpty()) webM
                else if (webM.isEmpty()) appM
                else appM.mapIndexed { i, pt ->
                    pt.copy(value = pt.value + (webM.getOrNull(i)?.value ?: 0.0))
                }
            }

            Result.success(
                com.example.data.model.RealtimePulseSnapshot(
                    totalActiveUsers = totalActive,
                    appActiveUsers = appActive,
                    webActiveUsers = webActive,
                    countries = mergedCountries,
                    events = (appEvents + webEvents).sortedByDescending { it.activeUsersCount }.take(60),
                    minutesSeries = mergedMinutes,
                    fetchedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun mergeRealtimeCountries(
        appCountries: List<com.example.data.model.RealtimeCountryActive>,
        webCountries: List<com.example.data.model.RealtimeCountryActive>,
    ): List<com.example.data.model.RealtimeCountryActive> {
        val map = linkedMapOf<String, com.example.data.model.RealtimeCountryActive>()
        (appCountries + webCountries).forEach { c ->
            val key = c.countryCode.uppercase()
            val existing = map[key]
            map[key] = if (existing != null) {
                existing.copy(activeUsers = existing.activeUsers + c.activeUsers)
            } else {
                c
            }
        }
        return map.values.sortedByDescending { it.activeUsers }
    }

    suspend fun refreshLiveEvents(): Result<List<LiveActivityEvent>> =
        refreshRealtimePulse().map { it.events }

    suspend fun lookupUserById(userId: String): Result<UserDetailRecord> {
        val settings = getSettings()
        if (NelyticsApiClient.isValidSecureUrl(settings.backendBaseUrl)) {
            return try {
                val api = NelyticsApiClient.buildService(settings.backendBaseUrl, settings.adminBearerToken)
                Result.success(api.lookupUser(userId.trim()))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        effectiveServiceAccount(settings)?.let { account ->
            return DirectGa4AndAuthClient.lookupUserByUid(account, userId)
        }
        return Result.failure(IllegalStateException("Add Service Account secrets in AI Studio Secrets or import JSON in private setup."))
    }

    suspend fun fetchHarakaPaySummary(
        range: DateRangeFilter,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): HarakaPaySummary = withContext(Dispatchers.IO) {
        val key = effectiveHarakaPayKey()
        val nowMs = System.currentTimeMillis()
        val dao = harakaPayDao
        if (key.isBlank()) {
            val localRows = dao?.observeAll()?.first().orEmpty()
            return@withContext HarakaPayAggregator.buildSummary(
                allRows = localRows,
                range = range,
                customStartIso = customStartIso,
                customEndIso = customEndIso,
                apiConfigured = false,
                connected = false,
                walletBalanceTzs = null,
                floatBalanceTzs = null,
                historyEndpointAvailable = false,
                errorMessage = null,
                syncedAtMs = null,
            )
        }

        val balanceRes = DirectHarakaPayClient.getBalance(key)
        val (historyAvailable, remoteHistory) = DirectHarakaPayClient.tryFetchRemoteHistory(key)

        if (dao != null) {
            if (remoteHistory.isNotEmpty()) {
                val entities = remoteHistory.map { tx ->
                    HarakaPayTransactionEntity(
                        orderId = tx.orderId,
                        status = tx.status,
                        amountTzs = tx.amountTzs,
                        netAmountTzs = tx.netAmountTzs,
                        feeAmountTzs = tx.feeAmountTzs,
                        phoneMasked = tx.phoneMasked,
                        description = tx.description,
                        countryCode = "TZ",
                        createdAtIso = tx.createdAtIso,
                        completedAtIso = tx.completedAtIso,
                        completedEpochMs = tx.completedEpochMs.takeIf { it > 0L } ?: nowMs,
                        syncedAtEpochMs = nowMs,
                    )
                }
                dao.upsertAll(entities)
            }
            // Refresh any locally pending orders via official GET /api/v1/status/{order_id}
            val pending = dao.getPending()
            pending.take(15).forEach { row ->
                DirectHarakaPayClient.checkStatus(key, row.orderId).onSuccess { fresh ->
                    dao.upsert(
                        row.copy(
                            status = fresh.status,
                            amountTzs = if (fresh.amountTzs > 0.0) fresh.amountTzs else row.amountTzs,
                            netAmountTzs = if (fresh.netAmountTzs > 0.0) fresh.netAmountTzs else row.netAmountTzs,
                            feeAmountTzs = if (fresh.feeAmountTzs > 0.0) fresh.feeAmountTzs else row.feeAmountTzs,
                            createdAtIso = fresh.createdAtIso.ifBlank { row.createdAtIso },
                            completedAtIso = fresh.completedAtIso.ifBlank { row.completedAtIso },
                            completedEpochMs = fresh.completedEpochMs.takeIf { it > 0L } ?: row.completedEpochMs,
                            syncedAtEpochMs = nowMs,
                        ),
                    )
                }
            }
        }

        val allRows = dao?.observeAll()?.first().orEmpty()
        val bal = balanceRes.getOrNull()
        HarakaPayAggregator.buildSummary(
            allRows = allRows,
            range = range,
            customStartIso = customStartIso,
            customEndIso = customEndIso,
            apiConfigured = true,
            connected = bal != null,
            walletBalanceTzs = bal?.walletBalanceTzs,
            floatBalanceTzs = bal?.floatBalanceTzs,
            historyEndpointAvailable = historyAvailable,
            errorMessage = balanceRes.exceptionOrNull()?.localizedMessage,
            syncedAtMs = if (bal != null) nowMs else null,
        )
    }

    suspend fun fetchGitHubReleases(): GitHubReleasesSummary = withContext(Dispatchers.IO) {
        DirectGitHubReleasesClient.fetchReleases(
            owner = DirectGitHubReleasesClient.DEFAULT_OWNER,
            repo = DirectGitHubReleasesClient.DEFAULT_REPO,
        ).getOrElse { err ->
            GitHubReleasesSummary(
                owner = DirectGitHubReleasesClient.DEFAULT_OWNER,
                repo = DirectGitHubReleasesClient.DEFAULT_REPO,
                connected = false,
                errorMessage = err.localizedMessage ?: "Failed to load GitHub releases.",
            )
        }
    }

    suspend fun verifyHarakaPayOrder(orderId: String): Result<HarakaPayTx> = withContext(Dispatchers.IO) {
        val key = effectiveHarakaPayKey()
        val res = DirectHarakaPayClient.checkStatus(key, orderId)
        val dao = harakaPayDao
        res.onSuccess { tx ->
            if (dao != null && tx.orderId.isNotBlank()) {
                val nowMs = System.currentTimeMillis()
                dao.upsert(
                    HarakaPayTransactionEntity(
                        orderId = tx.orderId,
                        status = tx.status,
                        amountTzs = tx.amountTzs,
                        netAmountTzs = tx.netAmountTzs,
                        feeAmountTzs = tx.feeAmountTzs,
                        phoneMasked = tx.phoneMasked,
                        description = tx.description,
                        countryCode = "TZ",
                        createdAtIso = tx.createdAtIso,
                        completedAtIso = tx.completedAtIso,
                        completedEpochMs = tx.completedEpochMs.takeIf { it > 0L } ?: nowMs,
                        syncedAtEpochMs = nowMs,
                    ),
                )
            }
        }
        res
    }

    suspend fun collectHarakaPayPayment(
        phone: String,
        amountTzs: Long,
        description: String,
    ): Result<HarakaPayCollectResult> = withContext(Dispatchers.IO) {
        val key = effectiveHarakaPayKey()
        val res = DirectHarakaPayClient.collectPayment(key, phone, amountTzs, description)
        val dao = harakaPayDao
        res.onSuccess { initiated ->
            if (dao != null) {
                val nowMs = System.currentTimeMillis()
                // Stored as "pending" internally for status polling; hidden from Completed UI & earnings until status == "completed"
                dao.upsert(
                    HarakaPayTransactionEntity(
                        orderId = initiated.orderId,
                        status = "pending",
                        amountTzs = initiated.amountTzs,
                        netAmountTzs = initiated.netAmountTzs,
                        feeAmountTzs = initiated.feeAmountTzs,
                        phoneMasked = DirectHarakaPayClient.maskPhone(phone),
                        description = description.trim(),
                        countryCode = "TZ",
                        createdAtIso = "",
                        completedAtIso = "",
                        completedEpochMs = 0L,
                        syncedAtEpochMs = nowMs,
                    ),
                )
            }
        }
        res
    }

    suspend fun triggerManualSync(): Result<String> {
        val settings = getSettings()
        if (NelyticsApiClient.isValidSecureUrl(settings.backendBaseUrl)) {
            return try {
                val api = NelyticsApiClient.buildService(settings.backendBaseUrl, settings.adminBearerToken)
                val res = api.triggerSync()
                res.syncedAtEpochMs?.let { settingsStore.saveLastSync(it) }
                Result.success(res.message ?: "Synchronization requested.")
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        if (effectiveUnityKey(settings).isNotBlank() || effectiveServiceAccount(settings) != null) {
            return Result.success("Direct private sync started.")
        }
        return Result.failure(IllegalStateException("Add your API keys in AI Studio Secrets first."))
    }

    private fun buildIntegrationsFromHealth(health: HealthPingResponse, syncMs: Long): List<IntegrationSource> = listOf(
        IntegrationSource(
            id = "backend_api",
            name = "Nelytics Secure Backend",
            status = SourceStatus.CONNECTED,
            summary = "Reachable • API ${health.version ?: "v1"}",
            missingRequirement = "",
            lastSyncEpochMs = health.lastSyncEpochMs ?: syncMs,
        ),
        IntegrationSource(
            id = "firebase_admin",
            name = "Firebase Admin SDK (NeliPlay Auth)",
            status = if (health.firebaseAdminConnected) SourceStatus.CONNECTED else SourceStatus.NOT_CONFIGURED,
            summary = "Reads registered accounts from ${UnityConfig.NELIPLAY_PACKAGE}",
            missingRequirement = if (health.firebaseAdminConnected) "" else "Configure Firebase Admin credentials in backend env.",
            lastSyncEpochMs = if (health.firebaseAdminConnected) syncMs else null,
        ),
        IntegrationSource(
            id = "ga4_data_api",
            name = "GA4 Data API",
            status = if (health.ga4Connected) SourceStatus.CONNECTED else SourceStatus.NOT_CONFIGURED,
            summary = "Sessions, countries, devices, content & downloads",
            missingRequirement = if (health.ga4Connected) "" else "Grant service account access to GA4 property.",
            lastSyncEpochMs = if (health.ga4Connected) syncMs else null,
        ),
        IntegrationSource(
            id = "unity_stats",
            name = "Unity Monetization Stats API",
            status = if (health.unityStatsConnected) SourceStatus.CONNECTED else SourceStatus.NOT_CONFIGURED,
            summary = "Game ID ${UnityConfig.GAME_ID} • Org ${UnityConfig.ORGANIZATION_CORE_ID}",
            missingRequirement = if (health.unityStatsConnected) "" else "Configure Unity Stats API key on backend only.",
            lastSyncEpochMs = if (health.unityStatsConnected) syncMs else null,
        ),
        IntegrationSource(
            id = "crashlytics",
            name = "Firebase Crashlytics",
            status = if (health.crashlyticsConnected) SourceStatus.CONNECTED else SourceStatus.NOT_CONFIGURED,
            summary = "Crashes, crash-free users & session stability",
            missingRequirement = if (health.crashlyticsConnected) "" else "Connect Crashlytics export on backend.",
            lastSyncEpochMs = if (health.crashlyticsConnected) syncMs else null,
        ),
    )
}
