package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.export.ReportExporter
import com.example.data.export.ReportType
import com.example.data.local.PayoutRecordEntity
import com.example.data.model.BackendSettings
import com.example.data.model.DashboardSnapshot
import com.example.data.model.DateRangeFilter
import com.example.data.model.UserDetailRecord
import com.example.data.repository.NelyticsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NelyticsUiState(
    val snapshot: DashboardSnapshot = DashboardSnapshot(),
    val settings: BackendSettings = BackendSettings(),
    val payouts: List<PayoutRecordEntity> = emptyList(),
    val selectedRange: DateRangeFilter = DateRangeFilter.LAST_30D,
    val customStartDateIso: String? = null,
    val customEndDateIso: String? = null,
    val showCustomDateDialog: Boolean = false,
    val selectedCountryCode: String? = null,
    val isRefreshing: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestMessage: String? = null,
    val connectionTestOk: Boolean? = null,
    val autoRefreshLive: Boolean = true,
    val liveCategoryFilter: String = "all",
    val userSearchQuery: String = "",
    val isSearchingUser: Boolean = false,
    val userSearchResult: UserDetailRecord? = null,
    val userSearchError: String? = null,
    val showCurrencyInTzs: Boolean = false,
    val snackbarMessage: String? = null,
    val liveTickSec: Long = 0L,
    val secondsToNextLiveSync: Int = 60,
    val isLiveSyncing: Boolean = false,
    val lastLiveSyncLabel: String = "Connecting...",
    val isRateLimitedCooling: Boolean = false,
    val rateLimitSecondsRemaining: Int = 0,
    val isHarakaPayBusy: Boolean = false,
    val isGitHubBusy: Boolean = false,
    val harakaPayFeedback: String? = null,
    val harakaPayFeedbackOk: Boolean? = null,
    val notifications: List<com.example.data.local.NotificationEntity> = emptyList(),
    val unreadNotificationCount: Int = 0,
    val notificationPrefs: com.example.data.local.SettingsStore.NotificationPrefs = com.example.data.local.SettingsStore.NotificationPrefs(),
    val activeFloatingBanner: com.example.notifications.FloatingBannerEvent? = null,
)

class NelyticsViewModel(
    private val repository: NelyticsRepository,
    private val settingsStore: com.example.data.local.SettingsStore,
    private val appContext: Context,
    private val notificationDao: com.example.data.local.NotificationDao? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NelyticsUiState())
    val uiState: StateFlow<NelyticsUiState> = _uiState.asStateFlow()

    private val snapshotCache = com.example.data.local.SnapshotCacheStore(appContext)
    private var autoLiveJob: Job? = null
    private var lastDashboardFetchMs: Long = 0L
    private var lastLiveFetchMs: Long = 0L
    private var ga4CooldownUntilMs: Long = 0L
    private var ga4CooldownStep: Int = 0

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { notificationDao?.deleteLegacyFakeGrowthAlerts() } }
            val cached = withContext(Dispatchers.IO) { snapshotCache.load() }
            val savedPeriods = withContext(Dispatchers.IO) { repository.loadLatestVisitorHistory() }
            if (cached != null || savedPeriods.updatedAtEpochMs != null) {
                val timeLabel = cached?.lastUpdatedEpochMs?.let {
                    "Saved ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(it))}"
                } ?: "Saved data"
                _uiState.update { state ->
                    if (state.snapshot.lastUpdatedEpochMs == null) {
                        val base = cached ?: state.snapshot
                        val periods = if (base.visitorPeriods.updatedAtEpochMs != null) base.visitorPeriods else savedPeriods
                        state.copy(
                            snapshot = base.copy(
                                harakaPay = state.snapshot.harakaPay,
                                visitorPeriods = periods,
                            ),
                            lastLiveSyncLabel = timeLabel,
                        )
                    } else state
                }
            }
        }
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repository.payoutsFlow.collect { payouts ->
                _uiState.update { it.copy(payouts = payouts) }
            }
        }
        viewModelScope.launch {
            settingsStore.notificationPrefsFlow.collect { prefs ->
                _uiState.update { it.copy(notificationPrefs = prefs) }
            }
        }
        notificationDao?.let { dao ->
            viewModelScope.launch {
                dao.observeAll().collect { list ->
                    _uiState.update { it.copy(notifications = list) }
                }
            }
            viewModelScope.launch {
                dao.observeUnreadCount().collect { cnt ->
                    _uiState.update { it.copy(unreadNotificationCount = cnt) }
                }
            }
        }
        viewModelScope.launch {
            com.example.notifications.AnalyticsNotifier.floatingBanner.collect { banner ->
                _uiState.update { it.copy(activeFloatingBanner = banner) }
            }
        }
        viewModelScope.launch {
            repository.harakaPayAllFlow.collect { rows ->
                _uiState.update { state ->
                    val current = state.snapshot.harakaPay
                    val recomputed = com.example.data.repository.HarakaPayAggregator.buildSummary(
                        allRows = rows,
                        range = state.selectedRange,
                        customStartIso = state.customStartDateIso,
                        customEndIso = state.customEndDateIso,
                        apiConfigured = current.apiConfigured,
                        connected = current.connected,
                        walletBalanceTzs = current.walletBalanceTzs,
                        floatBalanceTzs = current.floatBalanceTzs,
                        historyEndpointAvailable = current.historyEndpointAvailable,
                        errorMessage = current.errorMessage,
                        syncedAtMs = current.lastSyncedEpochMs,
                    )
                    state.copy(snapshot = state.snapshot.copy(harakaPay = recomputed))
                }
            }
        }
        refreshDashboard()
        startAutoLiveRefresh()
    }

    fun selectRange(range: DateRangeFilter) {
        if (range == DateRangeFilter.CUSTOM) {
            _uiState.update { it.copy(showCustomDateDialog = true) }
            return
        }
        _uiState.update { it.copy(selectedRange = range) }
        viewModelScope.launch { repository.saveDefaultDateRange(range) }
        refreshDashboard()
    }

    fun dismissCustomDateDialog() {
        _uiState.update { it.copy(showCustomDateDialog = false) }
    }

    fun applyCustomDateRange(startIso: String, endIso: String) {
        _uiState.update {
            it.copy(
                selectedRange = DateRangeFilter.CUSTOM,
                customStartDateIso = startIso,
                customEndDateIso = endIso,
                showCustomDateDialog = false,
            )
        }
        refreshDashboard()
    }

    fun syncOnAppOpen() {
        val now = System.currentTimeMillis()
        if (now < ga4CooldownUntilMs) return
        if (now - lastDashboardFetchMs >= 30_000L) {
            refreshDashboard(silent = false)
        }
    }

    fun selectCountryFilter(code: String?) {
        _uiState.update { it.copy(selectedCountryCode = code) }
        refreshDashboard()
    }

    fun toggleCurrencyDisplay() {
        _uiState.update { it.copy(showCurrencyInTzs = !it.showCurrencyInTzs) }
    }

    fun setLiveCategoryFilter(category: String) {
        _uiState.update { it.copy(liveCategoryFilter = category) }
    }

    fun toggleAutoRefreshLive() {
        val enabled = !_uiState.value.autoRefreshLive
        _uiState.update { it.copy(autoRefreshLive = enabled) }
        if (enabled) startAutoLiveRefresh() else autoLiveJob?.cancel()
    }

    private fun isRateLimitMessage(msg: String?): Boolean {
        if (msg.isNullOrBlank()) return false
        return msg.contains("429") || msg.contains("Exhausted", ignoreCase = true) || msg.contains("quota", ignoreCase = true)
    }

    private fun triggerGa4Cooldown() {
        val cooldownSec = when (ga4CooldownStep) {
            0 -> 120L
            1 -> 180L
            else -> 300L
        }
        ga4CooldownStep = (ga4CooldownStep + 1).coerceAtMost(2)
        ga4CooldownUntilMs = System.currentTimeMillis() + cooldownSec * 1000L
        _uiState.update {
            it.copy(
                isRateLimitedCooling = true,
                rateLimitSecondsRemaining = cooldownSec.toInt(),
                secondsToNextLiveSync = cooldownSec.toInt(),
                lastLiveSyncLabel = "Cached • cooling ${cooldownSec}s",
            )
        }
    }

    private fun clearGa4Cooldown() {
        ga4CooldownStep = 0
        ga4CooldownUntilMs = 0L
        _uiState.update { it.copy(isRateLimitedCooling = false, rateLimitSecondsRemaining = 0) }
    }

    private fun formatCooldownLabel(sec: Int): String =
        if (sec >= 60) "${sec / 60}m ${sec % 60}s" else "${sec}s"

    private fun mergePreservingPrevious(previous: DashboardSnapshot, fresh: DashboardSnapshot): DashboardSnapshot {
        val prevHasRealData = previous.lastUpdatedEpochMs != null
        val sameRange = previous.range == fresh.range &&
            previous.customStartDateIso == fresh.customStartDateIso &&
            previous.customEndDateIso == fresh.customEndDateIso

        if (!prevHasRealData) {
            return fresh
        }

        val keepPeriodData = sameRange

        val mergedOverview = fresh.overview.copy(
            totalUsers = fresh.overview.totalUsers ?: if (keepPeriodData) previous.overview.totalUsers else null,
            totalRegisteredUsers = fresh.overview.totalRegisteredUsers ?: previous.overview.totalRegisteredUsers,
            uniqueLoginUsers = fresh.overview.uniqueLoginUsers ?: previous.overview.uniqueLoginUsers,
            dau = fresh.overview.dau ?: previous.overview.dau,
            wau = fresh.overview.wau ?: previous.overview.wau,
            mau = fresh.overview.mau ?: previous.overview.mau,
            currentlyActiveUsers = fresh.overview.currentlyActiveUsers ?: previous.overview.currentlyActiveUsers,
            totalSessions = fresh.overview.totalSessions ?: if (keepPeriodData) previous.overview.totalSessions else null,
            newSignups = fresh.overview.newSignups ?: if (keepPeriodData) previous.overview.newSignups else null,
            totalContentViews = fresh.overview.totalContentViews ?: if (keepPeriodData) previous.overview.totalContentViews else null,
            unityRevenueUsd = fresh.overview.unityRevenueUsd ?: if (keepPeriodData) previous.overview.unityRevenueUsd else null,
            userActivitySeries = fresh.overview.userActivitySeries.ifEmpty { if (keepPeriodData) previous.overview.userActivitySeries else emptyList() },
            revenueSeries = fresh.overview.revenueSeries.ifEmpty { if (keepPeriodData) previous.overview.revenueSeries else emptyList() },
        )

        val mergedUsers = fresh.users.copy(
            totalRegisteredAccounts = fresh.users.totalRegisteredAccounts ?: previous.users.totalRegisteredAccounts,
            totalSignups = fresh.users.totalSignups ?: previous.users.totalSignups,
            newRegistrationsToday = fresh.users.newRegistrationsToday ?: previous.users.newRegistrationsToday,
            newRegistrationsWeek = fresh.users.newRegistrationsWeek ?: previous.users.newRegistrationsWeek,
            newRegistrationsMonth = fresh.users.newRegistrationsMonth ?: previous.users.newRegistrationsMonth,
            returningUsers = fresh.users.returningUsers ?: previous.users.returningUsers,
            lastSuccessfulLoginIso = fresh.users.lastSuccessfulLoginIso ?: previous.users.lastSuccessfulLoginIso,
            dau = fresh.users.dau ?: previous.users.dau,
            wau = fresh.users.wau ?: previous.users.wau,
            mau = fresh.users.mau ?: previous.users.mau,
            currentlyActiveUsers = fresh.users.currentlyActiveUsers ?: previous.users.currentlyActiveUsers,
            newActiveUsers = fresh.users.newActiveUsers ?: if (keepPeriodData) previous.users.newActiveUsers else null,
            registrationSeries = fresh.users.registrationSeries.ifEmpty { previous.users.registrationSeries },
        )

        val freshHasCountries = fresh.countries.any { (it.totalUsers ?: 0L) > 0L || (it.revenueUsd ?: 0.0) > 0.0 }
        val mergedCountries = if (freshHasCountries || !keepPeriodData) fresh.countries else previous.countries

        val mergedWebsite = fresh.website.copy(
            configured = fresh.website.configured || previous.website.configured,
            propertyId = fresh.website.propertyId.ifBlank { previous.website.propertyId },
            activeUsersNow = fresh.website.activeUsersNow ?: previous.website.activeUsersNow,
            totalUsers = fresh.website.totalUsers ?: if (keepPeriodData) previous.website.totalUsers else null,
            activeUsers = fresh.website.activeUsers ?: if (keepPeriodData) previous.website.activeUsers else null,
            newUsers = fresh.website.newUsers ?: if (keepPeriodData) previous.website.newUsers else null,
            sessions = fresh.website.sessions ?: if (keepPeriodData) previous.website.sessions else null,
            pageViews = fresh.website.pageViews ?: if (keepPeriodData) previous.website.pageViews else null,
            eventCount = fresh.website.eventCount ?: if (keepPeriodData) previous.website.eventCount else null,
            dau = fresh.website.dau ?: previous.website.dau,
            wau = fresh.website.wau ?: previous.website.wau,
            mau = fresh.website.mau ?: previous.website.mau,
            avgSessionDurationSec = fresh.website.avgSessionDurationSec ?: previous.website.avgSessionDurationSec,
            activitySeries = fresh.website.activitySeries.ifEmpty { if (keepPeriodData) previous.website.activitySeries else emptyList() },
            countries = fresh.website.countries.ifEmpty { if (keepPeriodData) previous.website.countries else emptyList() },
            cities = fresh.website.cities.ifEmpty { if (keepPeriodData) previous.website.cities else emptyList() },
            topPages = fresh.website.topPages.ifEmpty { if (keepPeriodData) previous.website.topPages else emptyList() },
            devices = fresh.website.devices.ifEmpty { if (keepPeriodData) previous.website.devices else emptyList() },
        )

        val freshHasUnity = fresh.unity.revenueTodayUsd != null || fresh.unity.revenueLast30dUsd != null || fresh.unity.dailyRevenueSeries.isNotEmpty()
        val mergedUnity = if (freshHasUnity) fresh.unity else previous.unity

        val freshHasAdsterra = fresh.adsterra.selectedPeriodRevenueUsd != null || fresh.adsterra.revenueLast30dUsd != null || fresh.adsterra.dailyRevenueSeries.isNotEmpty()
        val mergedAdsterra = if (freshHasAdsterra) fresh.adsterra else previous.adsterra

        return fresh.copy(
            overview = mergedOverview,
            users = mergedUsers,
            countries = mergedCountries,
            devices = fresh.devices.ifEmpty { previous.devices },
            appVersions = fresh.appVersions.ifEmpty { previous.appVersions },
            liveEvents = fresh.liveEvents.ifEmpty { previous.liveEvents },
            realtimeCountries = fresh.realtimeCountries.ifEmpty { previous.realtimeCountries },
            webRealtimeCountries = fresh.webRealtimeCountries.ifEmpty { previous.webRealtimeCountries },
            realtimeMinutesSeries = fresh.realtimeMinutesSeries.ifEmpty { previous.realtimeMinutesSeries },
            visitorPeriods = if (fresh.visitorPeriods.updatedAtEpochMs != null &&
                (fresh.visitorPeriods.todayUsers != null || fresh.visitorPeriods.yesterdayUsers != null || fresh.visitorPeriods.last30dUsers != null)
            ) {
                fresh.visitorPeriods
            } else {
                previous.visitorPeriods
            },
            content = fresh.content.ifEmpty { if (keepPeriodData) previous.content else emptyList() },
            retention = if (fresh.retention.dau != null || fresh.retention.trendSeries.isNotEmpty()) fresh.retention else previous.retention,
            unity = mergedUnity,
            adsterra = mergedAdsterra,
            website = mergedWebsite,
            gitHubReleases = if (fresh.gitHubReleases.connected || !previous.gitHubReleases.connected) {
                fresh.gitHubReleases
            } else {
                previous.gitHubReleases.copy(errorMessage = fresh.gitHubReleases.errorMessage)
            },
            isBackendReachable = fresh.isBackendReachable || previous.isBackendReachable,
            lastUpdatedEpochMs = fresh.lastUpdatedEpochMs ?: previous.lastUpdatedEpochMs,
        )
    }

    private fun startAutoLiveRefresh() {
        autoLiveJob?.cancel()
        autoLiveJob = viewModelScope.launch {
            var tick = 0L
            while (isActive) {
                delay(1000L)
                tick++
                val now = System.currentTimeMillis()
                val liveIntervalSec = 60
                val fullIntervalSec = _uiState.value.settings.autoRefreshSeconds.coerceIn(180, 600)

                val cooldownLeft = ((ga4CooldownUntilMs - now) / 1000L).toInt().coerceAtLeast(0)
                if (cooldownLeft > 0) {
                    _uiState.update {
                        it.copy(
                            liveTickSec = tick,
                            isRateLimitedCooling = true,
                            rateLimitSecondsRemaining = cooldownLeft,
                            secondsToNextLiveSync = cooldownLeft,
                            lastLiveSyncLabel = "Cached • cooling ${formatCooldownLabel(cooldownLeft)}",
                        )
                    }
                    continue
                } else if (_uiState.value.isRateLimitedCooling) {
                    _uiState.update { it.copy(isRateLimitedCooling = false, rateLimitSecondsRemaining = 0) }
                }

                val remaining = (liveIntervalSec - (tick % liveIntervalSec).toInt()).let {
                    if (it == 0) liveIntervalSec else it
                }
                _uiState.update {
                    it.copy(
                        liveTickSec = tick,
                        secondsToNextLiveSync = remaining,
                    )
                }
                if (_uiState.value.autoRefreshLive) {
                    if (tick % liveIntervalSec == 0L) {
                        refreshLiveOnly()
                    }
                    if (tick % fullIntervalSec == 0L) {
                        refreshDashboard(silent = true)
                    }
                }
            }
        }
    }

    fun refreshDashboard(silent: Boolean = false) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (silent && now < ga4CooldownUntilMs) return@launch
            if (!silent) _uiState.update { it.copy(isRefreshing = true) }
            val st = _uiState.value
            val result = repository.fetchDashboard(
                range = st.selectedRange,
                countryFilter = st.selectedCountryCode,
                customStartIso = st.customStartDateIso,
                customEndIso = st.customEndDateIso,
            )
            lastDashboardFetchMs = System.currentTimeMillis()

            val hitRateLimit = isRateLimitMessage(result.lastError)
            if (hitRateLimit) {
                triggerGa4Cooldown()
            } else if (result.isBackendReachable && result.overview.totalUsers != null) {
                clearGa4Cooldown()
            }

            val merged = mergePreservingPrevious(st.snapshot, result)
            if (merged.isBackendReachable) {
                withContext(Dispatchers.IO) {
                    snapshotCache.save(merged)
                }
            }
            // Evaluate alerts strictly from freshly fetched API data — never stale cached merge
            if (result.isBackendReachable) {
                withContext(Dispatchers.IO) {
                    com.example.notifications.AnalyticsNotifier.evaluateAndNotify(
                        context = appContext,
                        settingsStore = settingsStore,
                        snapshot = result,
                        notificationDao = notificationDao,
                        usdToTzsRate = st.settings.exchangeRate.usdToTzsRate,
                    )
                }
            }
            val nowLabel = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(java.util.Date())
            val cooldownSec = ((ga4CooldownUntilMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    snapshot = merged,
                    isRefreshing = false,
                    lastLiveSyncLabel = when {
                        hitRateLimit && cooldownSec > 0 -> "Cached • cooling ${formatCooldownLabel(cooldownSec)}"
                        result.isBackendReachable -> "Synced $nowLabel"
                        merged.lastUpdatedEpochMs != null -> "Saved data"
                        else -> "Waiting for data"
                    },
                )
            }
            // Fetch one fresh live pulse cleanly after dashboard finishes (unless cooling from HTTP 429)
            if (!hitRateLimit && System.currentTimeMillis() >= ga4CooldownUntilMs &&
                System.currentTimeMillis() - lastLiveFetchMs >= 20_000L
            ) {
                refreshLiveOnly(force = false)
            }
        }
    }

    fun refreshLiveIfStale() {
        val now = System.currentTimeMillis()
        if (now < ga4CooldownUntilMs) return
        if (now - lastLiveFetchMs >= 45_000L) {
            refreshLiveOnly(force = false)
        }
    }

    fun refreshLiveOnly(force: Boolean = true) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (_uiState.value.isLiveSyncing) return@launch
            if (!force && now < ga4CooldownUntilMs) return@launch
            if (force && now < ga4CooldownUntilMs) {
                val left = ((ga4CooldownUntilMs - now) / 1000L).toInt().coerceAtLeast(1)
                _uiState.update {
                    it.copy(
                        snackbarMessage = "GA4 cooling down (${formatCooldownLabel(left)}). Showing saved data.",
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLiveSyncing = true) }
            repository.refreshRealtimePulse().onSuccess { pulse ->
                lastLiveFetchMs = System.currentTimeMillis()
                clearGa4Cooldown()
                val timeLabel = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                    .format(java.util.Date(pulse.fetchedAtEpochMs ?: System.currentTimeMillis()))
                var updatedToCache: DashboardSnapshot? = null
                _uiState.update { state ->
                    val updatedOverview = state.snapshot.overview.copy(
                        currentlyActiveUsers = pulse.totalActiveUsers ?: state.snapshot.overview.currentlyActiveUsers,
                    )
                    val updatedUsers = state.snapshot.users.copy(
                        currentlyActiveUsers = pulse.appActiveUsers ?: state.snapshot.users.currentlyActiveUsers,
                    )
                    val updatedWebsite = state.snapshot.website.copy(
                        activeUsersNow = pulse.webActiveUsers ?: state.snapshot.website.activeUsersNow,
                    )
                    val nextSnap = state.snapshot.copy(
                        overview = updatedOverview,
                        users = updatedUsers,
                        website = updatedWebsite,
                        // Realtime succeeded genuinely: reflect exact current live users (rising/falling to 0 faithfully)
                        liveEvents = pulse.events,
                        realtimeCountries = pulse.countries,
                        realtimeMinutesSeries = pulse.minutesSeries.ifEmpty { state.snapshot.realtimeMinutesSeries },
                        isBackendReachable = true,
                        lastUpdatedEpochMs = pulse.fetchedAtEpochMs ?: System.currentTimeMillis(),
                    )
                    updatedToCache = nextSnap
                    state.copy(
                        isLiveSyncing = false,
                        lastLiveSyncLabel = "Live $timeLabel",
                        snapshot = nextSnap,
                    )
                }
                updatedToCache?.let { snap ->
                    withContext(Dispatchers.IO) { snapshotCache.save(snap) }
                }
            }.onFailure { err ->
                lastLiveFetchMs = System.currentTimeMillis()
                val is429 = err is com.example.data.remote.Ga4RateLimitException || isRateLimitMessage(err.localizedMessage)
                if (is429) {
                    triggerGa4Cooldown()
                }
                val savedTime = _uiState.value.snapshot.lastUpdatedEpochMs?.let {
                    java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(it))
                }
                _uiState.update {
                    it.copy(
                        isLiveSyncing = false,
                        lastLiveSyncLabel = when {
                            is429 -> "Cached • cooling ${formatCooldownLabel(it.rateLimitSecondsRemaining.coerceAtLeast(120))}"
                            savedTime != null -> "Saved $savedTime"
                            else -> err.localizedMessage?.take(36) ?: "Live unavailable"
                        },
                    )
                }
            }
        }
    }

    fun triggerBackendSync() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val res = repository.triggerManualSync()
            res.onSuccess { msg ->
                _uiState.update { it.copy(snackbarMessage = msg) }
                refreshDashboard()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        snackbarMessage = err.localizedMessage ?: "Sync unavailable until backend is configured.",
                    )
                }
            }
        }
    }

    fun updateUserSearchQuery(query: String) {
        _uiState.update { it.copy(userSearchQuery = query, userSearchError = null) }
    }

    fun lookupUser() {
        val q = _uiState.value.userSearchQuery.trim()
        if (q.isEmpty()) {
            _uiState.update { it.copy(userSearchError = "Enter an internal user ID to search.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingUser = true, userSearchResult = null, userSearchError = null) }
            repository.lookupUserById(q).onSuccess { record ->
                _uiState.update { it.copy(isSearchingUser = false, userSearchResult = record) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingUser = false,
                        userSearchError = err.localizedMessage ?: "Lookup unavailable. Connect secure backend in Settings.",
                    )
                }
            }
        }
    }

    fun saveAndSyncDirectConnections(unityKey: String, ga4PropertyId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            repository.saveDirectUnityAndGa4(unityKey, ga4PropertyId)
            val snap = repository.fetchDashboard(
                range = _uiState.value.selectedRange,
                countryFilter = _uiState.value.selectedCountryCode,
            )
            _uiState.update {
                it.copy(
                    snapshot = snap,
                    isRefreshing = false,
                    snackbarMessage = if (snap.isBackendReachable) {
                        "Live private sync completed!"
                    } else {
                        snap.lastError ?: "Check credentials and try again."
                    },
                )
            }
        }
    }

    fun importServiceAccountJson(rawJson: String) {
        viewModelScope.launch {
            repository.importServiceAccountJson(rawJson).onSuccess { email ->
                _uiState.update { it.copy(snackbarMessage = "Imported: $email — syncing live data...") }
                refreshDashboard()
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "Invalid JSON: ${err.localizedMessage}") }
            }
        }
    }

    fun clearDirectCredentials() {
        viewModelScope.launch {
            repository.clearDirectCredentials()
            refreshDashboard()
            _uiState.update { it.copy(snackbarMessage = "Private device credentials cleared.") }
        }
    }

    fun saveAndTestBackend(url: String, token: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingConnection = true,
                    connectionTestMessage = null,
                    connectionTestOk = null,
                )
            }
            repository.saveBackendConnection(url, token)
            repository.testConnection(url, token).onSuccess { health ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestOk = true,
                        connectionTestMessage = health.message
                            ?: "Connected to Nelytics backend (${health.version ?: "v1"}).",
                        snackbarMessage = "Backend connection verified.",
                    )
                }
                refreshDashboard()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestOk = false,
                        connectionTestMessage = err.localizedMessage ?: "Connection failed.",
                    )
                }
            }
        }
    }

    fun saveExchangeRate(rateText: String, dateIso: String, sourceLabel: String) {
        val parsed = rateText.replace(",", "").toDoubleOrNull()
        if (parsed == null || parsed <= 0.0) {
            _uiState.update { it.copy(snackbarMessage = "Enter a valid numeric USD to TZS exchange rate.") }
            return
        }
        viewModelScope.launch {
            repository.saveExchangeRate(parsed, dateIso, sourceLabel)
            _uiState.update { it.copy(snackbarMessage = "USD→TZS rate saved (estimates only).") }
        }
    }

    fun saveAutoRefreshSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.saveAutoRefreshSeconds(seconds)
            startAutoLiveRefresh()
            _uiState.update { it.copy(snackbarMessage = "Auto-refresh interval set to ${seconds}s.") }
        }
    }

    fun saveDataRetentionDays(days: Int) {
        viewModelScope.launch {
            repository.saveDataRetentionDays(days)
            _uiState.update { it.copy(snackbarMessage = "Data retention preference updated to $days days.") }
        }
    }

    fun savePayoutRecord(record: PayoutRecordEntity) {
        viewModelScope.launch {
            repository.addOrUpdatePayout(record)
            _uiState.update { it.copy(snackbarMessage = "Payout record saved to owner ledger.") }
        }
    }

    fun deletePayoutRecord(record: PayoutRecordEntity) {
        viewModelScope.launch {
            repository.deletePayout(record)
            _uiState.update { it.copy(snackbarMessage = "Payout record deleted.") }
        }
    }

    fun exportCsvReport(context: Context, type: ReportType) {
        val state = _uiState.value
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ReportExporter.exportCsv(
                    context = context,
                    type = type,
                    snapshot = state.snapshot,
                    exchangeRate = state.settings.exchangeRate,
                    payouts = state.payouts,
                    countryFilter = state.selectedCountryCode,
                    appPropertyId = state.settings.directGa4PropertyId,
                )
            }
            res.onSuccess { file ->
                ReportExporter.shareFile(context, file, "text/csv")
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "CSV export failed: ${err.localizedMessage}") }
            }
        }
    }

    fun exportPdfReport(context: Context, type: ReportType) {
        val state = _uiState.value
        _uiState.update { it.copy(snackbarMessage = "Preparing watermarked PDF...") }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ReportExporter.exportPdf(
                    context = context,
                    type = type,
                    snapshot = state.snapshot,
                    exchangeRate = state.settings.exchangeRate,
                    payouts = state.payouts,
                    countryFilter = state.selectedCountryCode,
                    appPropertyId = state.settings.directGa4PropertyId,
                )
            }
            res.onSuccess { file ->
                ReportExporter.shareFile(context, file, "application/pdf")
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "PDF export failed: ${err.localizedMessage}") }
            }
        }
    }

    fun verifyHarakaPayOrder(orderId: String) {
        val clean = orderId.trim()
        if (clean.isEmpty()) {
            _uiState.update {
                it.copy(harakaPayFeedback = "Enter a HarakaPay order ID (e.g. HP1706...).", harakaPayFeedbackOk = false)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isHarakaPayBusy = true, harakaPayFeedback = null, harakaPayFeedbackOk = null) }
            repository.verifyHarakaPayOrder(clean).onSuccess { tx ->
                val isCompleted = tx.status.equals("completed", ignoreCase = true)
                val msg = if (isCompleted) {
                    "Completed! TZS ${String.format(java.util.Locale.US, "%,.0f", tx.amountTzs)} added (${tx.orderId})."
                } else {
                    "Order ${tx.orderId} is '${tx.status}'. Only completed payments appear in earnings."
                }
                _uiState.update {
                    it.copy(
                        isHarakaPayBusy = false,
                        harakaPayFeedback = msg,
                        harakaPayFeedbackOk = isCompleted,
                        snackbarMessage = msg,
                    )
                }
                refreshHarakaPayOnly()
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to check order status."
                _uiState.update {
                    it.copy(
                        isHarakaPayBusy = false,
                        harakaPayFeedback = msg,
                        harakaPayFeedbackOk = false,
                    )
                }
            }
        }
    }

    fun collectHarakaPayPayment(phone: String, amountText: String, description: String) {
        val amount = amountText.replace(",", "").trim().toLongOrNull()
        if (phone.isBlank() || amount == null || amount < 100L) {
            _uiState.update {
                it.copy(
                    harakaPayFeedback = "Enter a valid Tanzania number and amount (min TZS 100).",
                    harakaPayFeedbackOk = false,
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isHarakaPayBusy = true, harakaPayFeedback = null, harakaPayFeedbackOk = null) }
            repository.collectHarakaPayPayment(phone, amount, description).onSuccess { res ->
                val msg = "${res.message} • Order ${res.orderId}. It will appear once completed."
                _uiState.update {
                    it.copy(
                        isHarakaPayBusy = false,
                        harakaPayFeedback = msg,
                        harakaPayFeedbackOk = true,
                        snackbarMessage = "USSD push sent (${res.orderId})",
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "USSD push failed."
                _uiState.update {
                    it.copy(
                        isHarakaPayBusy = false,
                        harakaPayFeedback = msg,
                        harakaPayFeedbackOk = false,
                    )
                }
            }
        }
    }

    fun refreshHarakaPayOnly() {
        viewModelScope.launch {
            val st = _uiState.value
            val summary = repository.fetchHarakaPaySummary(
                range = st.selectedRange,
                customStartIso = st.customStartDateIso,
                customEndIso = st.customEndDateIso,
            )
            val updatedSnap = st.snapshot.copy(harakaPay = summary)
            _uiState.update { state ->
                state.copy(snapshot = updatedSnap)
            }
            if (summary.connected || summary.completedCount > 0) {
                withContext(Dispatchers.IO) {
                    com.example.notifications.AnalyticsNotifier.evaluateAndNotify(
                        context = appContext,
                        settingsStore = settingsStore,
                        snapshot = DashboardSnapshot(harakaPay = summary, isBackendReachable = true),
                        notificationDao = notificationDao,
                        usdToTzsRate = st.settings.exchangeRate.usdToTzsRate,
                    )
                }
            }
        }
    }

    fun refreshGitHubReleasesOnly() {
        if (_uiState.value.isGitHubBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGitHubBusy = true) }
            val fresh = repository.fetchGitHubReleases()
            var toCache: DashboardSnapshot? = null
            _uiState.update { state ->
                val prev = state.snapshot.gitHubReleases
                val nextGitHub = if (fresh.connected || !prev.connected) {
                    fresh
                } else {
                    prev.copy(errorMessage = fresh.errorMessage)
                }
                val nextSnap = state.snapshot.copy(gitHubReleases = nextGitHub)
                toCache = nextSnap
                state.copy(
                    snapshot = nextSnap,
                    isGitHubBusy = false,
                    snackbarMessage = when {
                        fresh.connected -> "GitHub synced: ${fresh.totalReleases} releases (${fresh.totalApkDownloads} APK DLs)"
                        !fresh.errorMessage.isNullOrBlank() -> "GitHub: ${fresh.errorMessage}"
                        else -> "Unable to sync GitHub releases."
                    },
                )
            }
            toCache?.let { snap ->
                withContext(Dispatchers.IO) { snapshotCache.save(snap) }
            }
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { notificationDao?.markRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch(Dispatchers.IO) { notificationDao?.markAllRead() }
    }

    fun deleteNotification(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { notificationDao?.deleteById(id) }
    }

    fun clearAllNotifications() {
        viewModelScope.launch(Dispatchers.IO) { notificationDao?.clearAll() }
    }

    fun saveNotificationPrefs(prefs: com.example.data.local.SettingsStore.NotificationPrefs) {
        viewModelScope.launch {
            settingsStore.saveNotificationPrefs(prefs)
        }
    }

    fun dismissFloatingBanner() {
        _uiState.update { it.copy(activeFloatingBanner = null) }
    }

    fun previewNotification(isHarakaPay: Boolean) {
        com.example.notifications.AnalyticsNotifier.triggerPreviewNotification(
            context = appContext,
            prefs = _uiState.value.notificationPrefs,
            isHarakaPay = isHarakaPay,
        )
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val repository: NelyticsRepository,
        private val settingsStore: com.example.data.local.SettingsStore,
        private val appContext: Context,
        private val notificationDao: com.example.data.local.NotificationDao? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NelyticsViewModel(repository, settingsStore, appContext, notificationDao) as T
        }
    }
}
