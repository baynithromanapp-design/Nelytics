package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdUnits
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CountryMetric
import com.example.data.model.DateRangeFilter
import com.example.data.model.DeviceMetric
import com.example.ui.components.ActiveNowBanner
import com.example.ui.components.DateRangeBar
import com.example.ui.components.DonutSegment
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.EmptyDataState
import com.example.ui.components.MetricFormat
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.PlatformSplitBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedDonutChart
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeliBlue
import com.example.ui.theme.NeliOrange
import com.example.ui.theme.NeliPink
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.VioletSeries
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun OverviewScreen(
    uiState: NelyticsUiState,
    onSelectRange: (DateRangeFilter) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onExportPdf: () -> Unit,
) {
    val snap = uiState.snapshot
    val ov = snap.overview
    val web = snap.website
    val adsterra = snap.adsterra
    val unity = snap.unity
    val rate = uiState.settings.exchangeRate
    val showTzs = uiState.showCurrencyInTzs

    // Prevent double-counting when same GA4 property is linked to both app & web
    val sameProperty = web.propertyId.isNotBlank() &&
        web.propertyId == uiState.settings.directGa4PropertyId

    val appTotalUsers = ov.totalUsers
    val webTotalUsers = web.totalUsers ?: web.activeUsers

    // Merge App + Web countries cleanly for the Dashboard donut chart
    val mergedCountries = remember(snap.countries, web.countries, sameProperty) {
        val map = linkedMapOf<String, Pair<String, Long>>()
        snap.countries.forEach { c ->
            val u = c.totalUsers ?: c.activeUsers ?: 0L
            if (u > 0L) {
                val key = c.countryCode.uppercase()
                map[key] = c.countryName to ((map[key]?.second ?: 0L) + u)
            }
        }
        if (!sameProperty) {
            web.countries.forEach { c ->
                val u = c.totalUsers ?: c.activeUsers ?: 0L
                if (u > 0L) {
                    val key = c.countryCode.uppercase()
                    val prev = map[key]
                    map[key] = (prev?.first ?: c.countryName) to ((prev?.second ?: 0L) + u)
                }
            }
        }
        map.entries.sortedByDescending { it.value.second }.map { (code, pair) ->
            CountryMetric(
                countryCode = code,
                countryName = pair.first,
                regionGroup = "",
                totalUsers = pair.second,
            )
        }
    }

    // Merge App + Web devices (prefer device_category/os/manufacturer so web & mobile both show up clearly)
    val mergedDevices = remember(snap.devices, web.devices, sameProperty) {
        fun pickDeviceSlice(list: List<DeviceMetric>): List<DeviceMetric> {
            val cat = list.filter { it.category == "device_category" && (it.userCount ?: 0L) > 0L }
            if (cat.isNotEmpty()) return cat
            val os = list.filter { it.category == "os" && (it.userCount ?: 0L) > 0L }
            if (os.isNotEmpty()) return os
            return list.filter { it.category == "manufacturer" && (it.userCount ?: 0L) > 0L }
        }

        val map = linkedMapOf<String, Long>()
        pickDeviceSlice(snap.devices).forEach { d ->
            val lbl = d.label.replaceFirstChar { it.uppercase() }
            map[lbl] = (map[lbl] ?: 0L) + (d.userCount ?: 0L)
        }
        if (!sameProperty) {
            pickDeviceSlice(web.devices).forEach { d ->
                val lbl = d.label.replaceFirstChar { it.uppercase() }
                map[lbl] = (map[lbl] ?: 0L) + (d.userCount ?: 0L)
            }
        }
        map.entries.sortedByDescending { it.value }.map { (label, cnt) ->
            DeviceMetric(label = label, category = "merged", userCount = cnt)
        }
    }

    val countryPalette = listOf(NelyticsEmeraldBright, CyanTelemetry, NelyticsGold, NeliPink, VioletSeries, NeliOrange)
    val devicePalette = listOf(CyanTelemetry, NelyticsEmeraldBright, NeliBlue, NelyticsGold, NeliOrange)

    val rangeDisplay = if (uiState.selectedRange == DateRangeFilter.CUSTOM &&
        !uiState.customStartDateIso.isNullOrBlank() &&
        !uiState.customEndDateIso.isNullOrBlank()
    ) {
        "${uiState.customStartDateIso} → ${uiState.customEndDateIso}"
    } else {
        uiState.selectedRange.displayLabel
    }

    val unityEstUsd = unity.revenueThisMonthUsd?.takeIf { uiState.selectedRange == DateRangeFilter.THIS_MONTH }
        ?: ov.unityRevenueUsd
    val adsterraEstUsd = if (adsterra.apiConfigured) {
        adsterra.selectedPeriodRevenueUsd
    } else {
        null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1) Realtime data block + Time selector (Today, 7D, 1M, 3M, 6M, 1Y, All, Custom)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ActiveNowBanner(
                    activeUsersNow = ov.currentlyActiveUsers,
                    appActiveNow = snap.users.currentlyActiveUsers,
                    webActiveNow = web.activeUsersNow,
                    countries = snap.realtimeCountries,
                    liveSyncLabel = uiState.lastLiveSyncLabel,
                    secondsToNextSync = uiState.secondsToNextLiveSync,
                    onClick = { onNavigateRoute("live") },
                )

                ObsidianPanel(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Realtime data",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = rangeDisplay,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NelyticsEmeraldBright,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    DateRangeBar(
                        selected = uiState.selectedRange,
                        onSelected = onSelectRange,
                    )
                }
            }
        }

        // Compact real API error notice when any upstream source fails (GA4 / Adsterra / Unity / Auth)
        if (!snap.lastError.isNullOrBlank()) {
            item {
                ObsidianPanel(
                    borderColor = CoralAlert.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "API error",
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Sync issue",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = CoralAlert,
                            )
                            Text(
                                text = snap.lastError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }
        }

        // 2) Left / Right 2-column paired blocks
        //    Row 1: Web Users (Left) | App Users (Right)
        //    Row 2: Shared Registered Accounts (single login pool)
        //    Row 3: Adsterra Est. (Web, Left) | Unity Ads Est. (App, Right)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Row 1: Total Users — Left: Web, Right: App
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmeraldHeroKpiCard(
                        title = "Web users",
                        value = MetricFormat.compactCount(webTotalUsers),
                        subtitle = if (web.configured) {
                            "${MetricFormat.count(web.activeUsersNow)} live now"
                        } else if (sameProperty) {
                            "Shared GA4 property"
                        } else {
                            "Add Web GA4 ID"
                        },
                        icon = Icons.Rounded.Language,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("dashboard_web_users_card"),
                        onClick = { onNavigateRoute("website") },
                    )
                    EmeraldHeroKpiCard(
                        title = "App users",
                        value = MetricFormat.compactCount(appTotalUsers),
                        subtitle = "${MetricFormat.count(snap.users.currentlyActiveUsers)} live now",
                        icon = Icons.Rounded.PhoneAndroid,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("dashboard_app_users_card"),
                        onClick = { onNavigateRoute("users") },
                    )
                }

                // Row 2: Shared Registered Accounts (same login for App & Web)
                ObsidianPanel(
                    onClick = { onNavigateRoute("users") },
                    glowColor = NelyticsEmerald,
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_shared_registered_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NelyticsEmerald.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HowToReg,
                                    contentDescription = null,
                                    tint = NelyticsEmeraldBright,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Registered accounts (Shared)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "Same login accounts used on App & Web",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                        Text(
                            text = MetricFormat.count(ov.totalRegisteredUsers),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = NelyticsEmeraldBright,
                        )
                    }
                }

                // Row 3: Ad Estimates — Left: Adsterra (Web, real API only), Right: Unity Ads (App)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmeraldHeroKpiCard(
                        title = if (showTzs) "Adsterra est. (TZS)" else "Adsterra est.",
                        value = MetricFormat.currency(adsterraEstUsd, showTzs, rate),
                        subtitle = if (adsterra.apiConfigured) {
                            val allTime = adsterra.revenueAllTimeUsd
                            if (allTime != null && uiState.selectedRange != DateRangeFilter.ALL_TIME && allTime > (adsterraEstUsd ?: 0.0) + 0.0001) {
                                "${uiState.selectedRange.shortLabel} • Total ${MetricFormat.currency(allTime, showTzs, rate)}"
                            } else {
                                "${uiState.selectedRange.shortLabel} • Web live"
                            }
                        } else {
                            "Awaiting API key"
                        },
                        icon = Icons.Rounded.AdUnits,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("dashboard_adsterra_card"),
                        onClick = { onNavigateRoute("revenue") },
                    )
                    EmeraldHeroKpiCard(
                        title = if (showTzs) "Unity Ads est. (TZS)" else "Unity Ads est.",
                        value = MetricFormat.currency(unityEstUsd, showTzs, rate),
                        subtitle = if (showTzs) {
                            "${uiState.selectedRange.shortLabel} • App TZS"
                        } else {
                            "${uiState.selectedRange.shortLabel} • App live"
                        },
                        icon = Icons.Rounded.MonetizationOn,
                        accentStyle = true,
                        modifier = Modifier.weight(1f).testTag("dashboard_unity_card"),
                        onClick = { onNavigateRoute("revenue") },
                    )
                }

                // Row 4: HarakaPay Direct Payments (Combined Wallet + Float in TZS or USD)
                val hp = snap.harakaPay
                val totalBalTzs = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
                    (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
                } else null
                val totalBalDisplay = when {
                    totalBalTzs == null -> "—"
                    showTzs -> String.format(java.util.Locale.US, "TZS %,.0f", totalBalTzs)
                    else -> String.format(
                        java.util.Locale.US,
                        "$%,.2f",
                        totalBalTzs / rate.usdToTzsRate.coerceAtLeast(1.0),
                    )
                }
                ObsidianPanel(
                    onClick = { onNavigateRoute("harakapay") },
                    glowColor = NelyticsEmerald,
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_harakapay_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NelyticsGold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = NelyticsGold,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "HarakaPay Direct (TZ)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                )
                                Text(
                                    text = if (hp.connected && totalBalTzs != null) {
                                        val w = String.format(java.util.Locale.US, "%,.0f", hp.walletBalanceTzs ?: 0.0)
                                        val f = String.format(java.util.Locale.US, "%,.0f", hp.floatBalanceTzs ?: 0.0)
                                        "Wallet $w + Float $f TZS"
                                    } else if (hp.apiConfigured) {
                                        "Check API key / connection"
                                    } else {
                                        "Add HARAKAPAY_API_KEY in Secrets"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = totalBalDisplay,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = NelyticsGold,
                            )
                            Text(
                                text = if (showTzs) "Total (TZS)" else "Total (USD est.)",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }

                // Row 5: GitHub APK Releases (baynith1/Nelitv — first tag to latest tag)
                val gh = snap.gitHubReleases
                ObsidianPanel(
                    onClick = { onNavigateRoute("releases") },
                    glowColor = if (gh.connected) CyanTelemetry else null,
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_github_releases_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CyanTelemetry.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "APK Releases",
                                    tint = CyanTelemetry,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "APK Releases (${gh.fullRepoName})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (gh.connected && !gh.firstTag.isNullOrBlank() && !gh.latestTag.isNullOrBlank()) {
                                        "${gh.firstTag} → ${gh.latestTag} • ${gh.updateReleasesCount} updates"
                                    } else if (!gh.errorMessage.isNullOrBlank()) {
                                        "Tap to retry GitHub sync"
                                    } else {
                                        "Total APK downloads from GitHub tags"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (gh.connected) MetricFormat.count(gh.totalApkDownloads) else "—",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = CyanTelemetry,
                            )
                            Text(
                                text = "Total APK DLs",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }
        }

        // 3) Percent of users in Web vs App per Total
        item {
            PlatformSplitBar(
                webCount = webTotalUsers,
                appCount = appTotalUsers,
                title = "Users share (Web vs App)",
                leftLabel = "Web",
                rightLabel = "App",
                modifier = Modifier.testTag("dashboard_platform_split"),
            )
        }

        // 4) Donut Chart: Countries & their users (App + Web)
        item {
            ObsidianPanel(modifier = Modifier.testTag("dashboard_countries_donut")) {
                SectionHeader(
                    title = "Countries & users",
                    subtitle = if (sameProperty) "Combined GA4 property" else "App + Web combined",
                    actionLabel = "All",
                    onActionClick = { onNavigateRoute("users") },
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (mergedCountries.isNotEmpty()) {
                    val topFive = mergedCountries.take(5)
                    val total = mergedCountries.sumOf { it.totalUsers ?: 0L }
                    val topSum = topFive.sumOf { it.totalUsers ?: 0L }
                    val other = (total - topSum).coerceAtLeast(0L)
                    val segments = buildList {
                        topFive.forEachIndexed { idx, c ->
                            add(
                                DonutSegment(
                                    label = "${MetricFormat.countryFlag(c.countryCode)} ${c.countryName} (${MetricFormat.compactCount(c.totalUsers)})",
                                    value = (c.totalUsers ?: 0L).toDouble(),
                                    color = countryPalette[idx % countryPalette.size],
                                ),
                            )
                        }
                        if (other > 0L) {
                            add(
                                DonutSegment(
                                    label = "Other (${MetricFormat.compactCount(other)})",
                                    value = other.toDouble(),
                                    color = InkMuted,
                                ),
                            )
                        }
                    }
                    SegmentedDonutChart(
                        segments = segments,
                        centerValue = MetricFormat.compactCount(total),
                        centerLabel = "${mergedCountries.size} nations",
                    )
                } else {
                    EmptyDataState(
                        icon = Icons.Rounded.Public,
                        title = "No country data yet",
                        description = "Country distribution appears once GA4 connects.",
                    )
                }
            }
        }

        // 5) Donut Chart: Devices used in Web & Mobile App
        item {
            ObsidianPanel(modifier = Modifier.testTag("dashboard_devices_donut")) {
                SectionHeader(
                    title = "Devices (Web & App)",
                    subtitle = "Categories, OS & device distribution",
                    actionLabel = "Details",
                    onActionClick = { onNavigateRoute("devices") },
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (mergedDevices.isNotEmpty()) {
                    val top = mergedDevices.take(5)
                    val totalDev = mergedDevices.sumOf { it.userCount ?: 0L }
                    SegmentedDonutChart(
                        segments = top.mapIndexed { idx, d ->
                            DonutSegment(
                                label = "${d.label} (${MetricFormat.compactCount(d.userCount)})",
                                value = (d.userCount ?: 0L).toDouble(),
                                color = devicePalette[idx % devicePalette.size],
                            )
                        },
                        centerValue = MetricFormat.compactCount(totalDev),
                        centerLabel = "Devices",
                    )
                } else {
                    EmptyDataState(
                        icon = Icons.Rounded.Devices,
                        title = "No device data yet",
                        description = "Web & mobile device breakdown appears after sync.",
                    )
                }
            }
        }

        // 6) Most viewed pages & screens (App + Web) in selected period
        item {
            val topCombinedPages = remember(snap.content, web.topPages, sameProperty) {
                buildList {
                    snap.content.forEach { add("APP" to it) }
                    if (!sameProperty) {
                        web.topPages.forEach { add("WEB" to it) }
                    }
                }.sortedByDescending { it.second.plays ?: 0L }.take(8)
            }
            ObsidianPanel(modifier = Modifier.testTag("dashboard_top_pages_card")) {
                SectionHeader(
                    title = "Most viewed pages & screens",
                    subtitle = "${uiState.selectedRange.displayLabel} • Top Web & App content",
                    actionLabel = "All",
                    onActionClick = { onNavigateRoute("content") },
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (topCombinedPages.isEmpty()) {
                    EmptyDataState(
                        icon = Icons.Rounded.Article,
                        title = "No page views in this period",
                        description = "Top movies, screens, and web pages appear automatically after GA4 sync.",
                    )
                } else {
                    topCombinedPages.forEachIndexed { idx, (platform, page) ->
                        val isWeb = platform == "WEB"
                        val badgeColor = if (isWeb) CyanTelemetry else NelyticsEmeraldBright
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(badgeColor.copy(alpha = 0.16f))
                                            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = platform,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = badgeColor,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = page.title,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${MetricFormat.compactCount(page.opens)} users",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = InkMuted,
                                        )
                                    }
                                }
                                Text(
                                    text = "${MetricFormat.compactCount(page.plays)} views",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor,
                                )
                            }
                            if (idx < topCombinedPages.lastIndex) {
                                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.55f), thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }

        // 7) Top Cities (Web / Combined GA4)
        if (web.cities.isNotEmpty()) {
            item {
                ObsidianPanel(modifier = Modifier.testTag("dashboard_top_cities_card")) {
                    SectionHeader(
                        title = "Top cities",
                        subtitle = "Leading locations (${uiState.selectedRange.shortLabel})",
                        actionLabel = "All",
                        onActionClick = { onNavigateRoute("users") },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    web.cities.take(6).forEachIndexed { idx, c ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationCity,
                                        contentDescription = null,
                                        tint = NelyticsGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${if (c.countryCode.isNotBlank()) MetricFormat.countryFlag(c.countryCode) + " " else ""}${c.city}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${MetricFormat.count(c.activeUsers)} users",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = NelyticsEmeraldBright,
                                )
                            }
                            if (idx < web.cities.take(6).lastIndex) {
                                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.55f), thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }

        // Quick watermarked PDF export
        item {
            PdfDownloadButton(
                label = "Download Dashboard PDF",
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("dashboard_pdf_button"),
            )
        }

        item {
            Text(
                text = "Last sync: ${MetricFormat.timestamp(uiState.settings.lastSyncEpochMs)} • Pull down to refresh",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}
