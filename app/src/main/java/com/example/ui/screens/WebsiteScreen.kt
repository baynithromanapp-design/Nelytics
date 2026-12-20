package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DateRangeFilter
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothAreaChart
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeliBlue
import com.example.ui.theme.NeliCyan
import com.example.ui.theme.NeliOrange
import com.example.ui.theme.NeliPink
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.VioletSeries
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun WebsiteScreen(
    uiState: NelyticsUiState,
    onSelectRange: (DateRangeFilter) -> Unit,
    onToggleCurrency: () -> Unit,
    onOpenEarnTab: () -> Unit,
    onExportPdf: () -> Unit,
) {
    val web = uiState.snapshot.website
    val adsterra = uiState.snapshot.adsterra
    val rate = uiState.settings.exchangeRate
    val showTzs = uiState.showCurrencyInTzs
    val maxCountry = web.countries.maxOfOrNull { it.totalUsers ?: 0L }?.coerceAtLeast(1L) ?: 1L
    val spectrum = listOf(NeliCyan, NeliPink, VioletSeries, NeliOrange, NeliBlue)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("website_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ObsidianPanel {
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
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = NeliCyan, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                "NeliPlay Website",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                            )
                            Text(
                                text = when {
                                    web.configured -> "GA4 Property ${web.propertyId}"
                                    adsterra.apiConfigured -> "Adsterra connected • Website GA4 optional"
                                    else -> "Add secrets in AI Studio Secrets panel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                    }
                    FilterChipPill(
                        label = if (showTzs) "TZS" else "USD",
                        selected = showTzs,
                        onClick = onToggleCurrency,
                        accentColor = NeliOrange,
                    )
                }
            }
        }

        item {
            DateRangeBar(
                selected = uiState.selectedRange,
                onSelected = onSelectRange,
            )
        }

        // 2x2 YT Studio Metric Grid (Website Traffic + Adsterra Revenue)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmeraldHeroKpiCard(
                        title = "Adsterra revenue",
                        value = MetricFormat.currency(adsterra.selectedPeriodRevenueUsd, showTzs, rate),
                        subtitle = "${uiState.selectedRange.shortLabel} • Website ads",
                        icon = Icons.Rounded.MonetizationOn,
                        accentStyle = true,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenEarnTab,
                    )
                    EmeraldHeroKpiCard(
                        title = "Website visitors",
                        value = MetricFormat.compactCount(web.totalUsers),
                        subtitle = "${uiState.selectedRange.shortLabel} • GA4 web",
                        icon = Icons.Rounded.Public,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmeraldHeroKpiCard(
                        title = "Active web now",
                        value = MetricFormat.count(web.activeUsersNow),
                        subtitle = "Realtime visitors",
                        icon = Icons.Rounded.Sensors,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                    EmeraldHeroKpiCard(
                        title = "Page views",
                        value = MetricFormat.compactCount(web.pageViews ?: web.sessions),
                        subtitle = if (web.pageViews != null) "Total views" else "Web sessions",
                        icon = Icons.Rounded.RemoveRedEye,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Adsterra Daily Revenue Trend
        item {
            ObsidianPanel {
                SectionHeader(
                    title = "Adsterra earnings trend",
                    subtitle = if (adsterra.apiConfigured) {
                        "Daily USD • ${uiState.selectedRange.displayLabel}"
                    } else {
                        "Add ADSTERRA_API_KEY in AI Studio Secrets"
                    },
                    actionLabel = "Full Earn",
                    onActionClick = onOpenEarnTab,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SmoothAreaChart(
                    points = adsterra.dailyRevenueSeries,
                    lineColor = NeliOrange,
                    emptyLabel = if (adsterra.apiConfigured) "No Adsterra revenue data in this period" else "Awaiting ADSTERRA_API_KEY secret",
                )
            }
        }

        // Adsterra Key Totals
        item {
            ObsidianPanel {
                SectionHeader("Adsterra summary", "Publisher API v3 (Read-only)")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("Today", MetricFormat.currency(adsterra.revenueTodayUsd, showTzs, rate), NeliCyan)
                MetricStatRow("Yesterday", MetricFormat.currency(adsterra.revenueYesterdayUsd, showTzs, rate), NeliBlue)
                MetricStatRow("Last 7 days", MetricFormat.currency(adsterra.revenueLast7dUsd, showTzs, rate), NeliPink)
                MetricStatRow("Last 30 days", MetricFormat.currency(adsterra.revenueLast30dUsd, showTzs, rate), NeliOrange)
                MetricStatRow("This year / All", MetricFormat.currency(adsterra.revenueAllTimeUsd, showTzs, rate), NelyticsGold)
                MetricStatRow("Impressions", MetricFormat.count(adsterra.totalImpressions), NeliCyan)
                MetricStatRow("Clicks", MetricFormat.count(adsterra.totalClicks), NeliBlue)
                MetricStatRow("Avg CPM (USD)", MetricFormat.usd(adsterra.avgCpmUsd, decimals = 3), NeliPink, showDivider = false)
            }
        }

        // Adsterra Domains
        if (adsterra.domains.isNotEmpty()) {
            item {
                SectionHeader("Websites / Domains", "Earnings per Adsterra domain")
            }
            items(adsterra.domains, key = { it.id }) { domain ->
                ObsidianPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                domain.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                            )
                            Text(
                                "ID: ${domain.id} • ${MetricFormat.count(domain.impressions)} imps",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                        Text(
                            MetricFormat.currency(domain.revenueUsd, showTzs, rate),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = NeliOrange,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Clicks", MetricFormat.count(domain.clicks), NeliCyan)
                    MetricStatRow("CPM (USD)", MetricFormat.usd(domain.cpmUsd, decimals = 3), NeliPink, showDivider = false)
                }
            }
        }

        // Website GA4 Traffic Trend
        item {
            ObsidianPanel {
                SectionHeader(
                    title = "Website visitors trend",
                    subtitle = if (web.configured) "GA4 Property ${web.propertyId}" else "Add WEBSITE_GA4_PROPERTY_ID in AI Studio Secrets",
                )
                Spacer(modifier = Modifier.height(10.dp))
                SmoothAreaChart(
                    points = web.activitySeries,
                    lineColor = NeliCyan,
                    emptyLabel = if (web.configured) "No website traffic data yet" else "Awaiting WEBSITE_GA4_PROPERTY_ID secret",
                )
            }
        }

        // Website Top Countries
        if (web.countries.isNotEmpty()) {
            item {
                ObsidianPanel {
                    SectionHeader("Top website countries", "GA4 active users by country")
                    Spacer(modifier = Modifier.height(8.dp))
                    web.countries.take(7).forEachIndexed { idx, c ->
                        ProgressMeterRow(
                            label = "${MetricFormat.countryFlag(c.countryCode)}  ${c.countryName}",
                            valueText = MetricFormat.count(c.activeUsers ?: c.totalUsers),
                            fraction = ((c.activeUsers ?: c.totalUsers ?: 0L).toFloat() / maxCountry.toFloat()),
                            barColor = spectrum[idx % spectrum.size],
                        )
                    }
                }
            }
        }

        // Website Event Count & Engagement
        if (web.eventCount != null || web.activeUsers != null) {
            item {
                ObsidianPanel {
                    SectionHeader("GA4 Website Summary", "Matches Google Analytics Home")
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Active users", MetricFormat.count(web.activeUsers ?: web.totalUsers), NeliCyan)
                    MetricStatRow("Views", MetricFormat.compactCount(web.pageViews), NeliPink)
                    MetricStatRow("Event count", MetricFormat.compactCount(web.eventCount), NeliOrange)
                    MetricStatRow("Sessions", MetricFormat.compactCount(web.sessions), NelyticsGold, showDivider = false)
                }
            }
        }

        // Website Top Pages & Movies (matches GA4 "Views by Page title and screen")
        if (web.topPages.isNotEmpty()) {
            item {
                val maxViews = web.topPages.maxOfOrNull { it.plays ?: 0L }?.coerceAtLeast(1L) ?: 1L
                ObsidianPanel {
                    SectionHeader("Top pages & movies", "Views by page title & screen")
                    Spacer(modifier = Modifier.height(8.dp))
                    web.topPages.take(7).forEachIndexed { idx, page ->
                        ProgressMeterRow(
                            label = page.title,
                            valueText = MetricFormat.compactCount(page.plays),
                            fraction = (page.plays ?: 0L).toFloat() / maxViews.toFloat(),
                            barColor = spectrum[idx % spectrum.size],
                        )
                    }
                }
            }
        }

        // Website Top Cities (matches GA4 "Active users by City")
        if (web.cities.isNotEmpty()) {
            item {
                val maxCity = web.cities.maxOfOrNull { it.activeUsers }?.coerceAtLeast(1L) ?: 1L
                ObsidianPanel {
                    SectionHeader("Top cities", "Active users by city")
                    Spacer(modifier = Modifier.height(8.dp))
                    web.cities.take(7).forEachIndexed { idx, city ->
                        val ccPrefix = if (city.countryCode.isNotBlank()) "${MetricFormat.countryFlag(city.countryCode)}  " else ""
                        ProgressMeterRow(
                            label = "$ccPrefix${city.city}",
                            valueText = MetricFormat.count(city.activeUsers),
                            fraction = city.activeUsers.toFloat() / maxCity.toFloat(),
                            barColor = spectrum[idx % spectrum.size],
                        )
                    }
                }
            }
        }

        if (!web.configured && !adsterra.apiConfigured) {
            item {
                ObsidianPanel {
                    EmptyDataState(
                        icon = Icons.Rounded.TouchApp,
                        title = "Ready to connect NeliPlay Website",
                        description = "Add ADSTERRA_API_KEY and WEBSITE_GA4_PROPERTY_ID in the AI Studio Secrets panel to load real website visitors and Adsterra earnings.",
                    )
                }
            }
        }

        item {
            PdfDownloadButton(
                label = "Download Website & Adsterra PDF",
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("website_pdf_button"),
            )
        }

        item {
            Text(
                text = "Read-only Publisher API v3 & GA4 Data API • Private owner view",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}
