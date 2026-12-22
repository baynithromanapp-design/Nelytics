package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateRangeFilter
import com.example.data.model.UnityConfig
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.PillBarChart
import com.example.ui.components.PlatformSplitBar
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothAreaChart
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
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.VioletSeries
import com.example.ui.viewmodel.NelyticsUiState

private data class CombinedCountryRow(
    val code: String,
    val name: String,
    val appUsers: Long,
    val webUsers: Long,
    val newUsers: Long,
) {
    val totalUsers: Long get() = appUsers + webUsers
}

@Composable
fun UsersScreen(
    uiState: NelyticsUiState,
    onSelectRange: (DateRangeFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLookupUser: () -> Unit,
    onExportPdf: () -> Unit,
    onNavigateRoute: (String) -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf("Countries") }
    val snap = uiState.snapshot
    val u = snap.users
    val ov = snap.overview
    val web = snap.website
    val sameProperty = web.propertyId.isNotBlank() &&
        web.propertyId == uiState.settings.directGa4PropertyId

    val appTotal = ov.totalUsers
    val webTotal = web.totalUsers ?: web.activeUsers
    val grandTotal = if (appTotal == null && webTotal == null) null else (appTotal ?: 0L) + (webTotal ?: 0L)

    // Combine App + Web countries sorted descending by Total across all records
    val combinedCountries = remember(snap.countries, web.countries, sameProperty) {
        val map = linkedMapOf<String, CombinedCountryRow>()
        snap.countries.forEach { c ->
            val users = c.totalUsers ?: c.activeUsers ?: 0L
            if (users <= 0L && (c.newRegistrations ?: 0L) <= 0L) return@forEach
            val key = c.countryCode.uppercase()
            val prev = map[key]
            map[key] = CombinedCountryRow(
                code = key,
                name = prev?.name ?: c.countryName,
                appUsers = (prev?.appUsers ?: 0L) + users,
                webUsers = prev?.webUsers ?: 0L,
                newUsers = (prev?.newUsers ?: 0L) + (c.newRegistrations ?: 0L),
            )
        }
        if (!sameProperty) {
            web.countries.forEach { c ->
                val users = c.totalUsers ?: c.activeUsers ?: 0L
                if (users <= 0L && (c.newRegistrations ?: 0L) <= 0L) return@forEach
                val key = c.countryCode.uppercase()
                val prev = map[key]
                map[key] = CombinedCountryRow(
                    code = key,
                    name = prev?.name ?: c.countryName,
                    appUsers = prev?.appUsers ?: 0L,
                    webUsers = (prev?.webUsers ?: 0L) + users,
                    newUsers = (prev?.newUsers ?: 0L) + (c.newRegistrations ?: 0L),
                )
            }
        }
        map.values.sortedByDescending { it.totalUsers }
    }
    val allCountrySum = combinedCountries.sumOf { it.totalUsers }.coerceAtLeast(1L)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("users_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange)
        }

        // Top KPI Grid: Total (App + Web) + Shared Registered + App vs Web
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmeraldHeroKpiCard(
                        title = "Total (App + Web)",
                        value = MetricFormat.compactCount(grandTotal),
                        subtitle = "${combinedCountries.size} countries",
                        icon = Icons.Rounded.Groups,
                        accentStyle = true,
                        modifier = Modifier.weight(1f),
                    )
                    EmeraldHeroKpiCard(
                        title = "Shared registered",
                        value = MetricFormat.compactCount(u.totalRegisteredAccounts ?: ov.totalRegisteredUsers),
                        subtitle = "App & Web logins",
                        icon = Icons.Rounded.Public,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmeraldHeroKpiCard(
                        title = "Web users",
                        value = MetricFormat.compactCount(webTotal),
                        subtitle = if (sameProperty) "Shared GA4 (Web)" else "NeliPlay Web",
                        icon = Icons.Rounded.Language,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                    EmeraldHeroKpiCard(
                        title = "App users",
                        value = MetricFormat.compactCount(appTotal),
                        subtitle = "NeliPlay Android",
                        icon = Icons.Rounded.PhoneAndroid,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            PlatformSplitBar(
                webCount = webTotal,
                appCount = appTotal,
                title = "Platform share (Web vs App)",
            )
        }

        // Total APK Downloads bar (GitHub Releases: baynith1/Nelitv)
        item {
            val gh = snap.gitHubReleases
            val totalDls = gh.totalApkDownloads
            val firstDls = gh.firstTagApkDownloads.coerceAtLeast(0L)
            val updateDls = gh.updateTagsApkDownloads.coerceAtLeast(0L)
            val barTotal = (firstDls + updateDls).takeIf { it > 0L } ?: totalDls
            val firstShare = if (barTotal > 0L) (firstDls.toFloat() / barTotal.toFloat()).coerceIn(0f, 1f) else 0f
            val updateShare = if (barTotal > 0L) (updateDls.toFloat() / barTotal.toFloat()).coerceIn(0f, 1f) else 0f
            val tagRangeLabel = when {
                !gh.firstTag.isNullOrBlank() && !gh.latestTag.isNullOrBlank() && gh.firstTag != gh.latestTag ->
                    "${gh.firstTag} → ${gh.latestTag}"
                !gh.latestTag.isNullOrBlank() -> gh.latestTag
                else -> gh.fullRepoName
            }

            ObsidianPanel(
                onClick = { onNavigateRoute("releases") },
                glowColor = if (gh.connected) CyanTelemetry else null,
                modifier = Modifier.fillMaxWidth().testTag("users_total_download_bar"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(CyanTelemetry.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Total APK downloads",
                                tint = CyanTelemetry,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Total APK downloads",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (gh.connected) {
                                    "$tagRangeLabel • ${gh.updateReleasesCount} updates"
                                } else {
                                    "Tap to open ${gh.fullRepoName}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (gh.connected) MetricFormat.count(totalDls) else "—",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = CyanTelemetry,
                        )
                        Text(
                            text = if (gh.connected) "${gh.totalReleases} tag(s)" else "GitHub",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Segmented download bar: First Tag vs Update Tags
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ObsidianElevated),
                ) {
                    if (gh.connected && barTotal > 0L) {
                        if (firstDls > 0L) {
                            Box(
                                modifier = Modifier
                                    .weight(firstShare.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .background(NelyticsGold),
                            )
                        }
                        if (updateDls > 0L) {
                            Box(
                                modifier = Modifier
                                    .weight(updateShare.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .background(CyanTelemetry),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (gh.connected) {
                            "First tag (${gh.firstTag ?: "—"}): ${MetricFormat.count(firstDls)}"
                        } else {
                            "No GitHub release data yet"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = NelyticsGold,
                    )
                    Text(
                        text = if (gh.connected) {
                            "Updates: ${MetricFormat.count(updateDls)} DLs"
                        } else {
                            "Tap to sync →"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanTelemetry,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Countries", "Registrations", "Logins", "Active", "Lookup").forEach { tab ->
                    FilterChipPill(
                        label = tab,
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                    )
                }
            }
        }

        when (selectedTab) {
            "Countries" -> {
                item {
                    ObsidianPanel(contentPadding = PaddingValues(14.dp)) {
                        SectionHeader(
                            title = "Users by country (All data)",
                            subtitle = "Sorted by combined Total (App + Web)",
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (combinedCountries.isEmpty()) {
                            EmptyDataState(
                                icon = Icons.Rounded.Public,
                                title = "No country records yet",
                                description = "Sync GA4 App or Website properties to see full country totals.",
                            )
                        } else {
                            // Table Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianElevated)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Country",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkSecondary,
                                    modifier = Modifier.weight(1.7f),
                                )
                                Text(
                                    "Web",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyanTelemetry,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.75f),
                                )
                                Text(
                                    "App",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NelyticsEmeraldBright,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.75f),
                                )
                                Text(
                                    "Total",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.85f),
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))

                            combinedCountries.forEachIndexed { idx, row ->
                                val share = (row.totalUsers.toDouble() / allCountrySum.toDouble()) * 100.0
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1.7f),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(ObsidianElevated)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    MetricFormat.countryFlag(row.code),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                    color = NelyticsGold,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Column {
                                                Text(
                                                    row.name,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = InkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    String.format(java.util.Locale.US, "%.1f%% share", share),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = InkMuted,
                                                )
                                            }
                                        }
                                        Text(
                                            MetricFormat.compactCount(row.webUsers),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CyanTelemetry,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.75f),
                                        )
                                        Text(
                                            MetricFormat.compactCount(row.appUsers),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NelyticsEmeraldBright,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.75f),
                                        )
                                        Text(
                                            MetricFormat.compactCount(row.totalUsers),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = InkPrimary,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.85f),
                                        )
                                    }
                                    if (idx < combinedCountries.lastIndex) {
                                        HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.55f), thickness = 1.dp)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            // Grand total summary row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NelyticsEmerald.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Total (${combinedCountries.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = NelyticsEmeraldBright,
                                    modifier = Modifier.weight(1.7f),
                                )
                                Text(
                                    MetricFormat.compactCount(combinedCountries.sumOf { it.webUsers }),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CyanTelemetry,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.75f),
                                )
                                Text(
                                    MetricFormat.compactCount(combinedCountries.sumOf { it.appUsers }),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = NelyticsEmeraldBright,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.75f),
                                )
                                Text(
                                    MetricFormat.compactCount(combinedCountries.sumOf { it.totalUsers }),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = InkPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.85f),
                                )
                            }
                        }
                    }
                }

                // Top Cities (extra insight!)
                if (web.cities.isNotEmpty()) {
                    item {
                        val maxCity = web.cities.maxOfOrNull { it.activeUsers }?.coerceAtLeast(1L) ?: 1L
                        val palette = listOf(NelyticsEmeraldBright, CyanTelemetry, NelyticsGold, NeliPink, VioletSeries, NeliOrange, NeliBlue)
                        ObsidianPanel {
                            SectionHeader("Top cities", "Leading audience locations")
                            Spacer(modifier = Modifier.height(6.dp))
                            web.cities.take(8).forEachIndexed { idx, city ->
                                val flag = if (city.countryCode.isNotBlank()) "${MetricFormat.countryFlag(city.countryCode)}  " else ""
                                ProgressMeterRow(
                                    label = "$flag${city.city}",
                                    valueText = MetricFormat.count(city.activeUsers),
                                    fraction = city.activeUsers.toFloat() / maxCity.toFloat(),
                                    barColor = palette[idx % palette.size],
                                )
                            }
                        }
                    }
                }
            }

            "Registrations" -> {
                item {
                    ObsidianPanel {
                        SectionHeader("Shared User Registration", "One account works across App & Web")
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Total Registered Accounts", MetricFormat.count(u.totalRegisteredAccounts), NelyticsEmerald)
                        MetricStatRow("Total Sign-ups", MetricFormat.count(u.totalSignups), CyanTelemetry)
                        MetricStatRow("New Today", MetricFormat.count(u.newRegistrationsToday), NelyticsEmerald)
                        MetricStatRow("New This Week", MetricFormat.count(u.newRegistrationsWeek), CyanTelemetry)
                        MetricStatRow("New This Month", MetricFormat.count(u.newRegistrationsMonth), VioletSeries)
                        MetricStatRow("Growth Percentage", MetricFormat.delta(u.registrationGrowthPct) ?: "—", NelyticsGold, showDivider = false)
                    }
                }
                item {
                    ObsidianPanel {
                        SectionHeader("Registration Trend", uiState.selectedRange.displayLabel)
                        Spacer(modifier = Modifier.height(10.dp))
                        SmoothAreaChart(
                            points = u.registrationSeries,
                            lineColor = NelyticsEmerald,
                            emptyLabel = "Awaiting Firebase Admin registration history",
                        )
                    }
                }
            }

            "Logins" -> {
                item {
                    ObsidianPanel(borderColor = CyanTelemetry.copy(alpha = 0.45f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = CyanTelemetry)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Unique Users vs Login Events",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyanTelemetry,
                                )
                                Text(
                                    "App & Web share the same login pool. Each account counts once as a unique login user, while repeated sign-ins are counted separately.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                    }
                }
                item {
                    ObsidianPanel {
                        SectionHeader("Login Analytics", "Deduplicated accounts & event volume")
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Total Unique Login Users", MetricFormat.count(u.totalUniqueLoginUsers), NelyticsEmerald)
                        MetricStatRow("Total Successful Login Events", MetricFormat.count(u.totalLoginEvents), CyanTelemetry)
                        MetricStatRow("Daily Unique Login Users", MetricFormat.count(u.dailyUniqueLoginUsers), NelyticsEmerald)
                        MetricStatRow("Weekly Unique Login Users", MetricFormat.count(u.weeklyUniqueLoginUsers), CyanTelemetry)
                        MetricStatRow("Monthly Unique Login Users", MetricFormat.count(u.monthlyUniqueLoginUsers), VioletSeries)
                        MetricStatRow("Returning Users", MetricFormat.count(u.returningUsers), NelyticsGold)
                        MetricStatRow("Failed Login Attempts", MetricFormat.count(u.failedLoginAttempts), CoralAlert)
                        MetricStatRow("Login Frequency (Avg)", MetricFormat.decimal(u.avgLoginFrequency), CyanTelemetry)
                        MetricStatRow("Last Successful Login", u.lastSuccessfulLoginIso ?: "—", InkSecondary, showDivider = false)
                    }
                }
                item {
                    ObsidianPanel {
                        SectionHeader("Login Frequency Series", "Unique vs total events")
                        Spacer(modifier = Modifier.height(10.dp))
                        PillBarChart(
                            points = u.loginSeries,
                            primaryColor = NelyticsEmerald,
                            secondaryColor = CyanTelemetry,
                            emptyLabel = "Awaiting backend login event logs",
                        )
                    }
                }
            }

            "Active" -> {
                item {
                    ObsidianPanel {
                        SectionHeader(
                            title = "Active User Tiers",
                            subtitle = "Heartbeat threshold: ${UnityConfig.HEARTBEAT_INACTIVITY_MINUTES} minutes inactivity",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("DAU (App)", MetricFormat.count(u.dau), NelyticsEmerald)
                        MetricStatRow("WAU (App)", MetricFormat.count(u.wau), CyanTelemetry)
                        MetricStatRow("MAU (App)", MetricFormat.count(u.mau), VioletSeries)
                        MetricStatRow("DAU (Web)", MetricFormat.count(web.dau), NeliBlue)
                        MetricStatRow("Sessions (App)", MetricFormat.count(ov.totalSessions), NelyticsEmerald)
                        MetricStatRow("Sessions (Web)", MetricFormat.count(web.sessions), CyanTelemetry)
                        MetricStatRow("Online Now (App)", MetricFormat.count(u.currentlyActiveUsers), NelyticsGold)
                        MetricStatRow("Online Now (Web)", MetricFormat.count(web.activeUsersNow), CyanTelemetry)
                        MetricStatRow("Returning Users", MetricFormat.count(u.returningUsers ?: u.returningActiveUsers), NelyticsEmerald)
                        MetricStatRow("New Users (App)", MetricFormat.count(u.newActiveUsers), CyanTelemetry, showDivider = false)
                    }
                }
            }

            "Lookup" -> {
                item {
                    ObsidianPanel {
                        SectionHeader(
                            title = "Search by Internal User ID",
                            subtitle = "Passwords, tokens & private credentials are never exposed",
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.userSearchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth().testTag("user_id_search_input"),
                            label = { Text("Internal User ID") },
                            placeholder = { Text("e.g. usr_01J9...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onLookupUser,
                            enabled = !uiState.isSearchingUser,
                            colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                            modifier = Modifier.fillMaxWidth().testTag("lookup_user_button"),
                        ) {
                            if (uiState.isSearchingUser) {
                                CircularProgressIndicator(color = OnEmerald, strokeWidth = 2.dp)
                            } else {
                                Text("Lookup Account Details", fontWeight = FontWeight.Bold)
                            }
                        }

                        uiState.userSearchError?.let { err ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                        }

                        uiState.userSearchResult?.let { rec ->
                            Spacer(modifier = Modifier.height(12.dp))
                            MetricStatRow("Internal ID", rec.internalUserId, NelyticsEmerald)
                            MetricStatRow("Registration Date", rec.registeredAtIso ?: "—", CyanTelemetry)
                            MetricStatRow("Last Login", rec.lastLoginIso ?: "—", InkPrimary)
                            MetricStatRow("Country", rec.country ?: "—", NelyticsGold)
                            MetricStatRow("Device Type", rec.deviceType ?: "—", InkSecondary)
                            MetricStatRow("App Version", rec.appVersion ?: "—", InkSecondary)
                            MetricStatRow("Account Status", rec.accountStatus ?: "—", NelyticsEmerald)
                            MetricStatRow("Total Sessions", MetricFormat.count(rec.totalSessions), CyanTelemetry)
                            MetricStatRow("Total Movie Plays", MetricFormat.count(rec.totalMoviePlays), NelyticsEmerald)
                            MetricStatRow("Total Downloads", MetricFormat.count(rec.totalDownloads), NelyticsGold)
                            MetricStatRow("Last Activity", rec.lastActivityIso ?: "—", InkSecondary, showDivider = false)
                        }
                    }
                }
            }
        }

        item {
            PdfDownloadButton(
                label = "Download Users & Countries PDF",
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("users_pdf_button"),
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
