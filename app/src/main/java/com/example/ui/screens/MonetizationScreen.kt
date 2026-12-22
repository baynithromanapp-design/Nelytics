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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.ReportType
import com.example.data.local.PayoutRecordEntity
import com.example.data.local.PayoutStatus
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
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothAreaChart
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OnEmerald
import com.example.ui.viewmodel.NelyticsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonetizationScreen(
    uiState: NelyticsUiState,
    onSelectRange: (DateRangeFilter) -> Unit,
    onToggleCurrency: () -> Unit,
    onSavePayout: (PayoutRecordEntity) -> Unit,
    onDeletePayout: (PayoutRecordEntity) -> Unit,
    onVerifyHarakaPayOrder: (String) -> Unit,
    onCollectHarakaPay: (phone: String, amountText: String, description: String) -> Unit,
    onSyncHarakaPay: () -> Unit,
    onExportPdf: (ReportType) -> Unit,
) {
    var selectedProvider by remember { mutableStateOf("Combined") }
    var selectedTab by remember { mutableStateOf("Revenue") }
    var editingPayout by remember { mutableStateOf<PayoutRecordEntity?>(null) }
    var showPayoutDialog by remember { mutableStateOf(false) }

    val unity = uiState.snapshot.unity
    val adsterra = uiState.snapshot.adsterra
    val hp = uiState.snapshot.harakaPay
    val rate = uiState.settings.exchangeRate
    val fxRate = rate.usdToTzsRate.coerceAtLeast(1.0)
    val showTzs = uiState.showCurrencyInTzs
    val totalLedgerReported = uiState.payouts.sumOf { it.reportedRevenueUsd }
    val totalLedgerReceived = uiState.payouts.sumOf { it.receivedAmountUsd }
    val totalLedgerDiff = totalLedgerReported - totalLedgerReceived

    val hpTotalBalTzs: Double? = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
        (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
    } else null
    val hpActive = hpTotalBalTzs != null || hp.apiConfigured || hp.connected || hp.completedCount > 0 || hp.thisMonthTzs > 0.0 || hp.allTimeTzs > 0.0
    val hpRealMtdTzs: Double? = when {
        hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.thisMonthTzs)
        hp.thisMonthTzs > 0.0 -> hp.thisMonthTzs
        hpActive -> 0.0
        else -> null
    }
    val hpReal30dTzs: Double? = when {
        hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.last30dTzs)
        hp.last30dTzs > 0.0 -> hp.last30dTzs
        hpActive -> 0.0
        else -> null
    }
    val hpRealAllTzs: Double? = when {
        hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.allTimeTzs)
        hp.allTimeTzs > 0.0 -> hp.allTimeTzs
        hpActive -> 0.0
        else -> null
    }
    val hpTodayUsd: Double? = if (hpActive) hp.todayTzs / fxRate else null
    val hp7dUsd: Double? = if (hpActive) hp.thisWeekTzs / fxRate else null
    val hp30dUsd: Double? = hpReal30dTzs?.let { it / fxRate }
    val hpMonthUsd: Double? = hpRealMtdTzs?.let { it / fxRate }
    val hpAllUsd: Double? = hpRealAllTzs?.let { it / fxRate }

    val combinedToday = sumNullable(unity.revenueTodayUsd, adsterra.revenueTodayUsd, hpTodayUsd)
    val combined7d = sumNullable(unity.revenueLast7dUsd, adsterra.revenueLast7dUsd, hp7dUsd)
    val combined30d = sumNullable(unity.revenueLast30dUsd, adsterra.revenueLast30dUsd, hp30dUsd)
    val combinedThisMonth = sumNullable(unity.revenueThisMonthUsd, adsterra.revenueThisMonthUsd, hpMonthUsd)
    val combinedAll = sumNullable(unity.revenueAllTimeUsd, adsterra.revenueAllTimeUsd, hpAllUsd)
    val combinedImpressions = sumNullableLong(unity.totalImpressions, adsterra.totalImpressions)
    val formatTzsExact: (Double?) -> String = { v ->
        if (v == null) "—" else String.format(Locale.US, "TZS %,.0f", v)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("monetization_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange)
        }

        // Provider Switcher (Combined | HarakaPay | Unity Ads | Adsterra)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Combined", "HarakaPay", "Unity Ads", "Adsterra").forEach { provider ->
                    FilterChipPill(
                        label = if (provider == "HarakaPay") "HarakaPay (TZ)" else provider,
                        selected = selectedProvider == provider,
                        onClick = { selectedProvider = provider },
                        accentColor = when (provider) {
                            "Adsterra" -> NelyticsGold
                            "HarakaPay" -> NelyticsEmerald
                            "Combined" -> CyanTelemetry
                            else -> NelyticsEmerald
                        },
                    )
                }
                FilterChipPill(
                    label = if (showTzs) "TZS Est." else "USD",
                    selected = showTzs,
                    onClick = onToggleCurrency,
                    accentColor = NelyticsGold,
                )
            }
        }

        if (selectedProvider == "HarakaPay") {
            harakaPayContentItems(
                uiState = uiState,
                onVerifyOrder = onVerifyHarakaPayOrder,
                onCollectPayment = onCollectHarakaPay,
                onSyncHarakaPay = onSyncHarakaPay,
                onExportPdf = { onExportPdf(ReportType.HARAKAPAY_EARNINGS) },
            )
            item { Spacer(modifier = Modifier.height(12.dp)) }
            return@LazyColumn
        }

        if (selectedProvider == "Combined") {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmeraldHeroKpiCard(
                        title = "Adsterra (Web)",
                        value = MetricFormat.currency(
                            if (adsterra.apiConfigured) adsterra.revenueThisMonthUsd else null,
                            showTzs,
                            rate,
                        ),
                        subtitle = if (adsterra.apiConfigured) "This month real" else "Awaiting API key",
                        icon = Icons.Rounded.MonetizationOn,
                        accentStyle = false,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedProvider = "Adsterra" },
                    )
                    EmeraldHeroKpiCard(
                        title = "Unity Ads (App)",
                        value = MetricFormat.currency(unity.revenueThisMonthUsd, showTzs, rate),
                        subtitle = "This month live",
                        icon = Icons.Rounded.MonetizationOn,
                        accentStyle = true,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedProvider = "Unity Ads" },
                    )
                }
            }
            item {
                ObsidianPanel(
                    onClick = { selectedProvider = "HarakaPay" },
                    glowColor = if (hp.connected) NelyticsGold else null,
                    modifier = Modifier.fillMaxWidth().testTag("combined_harakapay_card"),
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
                                    contentDescription = "HarakaPay Direct",
                                    tint = NelyticsGold,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "HarakaPay Direct (TZ)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        hpTotalBalTzs != null -> {
                                            val w = String.format(Locale.US, "%,.0f", hp.walletBalanceTzs ?: 0.0)
                                            val f = String.format(Locale.US, "%,.0f", hp.floatBalanceTzs ?: 0.0)
                                            "Wallet $w + Float $f TZS"
                                        }
                                        hp.apiConfigured -> "Tap to open HarakaPay details"
                                        else -> "Awaiting HARAKAPAY_API_KEY"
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
                                text = when {
                                    hpRealMtdTzs == null -> "—"
                                    showTzs -> formatTzsExact(hpRealMtdTzs)
                                    else -> MetricFormat.usd(hpMonthUsd)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = NelyticsGold,
                            )
                            Text(
                                text = if (showTzs) "Real TZS" else "USD est. • tap",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader(
                        title = "Combined earnings",
                        subtitle = "Unity Ads + Adsterra + HarakaPay (TZ)",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Today", MetricFormat.currency(combinedToday, showTzs, rate), NelyticsEmerald)
                    MetricStatRow("Last 7 Days", MetricFormat.currency(combined7d, showTzs, rate), CyanTelemetry)
                    MetricStatRow("Last 30 Days", MetricFormat.currency(combined30d, showTzs, rate), NelyticsGold)
                    MetricStatRow("This Month", MetricFormat.currency(combinedThisMonth, showTzs, rate), CyanTelemetry)
                    MetricStatRow("All Available History", MetricFormat.currency(combinedAll, showTzs, rate), NelyticsEmerald)
                    MetricStatRow("Total Impressions", MetricFormat.count(combinedImpressions), CyanTelemetry)
                    MetricStatRow("Forecast (Unity MTD)", MetricFormat.currency(unity.forecastMonthUsd, showTzs, rate), NelyticsGold, showDivider = false)
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader("By source (Last 30 Days)")
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Unity Ads (NeliPlay App)", MetricFormat.currency(unity.revenueLast30dUsd, showTzs, rate), NelyticsEmerald)
                    MetricStatRow("Unity Observed eCPM", MetricFormat.usd(unity.observedEcpmUsd), CyanTelemetry)
                    MetricStatRow("Unity Fill Rate", MetricFormat.percent(unity.fillRatePct), NelyticsEmerald)
                    MetricStatRow("Adsterra (NeliPlay Website)", MetricFormat.currency(if (adsterra.apiConfigured) adsterra.revenueLast30dUsd else null, showTzs, rate), NelyticsGold)
                    MetricStatRow("Adsterra Avg CPM", MetricFormat.usd(if (adsterra.apiConfigured) adsterra.avgCpmUsd else null, decimals = 3), NelyticsGold)
                    MetricStatRow("Adsterra Avg CTR", MetricFormat.percent(if (adsterra.apiConfigured) adsterra.avgCtrPct else null, decimals = 2), CyanTelemetry)
                    MetricStatRow(
                        "HarakaPay Direct (TZ)",
                        when {
                            hpReal30dTzs == null -> "—"
                            showTzs -> formatTzsExact(hpReal30dTzs)
                            else -> "${MetricFormat.usd(hp30dUsd)} (${formatTzsExact(hpReal30dTzs)})"
                        },
                        NelyticsGold,
                        showDivider = false,
                    )
                }
            }
            item {
                ObsidianPanel(
                    onClick = { selectedProvider = "HarakaPay" },
                    borderColor = NelyticsGold.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth().testTag("combined_harakapay_section"),
                ) {
                    SectionHeader(
                        title = "HarakaPay (TZ) breakdown",
                        subtitle = if (hp.connected) "Live mobile money earnings • tap to manage" else "Tap to connect or verify orders",
                        actionLabel = "Open",
                        onActionClick = { selectedProvider = "HarakaPay" },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Wallet Balance", formatTzsExact(hp.walletBalanceTzs), NelyticsEmerald)
                    MetricStatRow("Float Balance", formatTzsExact(hp.floatBalanceTzs), CyanTelemetry)
                    MetricStatRow(
                        "Total Balance (Wallet + Float)",
                        when {
                            hpTotalBalTzs == null -> "—"
                            showTzs -> formatTzsExact(hpTotalBalTzs)
                            else -> "${formatTzsExact(hpTotalBalTzs)} (${MetricFormat.usd(hpTotalBalTzs / fxRate)})"
                        },
                        NelyticsGold,
                    )
                    MetricStatRow("This Month (Completed)", formatTzsExact(if (hpActive) hp.thisMonthTzs else null), NelyticsEmerald)
                    MetricStatRow("All-Time (Completed)", formatTzsExact(if (hpActive) hp.allTimeTzs else null), CyanTelemetry)
                    MetricStatRow(
                        "Completed Orders",
                        if (hpActive) "${hp.completedCount} (${hp.uniqueCompletedPayers} payers)" else "—",
                        InkPrimary,
                        showDivider = false,
                    )
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader(
                        title = "Monthly PDF Downloads",
                        subtitle = "Branded reports with Nelytics watermark",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PdfDownloadButton(
                        label = "Combined Monthly Earnings PDF",
                        onClick = { onExportPdf(ReportType.MONTHLY_EARNINGS_COMBINED) },
                        modifier = Modifier.fillMaxWidth().testTag("earn_combined_pdf_button"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PdfDownloadButton(
                            label = "Unity App PDF",
                            outlined = true,
                            onClick = { onExportPdf(ReportType.UNITY_REVENUE) },
                            modifier = Modifier.weight(1f),
                        )
                        PdfDownloadButton(
                            label = "Adsterra Web PDF",
                            outlined = true,
                            onClick = { onExportPdf(ReportType.ADSTERRA_REVENUE) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PdfDownloadButton(
                        label = "HarakaPay Direct (TZ) PDF",
                        outlined = true,
                        onClick = { onExportPdf(ReportType.HARAKAPAY_EARNINGS) },
                        modifier = Modifier.fillMaxWidth().testTag("earn_harakapay_pdf_button"),
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
            return@LazyColumn
        }

        if (selectedProvider == "Adsterra") {
            item {
                ObsidianPanel(borderColor = NelyticsGold.copy(alpha = 0.45f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NelyticsGold, modifier = Modifier.size(18.dp))
                        Text(
                            if (adsterra.apiConfigured) "Adsterra Publisher API v3 (Connected)" else "Adsterra Publisher API v3",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = NelyticsGold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        if (adsterra.apiConfigured) {
                            "Read-only website earnings, domains & placements."
                        } else {
                            "Add ADSTERRA_API_KEY in AI Studio Secrets panel to load real Adsterra earnings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmeraldHeroKpiCard(
                        title = if (showTzs) "All-Time (TZS)" else "All-Time Total",
                        value = MetricFormat.currency(adsterra.revenueAllTimeUsd, showTzs, rate),
                        subtitle = if (showTzs) "USD ${MetricFormat.usd(adsterra.revenueAllTimeUsd, 4)}" else "Full Adsterra history",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentStyle = true,
                        modifier = Modifier.weight(1f).testTag("adsterra_all_time_card"),
                    )
                    EmeraldHeroKpiCard(
                        title = uiState.selectedRange.shortLabel + if (showTzs) " (TZS)" else " Revenue",
                        value = MetricFormat.currency(adsterra.selectedPeriodRevenueUsd, showTzs, rate),
                        subtitle = "This Month ${MetricFormat.currency(adsterra.revenueThisMonthUsd, showTzs, rate)}",
                        icon = Icons.Rounded.MonetizationOn,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("adsterra_period_card"),
                    )
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader(
                        title = "Adsterra Revenue Trend",
                        subtitle = if (showTzs) "ESTIMATE in TZS" else "USD — Source-of-truth currency",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SmoothAreaChart(
                        points = adsterra.dailyRevenueSeries,
                        lineColor = NelyticsGold,
                        emptyLabel = if (adsterra.apiConfigured) "No Adsterra data in this range" else "Awaiting ADSTERRA_API_KEY secret",
                    )
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader("Adsterra Revenue Breakdown")
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Today", MetricFormat.currency(adsterra.revenueTodayUsd, showTzs, rate), NelyticsEmerald)
                    MetricStatRow("Yesterday", MetricFormat.currency(adsterra.revenueYesterdayUsd, showTzs, rate), CyanTelemetry)
                    MetricStatRow("Last 7 Days", MetricFormat.currency(adsterra.revenueLast7dUsd, showTzs, rate), CyanTelemetry)
                    MetricStatRow("Last 30 Days", MetricFormat.currency(adsterra.revenueLast30dUsd, showTzs, rate), NelyticsGold)
                    MetricStatRow("This Month", MetricFormat.currency(adsterra.revenueThisMonthUsd, showTzs, rate), NelyticsGold)
                    MetricStatRow("Last Month", MetricFormat.currency(adsterra.revenueLastMonthUsd, showTzs, rate), InkSecondary)
                    MetricStatRow("This Year", MetricFormat.currency(adsterra.revenueThisYearUsd, showTzs, rate), CyanTelemetry)
                    MetricStatRow("All Available History", MetricFormat.currency(adsterra.revenueAllTimeUsd, showTzs, rate), NelyticsEmerald, showDivider = false)
                }
            }
            item {
                ObsidianPanel {
                    SectionHeader("Delivery & Efficiency")
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Impressions", MetricFormat.count(adsterra.totalImpressions), CyanTelemetry)
                    MetricStatRow("Clicks", MetricFormat.count(adsterra.totalClicks), NelyticsEmerald)
                    MetricStatRow("Avg CTR", MetricFormat.percent(adsterra.avgCtrPct, decimals = 2), NelyticsGold)
                    MetricStatRow("Avg CPM (USD)", MetricFormat.usd(adsterra.avgCpmUsd, decimals = 3), NelyticsEmerald, showDivider = false)
                }
            }
            if (adsterra.domains.isNotEmpty()) {
                item { SectionHeader("Domains", "Website breakdown") }
                items(adsterra.domains, key = { "dom_${it.id}" }) { d ->
                    ObsidianPanel {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                Text("ID: ${d.id}", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            }
                            Text(MetricFormat.currency(d.revenueUsd, showTzs, rate), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NelyticsGold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Impressions", MetricFormat.count(d.impressions), CyanTelemetry)
                        MetricStatRow("Clicks", MetricFormat.count(d.clicks), NelyticsEmerald)
                        MetricStatRow("CPM (USD)", MetricFormat.usd(d.cpmUsd, decimals = 3), NelyticsGold, showDivider = false)
                    }
                }
            }
            if (adsterra.placements.isNotEmpty()) {
                item { SectionHeader("Placements", "Ad units performance") }
                items(adsterra.placements, key = { "plc_${it.id}" }) { p ->
                    ObsidianPanel {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                Text("ID: ${p.id}", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            }
                            Text(MetricFormat.currency(p.revenueUsd, showTzs, rate), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NelyticsGold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Impressions", MetricFormat.count(p.impressions), CyanTelemetry)
                        MetricStatRow("Clicks", MetricFormat.count(p.clicks), NelyticsEmerald)
                        MetricStatRow("CPM (USD)", MetricFormat.usd(p.cpmUsd, decimals = 3), NelyticsGold, showDivider = false)
                    }
                }
            }
            if (adsterra.byCountry.isNotEmpty()) {
                item {
                    val maxRev = adsterra.byCountry.maxOfOrNull { it.revenueUsd ?: 0.0 }?.coerceAtLeast(0.0001) ?: 1.0
                    ObsidianPanel {
                        SectionHeader("Top Adsterra Countries", "Website earnings by country")
                        Spacer(modifier = Modifier.height(6.dp))
                        adsterra.byCountry.take(8).forEach { c ->
                            ProgressMeterRow(
                                label = "${MetricFormat.countryFlag(c.countryCode)}  ${c.countryName}",
                                valueText = MetricFormat.currency(c.revenueUsd, showTzs, rate),
                                fraction = ((c.revenueUsd ?: 0.0) / maxRev).toFloat(),
                                barColor = NelyticsGold,
                            )
                        }
                    }
                }
            }
            item {
                PdfDownloadButton(
                    label = "Download Adsterra Monthly PDF",
                    onClick = { onExportPdf(ReportType.ADSTERRA_REVENUE) },
                    modifier = Modifier.fillMaxWidth().testTag("adsterra_pdf_button"),
                )
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
            return@LazyColumn
        }

        // Security & Active Unity Configuration Banner
        item {
            ObsidianPanel(borderColor = NelyticsEmerald.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NelyticsEmerald, modifier = Modifier.size(18.dp))
                        Text("Unity Ads (Active Provider)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NelyticsEmerald)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Game ID: ${UnityConfig.GAME_ID}  •  Org Core ID: ${UnityConfig.ORGANIZATION_CORE_ID}",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                )
                Text(
                    "Read-only Unity Monetization Stats • Private owner dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Revenue", "Placements", "Payouts").forEach { tab ->
                    FilterChipPill(
                        label = tab,
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        accentColor = if (tab == "Payouts") NelyticsGold else NelyticsEmerald,
                    )
                }
            }
        }

        when (selectedTab) {
            "Revenue" -> {
                item {
                    ObsidianPanel {
                        SectionHeader(
                            title = "Unity Revenue Trend",
                            subtitle = if (showTzs) {
                                "ESTIMATE in TZS (1 USD = ${rate.usdToTzsRate} TZS • ${rate.sourceLabel})"
                            } else {
                                "USD — Source-of-truth currency"
                            },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SmoothAreaChart(
                            points = unity.dailyRevenueSeries,
                            lineColor = CyanTelemetry,
                            emptyLabel = "Awaiting Unity Monetization Stats API",
                        )
                    }
                }

                item {
                    ObsidianPanel {
                        SectionHeader(
                            title = "Revenue Breakdown",
                            subtitle = "Converted TZS values are estimates, not bank payouts",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Today", MetricFormat.currency(unity.revenueTodayUsd, showTzs, rate), NelyticsEmerald)
                        MetricStatRow("Yesterday", MetricFormat.currency(unity.revenueYesterdayUsd, showTzs, rate), CyanTelemetry)
                        MetricStatRow("Last 7 Days", MetricFormat.currency(unity.revenueLast7dUsd, showTzs, rate), CyanTelemetry)
                        MetricStatRow("Last 30 Days", MetricFormat.currency(unity.revenueLast30dUsd, showTzs, rate), NelyticsEmerald)
                        MetricStatRow("This Month", MetricFormat.currency(unity.revenueThisMonthUsd, showTzs, rate), NelyticsGold)
                        MetricStatRow("Last Month", MetricFormat.currency(unity.revenueLastMonthUsd, showTzs, rate), InkSecondary)
                        MetricStatRow("This Year", MetricFormat.currency(unity.revenueThisYearUsd, showTzs, rate), CyanTelemetry)
                        MetricStatRow("All Available History", MetricFormat.currency(unity.revenueAllTimeUsd, showTzs, rate), NelyticsEmerald)
                        MetricStatRow(
                            "Forecast (ESTIMATE)",
                            MetricFormat.currency(unity.forecastMonthUsd, showTzs, rate),
                            NelyticsGold,
                            helper = "Clearly labeled projection when API connected",
                            showDivider = false,
                        )
                    }
                }

                item {
                    ObsidianPanel {
                        SectionHeader("Delivery & Efficiency Metrics")
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Ad Requests", MetricFormat.count(unity.totalRequests), CyanTelemetry)
                        MetricStatRow("Ad Starts", MetricFormat.count(unity.totalStarts), CyanTelemetry)
                        MetricStatRow("Ad Views / Impressions", MetricFormat.count(unity.totalImpressions), NelyticsEmerald)
                        MetricStatRow("Observed eCPM (USD)", MetricFormat.usd(unity.observedEcpmUsd), NelyticsGold)
                        MetricStatRow("Fill Rate", MetricFormat.percent(unity.fillRatePct), CyanTelemetry)
                        MetricStatRow("ARPU (USD)", MetricFormat.usd(unity.arpuUsd, decimals = 4), NelyticsEmerald, showDivider = false)
                    }
                }

                item {
                    ObsidianPanel {
                        SectionHeader(
                            title = "Exchange Rate (USD → TZS)",
                            subtitle = "${rate.sourceLabel} • Updated: ${rate.updatedDateIso}",
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        MetricStatRow(
                            "Stored Rate",
                            String.format(Locale.US, "1 USD = %,.1f TZS", rate.usdToTzsRate),
                            NelyticsGold,
                            helper = "Used for estimates only — never confirmed payouts",
                            showDivider = false,
                        )
                    }
                }
            }

            "Placements" -> {
                item {
                    SectionHeader(
                        title = "Ad Format Performance",
                        subtitle = "Rewarded, Interstitial & Banner placement IDs",
                    )
                }
                items(unity.placements, key = { it.placementId }) { p ->
                    ObsidianPanel {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(p.format, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                Text(p.placementId, style = MaterialTheme.typography.labelMedium, color = NelyticsEmerald)
                            }
                            Text(
                                text = MetricFormat.currency(p.revenueUsd, showTzs, rate),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (p.revenueUsd == null) InkMuted else NelyticsGold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Requests", MetricFormat.count(p.requests), CyanTelemetry)
                        MetricStatRow("Ad Starts", MetricFormat.count(p.starts), CyanTelemetry)
                        MetricStatRow("Impressions", MetricFormat.count(p.impressions), NelyticsEmerald)
                        MetricStatRow("eCPM (USD)", MetricFormat.usd(p.ecpmUsd), NelyticsGold)
                        MetricStatRow(
                            "Fill Rate",
                            MetricFormat.percent(p.fillRatePct),
                            CyanTelemetry,
                            helper = "Calculated only when source supplies valid request/impression data",
                            showDivider = false,
                        )
                    }
                }
            }

            "Payouts" -> {
                item {
                    ObsidianPanel(borderColor = NelyticsGold.copy(alpha = 0.45f)) {
                        SectionHeader(
                            title = "Owner Payout Ledger",
                            subtitle = "Saved on device • Never assumes bank receipt from ad stats",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        MetricStatRow("Reported Unity (Ledger USD)", MetricFormat.usd(totalLedgerReported), CyanTelemetry)
                        MetricStatRow("Received Payouts (USD)", MetricFormat.usd(totalLedgerReceived), NelyticsEmerald)
                        MetricStatRow(
                            "Outstanding Difference",
                            MetricFormat.usd(totalLedgerDiff),
                            if (totalLedgerDiff > 0.01) NelyticsGold else NelyticsEmerald,
                            showDivider = false,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                editingPayout = null
                                showPayoutDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                            modifier = Modifier.fillMaxWidth().testTag("add_payout_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Record Unity Payout", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (uiState.payouts.isEmpty()) {
                    item {
                        ObsidianPanel {
                            EmptyDataState(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = "No payout records entered yet",
                                description = "Add confirmed bank transfers or pending Unity invoices to reconcile reported revenue vs received funds.",
                            )
                        }
                    }
                } else {
                    items(uiState.payouts, key = { it.id }) { rec ->
                        val statusColor = when (rec.payoutStatus) {
                            PayoutStatus.PAID -> NelyticsEmerald
                            PayoutStatus.PARTIAL -> NelyticsGold
                            PayoutStatus.PENDING -> CyanTelemetry
                            PayoutStatus.HOLD -> CoralAlert
                        }
                        ObsidianPanel {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.periodLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                    Text("${rec.paymentDateIso} • ${rec.provider}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColor.copy(alpha = 0.16f))
                                        .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(rec.payoutStatus.label, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            MetricStatRow("Reported Revenue", MetricFormat.usd(rec.reportedRevenueUsd), CyanTelemetry)
                            MetricStatRow("Amount Received", MetricFormat.usd(rec.receivedAmountUsd), NelyticsEmerald)
                            MetricStatRow("Difference", MetricFormat.usd(rec.differenceUsd), if (rec.differenceUsd > 0.01) NelyticsGold else NelyticsEmerald)
                            if (rec.referenceCode.isNotBlank()) {
                                MetricStatRow("Reference", rec.referenceCode, InkSecondary, showDivider = false)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                IconButton(
                                    onClick = {
                                        editingPayout = rec
                                        showPayoutDialog = true
                                    },
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit payout", tint = CyanTelemetry, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeletePayout(rec) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete payout", tint = CoralAlert, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (unity.byCountry.isNotEmpty() && selectedTab == "Revenue") {
            item {
                val maxRev = unity.byCountry.maxOfOrNull { it.revenueUsd ?: 0.0 }?.coerceAtLeast(0.0001) ?: 1.0
                ObsidianPanel {
                    SectionHeader("Top Unity Revenue Countries", "App ad earnings by country")
                    Spacer(modifier = Modifier.height(6.dp))
                    unity.byCountry.take(8).forEach { c ->
                        ProgressMeterRow(
                            label = "${MetricFormat.countryFlag(c.countryCode)}  ${c.countryName}",
                            valueText = MetricFormat.currency(c.revenueUsd, showTzs, rate),
                            fraction = ((c.revenueUsd ?: 0.0) / maxRev).toFloat(),
                            barColor = NelyticsEmerald,
                        )
                    }
                }
            }
        }
        item {
            PdfDownloadButton(
                label = "Download Unity Monthly PDF",
                onClick = { onExportPdf(ReportType.UNITY_REVENUE) },
                modifier = Modifier.fillMaxWidth().testTag("unity_pdf_button"),
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showPayoutDialog) {
        PayoutEditorDialog(
            initial = editingPayout,
            onDismiss = { showPayoutDialog = false },
            onSave = { rec ->
                onSavePayout(rec)
                showPayoutDialog = false
            },
        )
    }
}

@Composable
private fun PayoutEditorDialog(
    initial: PayoutRecordEntity?,
    onDismiss: () -> Unit,
    onSave: (PayoutRecordEntity) -> Unit,
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var period by remember { mutableStateOf(initial?.periodLabel ?: "") }
    var reported by remember { mutableStateOf(initial?.reportedRevenueUsd?.toString() ?: "") }
    var received by remember { mutableStateOf(initial?.receivedAmountUsd?.toString() ?: "") }
    var dateIso by remember { mutableStateOf(initial?.paymentDateIso ?: todayIso) }
    var status by remember { mutableStateOf(initial?.payoutStatus ?: PayoutStatus.PENDING) }
    var ref by remember { mutableStateOf(initial?.referenceCode ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = NelyticsEmerald)
                Text(if (initial == null) "Add Payout Record" else "Edit Payout Record", color = InkPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = period,
                    onValueChange = { period = it },
                    label = { Text("Period (e.g. Nov 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payout_period_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reported,
                        onValueChange = { reported = it },
                        label = { Text("Reported USD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = received,
                        onValueChange = { received = it },
                        label = { Text("Received USD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text("Payment Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PayoutStatus.entries.forEach { st ->
                        FilterChipPill(
                            label = st.label,
                            selected = status == st,
                            onClick = { status = st },
                            accentColor = NelyticsGold,
                        )
                    }
                }
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("Bank / Invoice Reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CoralAlert) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val repVal = reported.toDoubleOrNull()
                    val recVal = received.toDoubleOrNull()
                    if (period.isBlank() || repVal == null || recVal == null) {
                        errorMsg = "Enter period and valid USD amounts."
                        return@Button
                    }
                    onSave(
                        PayoutRecordEntity(
                            id = initial?.id ?: 0L,
                            periodLabel = period.trim(),
                            reportedRevenueUsd = repVal.coerceAtLeast(0.0),
                            receivedAmountUsd = recVal.coerceAtLeast(0.0),
                            paymentDateIso = dateIso.trim().ifBlank { todayIso },
                            status = status.name,
                            referenceCode = ref.trim(),
                            notes = notes.trim(),
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                modifier = Modifier.testTag("save_payout_button"),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = InkSecondary) }
        },
    )
}

private fun sumNullable(vararg values: Double?): Double? {
    val nonNull = values.filterNotNull()
    return if (nonNull.isEmpty()) null else nonNull.sum()
}

private fun sumNullableLong(a: Long?, b: Long?): Long? =
    if (a == null && b == null) null else (a ?: 0L) + (b ?: 0L)
