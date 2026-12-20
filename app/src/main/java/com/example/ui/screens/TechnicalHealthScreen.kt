package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmptyDataState
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.OrangeWarm
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun TechnicalHealthScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
) {
    val t = uiState.snapshot.technicalHealth

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("technical_health_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            ObsidianPanel {
                SectionHeader("Stability Summary", "NeliPlay runtime health")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("App Crashes", MetricFormat.count(t.totalCrashes), CoralAlert)
                MetricStatRow("Crash-Free Users", MetricFormat.percent(t.crashFreeUsersPct, 2), NelyticsEmerald)
                MetricStatRow("Crash-Free Sessions", MetricFormat.percent(t.crashFreeSessionsPct, 2), NelyticsEmerald)
                MetricStatRow("Playback Errors", MetricFormat.count(t.playbackErrors), OrangeWarm)
                MetricStatRow("API Errors", MetricFormat.count(t.apiErrors), NelyticsGold)
                MetricStatRow("Network Failures", MetricFormat.count(t.networkFailures), CyanTelemetry, showDivider = false)
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Errors by App Version & Device")
                if (t.byAppVersion.isEmpty() && t.byDevice.isEmpty()) {
                    EmptyDataState(
                        icon = Icons.Rounded.HealthAndSafety,
                        title = "No error breakdown available",
                        description = "Connect Crashlytics / backend error ingestion to pinpoint affected builds and devices.",
                    )
                } else {
                    t.byAppVersion.forEach { v ->
                        MetricStatRow("v${v.versionName}", MetricFormat.count(v.userCount), CoralAlert)
                    }
                    t.byDevice.forEach { d ->
                        MetricStatRow(d.label, MetricFormat.count(d.userCount), OrangeWarm, showDivider = false)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
