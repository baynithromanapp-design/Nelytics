package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmptyDataState
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.OrangeWarm
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun DownloadsScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
) {
    val d = uiState.snapshot.downloads

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("downloads_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            ObsidianPanel {
                SectionHeader("Download Performance", "Reliability & rewarded unlocks")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("Total Download Attempts", MetricFormat.count(d.totalAttempts), CyanTelemetry)
                MetricStatRow("Successful Downloads", MetricFormat.count(d.successfulDownloads), NelyticsEmerald)
                MetricStatRow("Failed Downloads", MetricFormat.count(d.failedDownloads), CoralAlert)
                MetricStatRow("Cancelled Downloads", MetricFormat.count(d.cancelledDownloads), OrangeWarm)
                MetricStatRow(
                    "Rewarded Download Unlocks",
                    MetricFormat.count(d.rewardedUnlocks),
                    NelyticsGold,
                    helper = "Tracked separately from standard downloads",
                    showDivider = false,
                )
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Success vs Failure Rates")
                Spacer(modifier = Modifier.height(6.dp))
                ProgressMeterRow(
                    label = "Success Rate",
                    valueText = MetricFormat.percent(d.successRatePct),
                    fraction = d.successRatePct?.let { (it / 100.0).toFloat() },
                    barColor = NelyticsEmerald,
                )
                ProgressMeterRow(
                    label = "Failure Rate",
                    valueText = MetricFormat.percent(d.failureRatePct),
                    fraction = d.failureRatePct?.let { (it / 100.0).toFloat() },
                    barColor = CoralAlert,
                )
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Breakdown by Country & Version")
                if (d.byCountry.isEmpty() && d.byAppVersion.isEmpty()) {
                    EmptyDataState(
                        icon = Icons.Rounded.Download,
                        title = "No download breakdowns yet",
                        description = "Country, content type, and app version download breakdowns load automatically from the backend.",
                    )
                } else {
                    d.byCountry.forEach { c ->
                        MetricStatRow(c.countryName, MetricFormat.count(c.downloads), CyanTelemetry)
                    }
                    d.byAppVersion.forEach { v ->
                        MetricStatRow("App v${v.versionName}", MetricFormat.count(v.userCount), NelyticsGold, showDivider = false)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
