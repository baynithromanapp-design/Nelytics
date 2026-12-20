package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ActiveNowBanner
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.PillBarChart
import com.example.ui.components.PlatformSplitBar
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.OrangeWarm
import com.example.ui.viewmodel.NelyticsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveMonitorScreen(
    uiState: NelyticsUiState,
    onSelectCategory: (String) -> Unit,
    onToggleAutoRefresh: () -> Unit,
    onManualRefresh: () -> Unit,
    onExportPdf: () -> Unit,
    onEnsureFresh: () -> Unit = onManualRefresh,
) {
    LaunchedEffect(Unit) {
        onEnsureFresh()
    }

    val snap = uiState.snapshot
    val appLiveNow = snap.users.currentlyActiveUsers
    val webLiveNow = snap.website.activeUsersNow
    val rtCountries = snap.realtimeCountries
    val maxCountry = rtCountries.maxOfOrNull { it.activeUsers }?.coerceAtLeast(1L) ?: 1L
    val periods = snap.visitorPeriods

    // Strictly live active screens/watching right now
    val watchingNow = remember(snap.liveEvents) {
        snap.liveEvents.filter { it.category == "session" || it.category == "movie_play" }
            .sortedByDescending { it.activeUsersCount }
            .take(12)
    }

    val filteredEvents = remember(snap.liveEvents, uiState.liveCategoryFilter) {
        snap.liveEvents.filter { ev ->
            when (uiState.liveCategoryFilter) {
                "all" -> true
                "platform_app" -> ev.platform.equals("APP", ignoreCase = true)
                "platform_web" -> ev.platform.equals("WEB", ignoreCase = true)
                else -> ev.category == uiState.liveCategoryFilter
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("live_monitor_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1) Strictly Live Now Hero Counter (rises and drops live with GA4 Realtime)
        item {
            ActiveNowBanner(
                activeUsersNow = snap.overview.currentlyActiveUsers,
                appActiveNow = appLiveNow,
                webActiveNow = webLiveNow,
                countries = rtCountries,
                liveSyncLabel = uiState.lastLiveSyncLabel,
                secondsToNextSync = uiState.secondsToNextLiveSync,
                onClick = onManualRefresh,
            )
        }

        if (uiState.isRateLimitedCooling) {
            item {
                val left = uiState.rateLimitSecondsRemaining
                val leftTxt = if (left >= 60) "${left / 60}m ${left % 60}s" else "${left}s"
                ObsidianPanel(
                    borderColor = NelyticsGold.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("live_cooldown_banner"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "GA4 quota cooling",
                            tint = NelyticsGold,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "GA4 quota cooling ($leftTxt) • Saved data active",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = NelyticsGold,
                            )
                            Text(
                                text = "Auto-sync paused briefly so Google resets your hourly quota. Live counts resume automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }
        } else if (!snap.lastError.isNullOrBlank()) {
            item {
                ObsidianPanel(
                    borderColor = CoralAlert.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("live_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Live sync issue",
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Realtime source notice",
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

        // 2) Live Web vs App side-by-side (Now only)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EmeraldHeroKpiCard(
                    title = "Web live now",
                    value = MetricFormat.count(webLiveNow),
                    subtitle = if (snap.website.configured) "NeliPlay Website" else "Add Web GA4 ID",
                    icon = Icons.Rounded.Language,
                    accentStyle = false,
                    modifier = Modifier.weight(1f),
                    onClick = onManualRefresh,
                )
                EmeraldHeroKpiCard(
                    title = "App live now",
                    value = MetricFormat.count(appLiveNow),
                    subtitle = "NeliPlay Android",
                    icon = Icons.Rounded.PhoneAndroid,
                    accentStyle = true,
                    modifier = Modifier.weight(1f),
                    onClick = onManualRefresh,
                )
            }
        }

        item {
            PlatformSplitBar(
                webCount = webLiveNow,
                appCount = appLiveNow,
                title = "Live audience split (Now)",
                leftLabel = "Web live",
                rightLabel = "App live",
            )
        }

        // 3) Total Visitors Breakdown (Today, Yesterday, 7 Days, 30 Days, This Year) — saved in phone storage
        item {
            val savedNote = periods.updatedAtEpochMs?.let {
                "Synced ${SimpleDateFormat("HH:mm", Locale.US).format(Date(it))} • Saved in phone storage"
            } ?: "Real GA4 totals • Saved automatically in phone storage"

            ObsidianPanel(
                glowColor = NelyticsEmeraldBright,
                modifier = Modifier.fillMaxWidth().testTag("live_total_visitors_card"),
            ) {
                SectionHeader(
                    title = "Total Visitors",
                    subtitle = savedNote,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VisitorPeriodTile(
                        label = "Today",
                        value = periods.todayUsers,
                        accent = NelyticsEmeraldBright,
                        icon = Icons.Rounded.Today,
                        highlighted = true,
                        modifier = Modifier.weight(1f),
                    )
                    VisitorPeriodTile(
                        label = "Yesterday",
                        value = periods.yesterdayUsers,
                        accent = CyanTelemetry,
                        icon = Icons.Rounded.CalendarMonth,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactVisitorPill("7 Days", periods.last7dUsers, Modifier.weight(1f))
                    CompactVisitorPill("30 Days", periods.last30dUsers, Modifier.weight(1f))
                    CompactVisitorPill("This Year", periods.thisYearUsers, Modifier.weight(1f))
                }
            }
        }

        // 4) Active users per minute (last 30 minutes — GA4 Realtime)
        if (snap.realtimeMinutesSeries.isNotEmpty()) {
            item {
                ObsidianPanel {
                    SectionHeader(
                        title = "Active users per minute",
                        subtitle = "Last 30 minutes (GA4 Realtime)",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PillBarChart(
                        points = snap.realtimeMinutesSeries,
                        primaryColor = NelyticsEmeraldBright,
                        secondaryColor = CyanTelemetry,
                        emptyLabel = "Waiting for realtime minute buckets",
                    )
                }
            }
        }

        // 5) Strictly Live Screens Right Now
        item {
            ObsidianPanel(glowColor = CyanTelemetry) {
                SectionHeader(
                    title = "Live right now — Screens",
                    subtitle = "Active viewers watching right now",
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (watchingNow.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
                        Text(
                            text = "0 active screens right now. Names appear live when viewers open App or Web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                } else {
                    watchingNow.forEachIndexed { idx, item ->
                        val isWeb = item.platform.equals("WEB", ignoreCase = true)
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
                                            text = if (isWeb) "WEB" else "APP",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = badgeColor,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title.removePrefix("Screen: "),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                item.countryCode?.let { append("${MetricFormat.countryFlag(it)} • ") }
                                                append(item.detail)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = if (item.activeUsersCount > 0L) "${item.activeUsersCount}" else "Live",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor,
                                )
                            }
                            if (idx < watchingNow.lastIndex) {
                                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.55f), thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }

        // 6) Strictly Live Countries Right Now
        item {
            ObsidianPanel(glowColor = NelyticsEmeraldBright) {
                SectionHeader(
                    title = "Live right now — Countries",
                    subtitle = "Countries with active users right now",
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (rtCountries.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
                        Text(
                            text = "0 active countries right now. Updates live every 60s.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                } else {
                    val totalActive = rtCountries.sumOf { it.activeUsers }.coerceAtLeast(1L)
                    rtCountries.forEachIndexed { idx, c ->
                        val share = (c.activeUsers.toDouble() / totalActive.toDouble()) * 100.0
                        val color = when (idx) {
                            0 -> NelyticsEmeraldBright
                            1 -> CyanTelemetry
                            2 -> NelyticsGold
                            else -> OrangeWarm
                        }
                        ProgressMeterRow(
                            label = "${MetricFormat.countryFlag(c.countryCode)}  ${c.countryName}",
                            valueText = "${c.activeUsers} live (${String.format(Locale.US, "%.0f%%", share)})",
                            fraction = c.activeUsers.toFloat() / maxCountry.toFloat(),
                            barColor = color,
                        )
                    }
                }
            }
        }

        // 7) Auto-sync control card
        item {
            ObsidianPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Real-Time Auto-Sync",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Text(
                            text = when {
                                uiState.isRateLimitedCooling -> "Rate limit cooling • Resumes in ${uiState.rateLimitSecondsRemaining}s"
                                uiState.autoRefreshLive -> "Updates every 60s (quota-safe) • Next in ${uiState.secondsToNextLiveSync}s"
                                else -> "Auto-sync paused"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.isRateLimitedCooling) NelyticsGold else InkSecondary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onManualRefresh,
                            modifier = Modifier.testTag("live_manual_refresh_button"),
                        ) {
                            if (uiState.isLiveSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NelyticsEmeraldBright)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Sync")
                        }
                        Switch(
                            checked = uiState.autoRefreshLive,
                            onCheckedChange = { onToggleAutoRefresh() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OnEmerald,
                                checkedTrackColor = NelyticsEmeraldBright,
                            ),
                        )
                    }
                }
            }
        }

        // 8) Filter chips & live event stream (strictly live events only)
        if (snap.liveEvents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "all" to "All",
                        "platform_web" to "Web only",
                        "platform_app" to "App only",
                        "session" to "Screens",
                        "movie_play" to "Plays",
                        "app_open" to "Opens",
                        "registration" to "Sign-ups",
                        "login" to "Logins",
                        "error" to "Errors",
                    ).forEach { (key, label) ->
                        FilterChipPill(
                            label = label,
                            selected = uiState.liveCategoryFilter == key,
                            onClick = { onSelectCategory(key) },
                            accentColor = when (key) {
                                "error" -> CoralAlert
                                "platform_web" -> CyanTelemetry
                                else -> NelyticsEmeraldBright
                            },
                        )
                    }
                }
            }

            item {
                SectionHeader("Live Activity Stream", "Realtime events from last 30 min")
            }

            if (filteredEvents.isNotEmpty()) {
                item {
                    ObsidianPanel(contentPadding = PaddingValues(0.dp)) {
                        filteredEvents.forEachIndexed { idx, event ->
                            val isWeb = event.platform.equals("WEB", ignoreCase = true)
                            val accent = when (event.category) {
                                "registration", "login" -> NelyticsEmeraldBright
                                "movie_play" -> CyanTelemetry
                                "download" -> OrangeWarm
                                "error" -> CoralAlert
                                else -> NelyticsGold
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(accent),
                                        )
                                        Column {
                                            Text(
                                                event.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${if (isWeb) "WEB" else "APP"} • ${event.detail}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        event.countryCode?.let { cc ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(ObsidianElevated)
                                                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    cc,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = accent,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            event.timestampIso.takeLast(8),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkMuted,
                                        )
                                    }
                                }
                                if (idx < filteredEvents.lastIndex) {
                                    HorizontalDivider(
                                        color = ObsidianBorder,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(start = 35.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            PdfDownloadButton(
                label = "Download Live Snapshot PDF",
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("live_pdf_button"),
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun VisitorPeriodTile(
    label: String,
    value: Long?,
    accent: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) accent.copy(alpha = 0.14f) else ObsidianElevated)
            .border(1.dp, if (highlighted) accent.copy(alpha = 0.45f) else ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) accent else InkSecondary,
            )
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        }
        Text(
            text = MetricFormat.count(value),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = if (value == null) InkMuted else InkPrimary,
        )
    }
}

@Composable
private fun CompactVisitorPill(
    label: String,
    value: Long?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianElevated)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1,
        )
        Text(
            text = MetricFormat.compactCount(value),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (value == null) InkMuted else InkPrimary,
            maxLines = 1,
        )
    }
}
