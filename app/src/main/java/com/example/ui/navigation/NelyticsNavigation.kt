package com.example.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.export.ReportType
import com.example.notifications.AnalyticsNotifier
import com.example.ui.components.BottomNavTab
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.FloatingNotificationBanner
import com.example.ui.components.NelyticsBottomBar
import com.example.ui.components.NelyticsSplashOverlay
import com.example.ui.components.TopAppHeader
import com.example.ui.screens.ContentScreen
import com.example.ui.screens.CountryScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.GitHubReleasesScreen
import com.example.ui.screens.HarakaPayScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RetentionScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TechnicalHealthScreen
import com.example.ui.screens.UsersScreen
import com.example.ui.screens.WebsiteScreen
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.viewmodel.NelyticsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NelyticsApp(viewModel: NelyticsViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: BottomNavTab.OVERVIEW.route
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }
    var skipFirstResume by remember { mutableIntStateOf(1) }
    var showSplash by remember { androidx.compose.runtime.mutableStateOf(true) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Gracefully continue whether granted or denied */ }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1450L)
        showSplash = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AnalyticsNotifier.hasPermission(context)) {
            kotlinx.coroutines.delay(350L)
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Sync automatically every time user returns to / opens the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipFirstResume > 0) {
                    skipFirstResume = 0
                } else {
                    viewModel.syncOnAppOpen()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    val isTopLevel = BottomNavTab.entries.any { it.route == currentRoute }
    val (headerTitle, headerSubtitle) = when (currentRoute) {
        "overview" -> "Nelytics" to if (uiState.snapshot.isBackendReachable) {
            "Live • Pull down to refresh"
        } else {
            "NeliPlay Analytics"
        }
        "users" -> "User Analytics" to "App + Web & Countries"
        "live" -> "Live Monitor" to if (uiState.isRateLimitedCooling) {
            "Cached • cooling ${uiState.rateLimitSecondsRemaining}s"
        } else {
            "Realtime • ${uiState.secondsToNextLiveSync}s"
        }
        "revenue" -> "Earn Center" to "HarakaPay • Unity • Adsterra"
        "harakapay" -> "HarakaPay (TZ)" to "Direct Payments • Completed Only"
        "releases" -> "APK Releases" to "baynith1/Nelitv • GitHub"
        "website" -> "NeliPlay Website" to "Traffic & Adsterra"
        "more" -> "Modules" to "NeliPlay Suite"
        "countries" -> "Country Analytics" to "App & Web Priority"
        "devices" -> "Devices & Versions" to "Android & Web"
        "content" -> "Content Analytics" to "Playback & Milestones"
        "search" -> "Search Analytics" to "Demand & Zero Results"
        "downloads" -> "Downloads" to "Outcomes & Unlocks"
        "retention" -> "Retention" to "Cohorts & Stickiness"
        "health" -> "Technical Health" to "Crashes & Errors"
        "reports" -> "Reports & Exports" to "Watermarked PDF & CSV"
        "notifications" -> "Notifications" to "HarakaPay • Revenue • Audience"
        "notification_settings" -> "Notification Settings" to "Banners, Sound & Reboot"
        "settings" -> "Private Setup" to "Hidden Owner Console"
        else -> "Nelytics" to "Analytics"
    }

    val defaultPdfType: ReportType? = when (currentRoute) {
        "overview" -> ReportType.DASHBOARD_SUMMARY
        "users" -> ReportType.USERS
        "live" -> ReportType.LIVE_SNAPSHOT
        "revenue" -> ReportType.MONTHLY_EARNINGS_COMBINED
        "harakapay" -> ReportType.HARAKAPAY_EARNINGS
        "website" -> ReportType.WEBSITE_ANALYTICS
        "countries" -> ReportType.COUNTRIES
        "devices" -> ReportType.DEVICES
        "content" -> ReportType.CONTENT
        "search" -> ReportType.SEARCH
        "downloads" -> ReportType.DOWNLOADS
        "releases" -> ReportType.APK_RELEASES_DOWNLOADS
        "retention" -> ReportType.RETENTION
        else -> null
    }

    val navigateTo: (String) -> Unit = { route ->
        if (route != currentRoute) {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    // Hidden owner access: tap the Nelytics title 5 times quickly to open private setup
    val onHiddenLogoTap: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastLogoTapMs > 1800L) {
            logoTapCount = 1
        } else {
            logoTapCount += 1
        }
        lastLogoTapMs = now
        if (logoTapCount >= 5) {
            logoTapCount = 0
            navigateTo("settings")
        }
    }

    val pullState = rememberPullToRefreshState()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppHeader(
                    title = headerTitle,
                    subtitle = headerSubtitle,
                    isConnected = uiState.snapshot.isBackendReachable,
                    isRefreshing = uiState.isRefreshing,
                    showCurrencyInTzs = uiState.showCurrencyInTzs,
                    onToggleCurrency = viewModel::toggleCurrencyDisplay,
                    onExportPdf = defaultPdfType?.let { type ->
                        { viewModel.exportPdfReport(context, type) }
                    },
                    unreadNotificationCount = uiState.unreadNotificationCount,
                    onOpenNotifications = if (currentRoute != "notifications") {
                        { navigateTo("notifications") }
                    } else null,
                    onLogoTap = onHiddenLogoTap,
                    onBack = if (isTopLevel) null else { { navController.popBackStack() } },
                )
            },
        bottomBar = {
            if (isTopLevel) {
                NelyticsBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { tab ->
                        if (tab.route == BottomNavTab.OVERVIEW.route) {
                            val popped = navController.popBackStack(BottomNavTab.OVERVIEW.route, inclusive = false)
                            if (!popped && currentRoute != BottomNavTab.OVERVIEW.route) {
                                navController.navigate(BottomNavTab.OVERVIEW.route) {
                                    launchSingleTop = true
                                }
                            }
                        } else if (tab.route != currentRoute) {
                            navController.navigate(tab.route) {
                                popUpTo(BottomNavTab.OVERVIEW.route) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = {
                viewModel.refreshDashboard()
            },
            state = pullState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = uiState.isRefreshing,
                    containerColor = ObsidianElevated,
                    color = NelyticsEmeraldBright,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = BottomNavTab.OVERVIEW.route,
                enterTransition = { fadeIn(animationSpec = tween(180)) },
                exitTransition = { fadeOut(animationSpec = tween(140)) },
                popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                popExitTransition = { fadeOut(animationSpec = tween(140)) },
            ) {
                composable(BottomNavTab.OVERVIEW.route) {
                    OverviewScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onNavigateRoute = navigateTo,
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.DASHBOARD_SUMMARY) },
                    )
                }
                composable(BottomNavTab.USERS.route) {
                    UsersScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onSearchQueryChange = viewModel::updateUserSearchQuery,
                        onLookupUser = viewModel::lookupUser,
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.USERS) },
                        onNavigateRoute = navigateTo,
                    )
                }
                composable(BottomNavTab.LIVE.route) {
                    LiveMonitorScreen(
                        uiState = uiState,
                        onSelectCategory = viewModel::setLiveCategoryFilter,
                        onToggleAutoRefresh = viewModel::toggleAutoRefreshLive,
                        onManualRefresh = { viewModel.refreshLiveOnly(force = true) },
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.LIVE_SNAPSHOT) },
                        onEnsureFresh = viewModel::refreshLiveIfStale,
                    )
                }
                composable(BottomNavTab.REVENUE.route) {
                    MonetizationScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onToggleCurrency = viewModel::toggleCurrencyDisplay,
                        onSavePayout = viewModel::savePayoutRecord,
                        onDeletePayout = viewModel::deletePayoutRecord,
                        onVerifyHarakaPayOrder = viewModel::verifyHarakaPayOrder,
                        onCollectHarakaPay = viewModel::collectHarakaPayPayment,
                        onSyncHarakaPay = viewModel::refreshHarakaPayOnly,
                        onExportPdf = { type -> viewModel.exportPdfReport(context, type) },
                    )
                }
                composable("harakapay") {
                    HarakaPayScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onVerifyOrder = viewModel::verifyHarakaPayOrder,
                        onCollectPayment = viewModel::collectHarakaPayPayment,
                        onSyncHarakaPay = viewModel::refreshHarakaPayOnly,
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.HARAKAPAY_EARNINGS) },
                    )
                }
                composable("releases") {
                    GitHubReleasesScreen(
                        uiState = uiState,
                        onRefresh = viewModel::refreshGitHubReleasesOnly,
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.APK_RELEASES_DOWNLOADS) },
                    )
                }
                composable(BottomNavTab.MORE.route) {
                    MoreHubScreen(onNavigateRoute = navigateTo)
                }
                composable("website") {
                    WebsiteScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onToggleCurrency = viewModel::toggleCurrencyDisplay,
                        onOpenEarnTab = { navigateTo(BottomNavTab.REVENUE.route) },
                        onExportPdf = { viewModel.exportPdfReport(context, ReportType.WEBSITE_ANALYTICS) },
                    )
                }
                composable("countries") {
                    CountryScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onSelectCountry = viewModel::selectCountryFilter,
                    )
                }
                composable("devices") {
                    DevicesScreen(uiState = uiState)
                }
                composable("content") {
                    ContentScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                    )
                }
                composable("search") {
                    SearchScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                    )
                }
                composable("downloads") {
                    DownloadsScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                    )
                }
                composable("retention") {
                    RetentionScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                    )
                }
                composable("health") {
                    TechnicalHealthScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                    )
                }
                composable("reports") {
                    ReportsScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onSelectCountry = viewModel::selectCountryFilter,
                        onExportCsv = viewModel::exportCsvReport,
                        onExportPdf = viewModel::exportPdfReport,
                    )
                }
                composable("notifications") {
                    NotificationsScreen(
                        notifications = uiState.notifications,
                        unreadCount = uiState.unreadNotificationCount,
                        onMarkRead = viewModel::markNotificationRead,
                        onMarkAllRead = viewModel::markAllNotificationsRead,
                        onDelete = viewModel::deleteNotification,
                        onClearAll = viewModel::clearAllNotifications,
                        onOpenSettings = { navigateTo("notification_settings") },
                        onNavigateTarget = { route ->
                            if (route == BottomNavTab.OVERVIEW.route) {
                                navController.popBackStack(BottomNavTab.OVERVIEW.route, inclusive = false)
                            } else {
                                navigateTo(route)
                            }
                        },
                    )
                }
                composable("notification_settings") {
                    NotificationSettingsScreen(
                        prefs = uiState.notificationPrefs,
                        onUpdatePrefs = viewModel::saveNotificationPrefs,
                        onPreviewHarakaPay = { viewModel.previewNotification(isHarakaPay = true) },
                        onPreviewRevenue = { viewModel.previewNotification(isHarakaPay = false) },
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        uiState = uiState,
                        onSaveAndSyncDirect = viewModel::saveAndSyncDirectConnections,
                        onImportServiceAccountJson = viewModel::importServiceAccountJson,
                        onClearDirectCredentials = viewModel::clearDirectCredentials,
                        onSaveAndTestBackend = viewModel::saveAndTestBackend,
                        onTriggerSync = viewModel::triggerBackendSync,
                        onSaveExchangeRate = viewModel::saveExchangeRate,
                        onSaveAutoRefresh = viewModel::saveAutoRefreshSeconds,
                        onSaveRetentionDays = viewModel::saveDataRetentionDays,
                    )
                }
            }
        }
    }

        FloatingNotificationBanner(
            event = uiState.activeFloatingBanner,
            onDismiss = viewModel::dismissFloatingBanner,
            onTap = { route ->
                if (route == BottomNavTab.OVERVIEW.route) {
                    navController.popBackStack(BottomNavTab.OVERVIEW.route, inclusive = false)
                } else {
                    navigateTo(route)
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        NelyticsSplashOverlay(
            visible = showSplash,
            modifier = Modifier.align(Alignment.Center),
        )
    }

    if (uiState.showCustomDateDialog) {
        CustomDateRangeDialog(
            initialStartIso = uiState.customStartDateIso,
            initialEndIso = uiState.customEndDateIso,
            onDismiss = viewModel::dismissCustomDateDialog,
            onApply = viewModel::applyCustomDateRange,
        )
    }
}
