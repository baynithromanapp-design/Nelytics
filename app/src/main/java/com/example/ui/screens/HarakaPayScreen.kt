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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SendToMobile
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateRangeFilter
import com.example.data.model.HarakaPayTx
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothAreaChart
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OnEmerald
import com.example.ui.viewmodel.NelyticsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtTzs(value: Double?): String =
    if (value == null) "—" else String.format(Locale.US, "TZS %,.0f", value)

private fun fmtTzsCompact(value: Double?): String {
    if (value == null) return "—"
    return when {
        value >= 1_000_000.0 -> String.format(Locale.US, "TZS %.2fM", value / 1_000_000.0)
        value >= 10_000.0 -> String.format(Locale.US, "TZS %.1fK", value / 1_000.0)
        else -> String.format(Locale.US, "TZS %,.0f", value)
    }
}

private fun fmtTxDate(tx: HarakaPayTx): String {
    val iso = tx.completedAtIso.ifBlank { tx.createdAtIso }
    if (iso.isNotBlank()) return iso.replace("T", " ").take(16)
    if (tx.completedEpochMs > 0L) {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(tx.completedEpochMs))
    }
    return "Completed"
}

/**
 * Standalone HarakaPay Direct Payments screen (route = "harakapay").
 */
@Composable
fun HarakaPayScreen(
    uiState: NelyticsUiState,
    onSelectRange: (DateRangeFilter) -> Unit,
    onVerifyOrder: (String) -> Unit,
    onCollectPayment: (phone: String, amountText: String, description: String) -> Unit,
    onSyncHarakaPay: () -> Unit,
    onExportPdf: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("harakapay_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange)
        }
        harakaPayContentItems(
            uiState = uiState,
            onVerifyOrder = onVerifyOrder,
            onCollectPayment = onCollectPayment,
            onSyncHarakaPay = onSyncHarakaPay,
            onExportPdf = onExportPdf,
        )
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

/**
 * Reusable HarakaPay section items embedded in both the standalone screen and the Earn Center tab.
 */
fun LazyListScope.harakaPayContentItems(
    uiState: NelyticsUiState,
    onVerifyOrder: (String) -> Unit,
    onCollectPayment: (phone: String, amountText: String, description: String) -> Unit,
    onSyncHarakaPay: () -> Unit,
    onExportPdf: () -> Unit,
) {
    val hp = uiState.snapshot.harakaPay
    val statusColor = when {
        hp.connected -> NelyticsEmeraldBright
        hp.apiConfigured -> CoralAlert
        else -> NelyticsGold
    }
    val statusText = when {
        hp.connected -> "Connected • Live"
        hp.apiConfigured -> "Connection Error"
        else -> "Add HARAKAPAY_API_KEY"
    }

    // 1) Status + TZ Only Notice
    item {
        ObsidianPanel(borderColor = statusColor.copy(alpha = 0.45f)) {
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
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "HarakaPay Direct Payments",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Text(
                            text = "TZ Tanzania Only (TZS) • Completed only",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                    )
                }
            }
            if (!hp.apiConfigured) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add your HARAKAPAY_API_KEY in the AI Studio Secrets panel to connect live balances and payments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
            }
            if (!hp.errorMessage.isNullOrBlank() && hp.apiConfigured) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                    Text(hp.errorMessage, style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                }
            }
        }
    }

    // 2) Combined Total Balance (Wallet + Float) + Breakdown Cards
    val totalBalTzs = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
        (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
    } else null
    val rateUsd = uiState.settings.exchangeRate.usdToTzsRate.coerceAtLeast(1.0)
    val totalBalDisplay = when {
        totalBalTzs == null -> "—"
        uiState.showCurrencyInTzs -> fmtTzs(totalBalTzs)
        else -> String.format(Locale.US, "$%,.2f", totalBalTzs / rateUsd)
    }
    val totalBalAlt = when {
        totalBalTzs == null -> "Awaiting HarakaPay API"
        uiState.showCurrencyInTzs -> String.format(Locale.US, "≈ $%,.2f USD (Wallet + Float)", totalBalTzs / rateUsd)
        else -> "${fmtTzs(totalBalTzs)} (Wallet + Float)"
    }
    item {
        EmeraldHeroKpiCard(
            title = "Total Balance (Wallet + Float)",
            value = totalBalDisplay,
            subtitle = totalBalAlt,
            icon = Icons.Rounded.AccountBalanceWallet,
            accentStyle = true,
            modifier = Modifier.fillMaxWidth().testTag("harakapay_total_balance_card"),
        )
    }
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmeraldHeroKpiCard(
                title = "Wallet balance",
                value = fmtTzsCompact(hp.walletBalanceTzs),
                subtitle = if (hp.connected) "Live HarakaPay TZS" else "Awaiting API",
                icon = Icons.Rounded.AccountBalanceWallet,
                accentStyle = false,
                modifier = Modifier.weight(1f).testTag("harakapay_wallet_card"),
            )
            EmeraldHeroKpiCard(
                title = "Float balance",
                value = fmtTzsCompact(hp.floatBalanceTzs),
                subtitle = "Available settlement",
                icon = Icons.Rounded.Payments,
                accentStyle = false,
                modifier = Modifier.weight(1f).testTag("harakapay_float_card"),
            )
        }
    }

    // 3) Completed Earnings KPI (Selected Range)
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmeraldHeroKpiCard(
                title = "Gross (${uiState.selectedRange.shortLabel})",
                value = fmtTzsCompact(hp.selectedRangeGrossTzs),
                subtitle = "${hp.selectedRangeCount} completed tx",
                icon = Icons.Rounded.CheckCircle,
                accentStyle = false,
                modifier = Modifier.weight(1f),
            )
            EmeraldHeroKpiCard(
                title = "Net (${uiState.selectedRange.shortLabel})",
                value = fmtTzsCompact(hp.selectedRangeNetTzs),
                subtitle = "Fees: ${fmtTzsCompact(hp.selectedRangeFeesTzs)}",
                icon = Icons.Rounded.ReceiptLong,
                accentStyle = false,
                modifier = Modifier.weight(1f),
            )
        }
    }

    // 4) Time-based Earnings Breakdown (Today, Yesterday, This Week, 1M, MTD, 1Y, All)
    item {
        ObsidianPanel {
            SectionHeader(
                title = "Completed Earnings by Time",
                subtitle = "Tanzania (TZS) • Only status = completed counted",
            )
            Spacer(modifier = Modifier.height(6.dp))
            MetricStatRow("Today", fmtTzs(hp.todayTzs), NelyticsEmeraldBright)
            MetricStatRow("Yesterday", fmtTzs(hp.yesterdayTzs), CyanTelemetry)
            MetricStatRow("This Week (7D)", fmtTzs(hp.thisWeekTzs), NelyticsEmeraldBright)
            MetricStatRow("Last 30 Days (1M)", fmtTzs(hp.last30dTzs), NelyticsGold)
            MetricStatRow("This Month (MTD)", fmtTzs(hp.thisMonthTzs), NelyticsEmerald)
            MetricStatRow("Last Month", fmtTzs(hp.lastMonthTzs), InkSecondary)
            MetricStatRow("This Year (1Y)", fmtTzs(hp.thisYearTzs), CyanTelemetry)
            MetricStatRow("All Time (Gross)", fmtTzs(hp.allTimeTzs), NelyticsEmeraldBright)
            MetricStatRow("All Time (Net after fees)", fmtTzs(hp.totalNetCompletedTzs), NelyticsGold)
            MetricStatRow("Completed Transactions", "${hp.completedCount} (${hp.selectedRangeCount} in range)", CyanTelemetry)
            MetricStatRow(
                "Total Payers (Unique Phones)",
                if (hp.uniqueCompletedPayers > 0) "${hp.uniqueCompletedPayers} (${hp.selectedRangeUniquePayers} in range)" else if (hp.completedCount > 0) "Phone not returned by API" else "0",
                NelyticsEmeraldBright,
                showDivider = false,
            )
        }
    }

    // 5) Daily Trend Chart
    item {
        ObsidianPanel {
            SectionHeader(
                title = "Daily Direct Payment Trend",
                subtitle = "${uiState.selectedRange.displayLabel} (TZS)",
            )
            Spacer(modifier = Modifier.height(10.dp))
            SmoothAreaChart(
                points = hp.dailySeries,
                lineColor = NelyticsEmeraldBright,
                emptyLabel = "No completed HarakaPay transactions in this range",
            )
        }
    }

    // 6) Interactive Section: Completed Transactions | Collect (USSD)
    item {
        HarakaPayInteractivePanel(
            uiState = uiState,
            onVerifyOrder = onVerifyOrder,
            onCollectPayment = onCollectPayment,
            onSyncHarakaPay = onSyncHarakaPay,
        )
    }

    // 7) PDF Export with Nelytics watermark
    item {
        PdfDownloadButton(
            label = "Download HarakaPay Statement PDF",
            onClick = onExportPdf,
            modifier = Modifier.fillMaxWidth().testTag("harakapay_pdf_button"),
        )
    }
}

@Composable
private fun HarakaPayInteractivePanel(
    uiState: NelyticsUiState,
    onVerifyOrder: (String) -> Unit,
    onCollectPayment: (phone: String, amountText: String, description: String) -> Unit,
    onSyncHarakaPay: () -> Unit,
) {
    val hp = uiState.snapshot.harakaPay
    var subTab by remember { mutableStateOf("Completed") }
    var orderIdInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("NeliPlay subscription") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChipPill(
                label = "Completed (${hp.completedCount})",
                selected = subTab == "Completed",
                onClick = { subTab = "Completed" },
                accentColor = NelyticsEmerald,
            )
            FilterChipPill(
                label = "Verify Order",
                selected = subTab == "Verify",
                onClick = { subTab = "Verify" },
                accentColor = CyanTelemetry,
            )
            FilterChipPill(
                label = "Collect (USSD TZ)",
                selected = subTab == "Collect",
                onClick = { subTab = "Collect" },
                accentColor = NelyticsGold,
            )
        }

        uiState.harakaPayFeedback?.let { fb ->
            val fbColor = if (uiState.harakaPayFeedbackOk == true) NelyticsEmeraldBright else CoralAlert
            ObsidianPanel(
                borderColor = fbColor.copy(alpha = 0.5f),
                contentPadding = PaddingValues(12.dp),
            ) {
                Text(fb, style = MaterialTheme.typography.bodySmall, color = fbColor)
            }
        }

        when (subTab) {
            "Completed" -> {
                ObsidianPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Completed Transactions",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                            )
                            Text(
                                "Pending & failed orders are strictly excluded",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                        OutlinedButton(
                            onClick = onSyncHarakaPay,
                            enabled = !uiState.isHarakaPayBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("harakapay_sync_button"),
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Sync", tint = NelyticsEmeraldBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Sync", style = MaterialTheme.typography.labelMedium, color = NelyticsEmeraldBright)
                        }
                    }

                    if (!hp.historyEndpointAvailable && hp.apiConfigured) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                "HarakaPay v1 API exposes live balance, USSD collect, and per-order status lookup. Use 'Verify Order' to import completed orders by Order ID.",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (hp.completedTransactions.isEmpty()) {
                        EmptyDataState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No completed transactions yet",
                            description = "Verified completed Tanzania (TZS) payments appear here automatically.",
                        )
                    } else {
                        hp.completedTransactions.forEachIndexed { idx, tx ->
                            HarakaPayCompletedTxRow(tx)
                            if (idx < hp.completedTransactions.lastIndex) {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }

            "Verify" -> {
                ObsidianPanel {
                    SectionHeader(
                        title = "Verify Order ID",
                        subtitle = "Calls GET /api/v1/status/{order_id} • Saves completed payments",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = orderIdInput,
                        onValueChange = { orderIdInput = it },
                        label = { Text("HarakaPay Order ID") },
                        placeholder = { Text("e.g. HP1706123456789") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_order_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onVerifyOrder(orderIdInput) },
                        enabled = !uiState.isHarakaPayBusy && hp.apiConfigured,
                        colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_verify_button"),
                    ) {
                        if (uiState.isHarakaPayBusy) {
                            CircularProgressIndicator(color = OnEmerald, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Check & Import Order", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            "Collect" -> {
                ObsidianPanel(borderColor = NelyticsGold.copy(alpha = 0.45f)) {
                    SectionHeader(
                        title = "Direct USSD Push (Tanzania)",
                        subtitle = "Calls POST /api/v1/collect • Min TZS 100 • Shows after completed",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("TZ Mobile Number") },
                        placeholder = { Text("0712345678") },
                        leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_phone_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Amount (TZS)") },
                        placeholder = { Text("10000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_amount_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_desc_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onCollectPayment(phoneInput, amountInput, descInput) },
                        enabled = !uiState.isHarakaPayBusy && hp.apiConfigured,
                        colors = ButtonDefaults.buttonColors(containerColor = NelyticsGold, contentColor = OnEmerald),
                        modifier = Modifier.fillMaxWidth().testTag("harakapay_collect_button"),
                    ) {
                        if (uiState.isHarakaPayBusy) {
                            CircularProgressIndicator(color = OnEmerald, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.SendToMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Send USSD Push (TZS)", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = InkMuted, modifier = Modifier.size(14.dp))
                        Text(
                            "Supported region: Tanzania (TZ) mobile money networks via HarakaPay.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HarakaPayCompletedTxRow(tx: HarakaPayTx) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianElevated)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.orderId,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                )
                Text(
                    text = fmtTxDate(tx),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = fmtTzs(tx.amountTzs),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = NelyticsEmeraldBright,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(NelyticsEmerald.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${MetricFormat.countryFlag("TZ")} COMPLETED",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = NelyticsEmeraldBright,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Net: ${fmtTzs(tx.netAmountTzs)} • Fee: ${fmtTzs(tx.feeAmountTzs)}",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )
            if (tx.phoneMasked.isNotBlank()) {
                Text(tx.phoneMasked, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
            }
        }
        if (tx.description.isNotBlank()) {
            Text(tx.description, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        }
    }
}
