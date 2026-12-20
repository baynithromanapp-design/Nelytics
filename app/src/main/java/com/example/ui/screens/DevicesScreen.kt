package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun DevicesScreen(
    uiState: NelyticsUiState,
) {
    var categoryFilter by remember { mutableStateOf("manufacturer") }
    val filteredDevices = uiState.snapshot.devices.filter { it.category == categoryFilter }
    val outdatedUsers = uiState.snapshot.appVersions.filter { it.outdated }.mapNotNull { it.userCount }.sum()
        .takeIf { uiState.snapshot.appVersions.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("devices_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ObsidianPanel {
                SectionHeader("NeliPlay App Versions", "Track adoption & outdated installations")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("Tracked App Versions", if (uiState.snapshot.appVersions.isEmpty()) "—" else uiState.snapshot.appVersions.size.toString(), CyanTelemetry)
                MetricStatRow("Users on Outdated Builds", MetricFormat.count(outdatedUsers), CoralAlert, showDivider = uiState.snapshot.appVersions.isNotEmpty())
                if (uiState.snapshot.appVersions.isEmpty()) {
                    EmptyDataState(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "No version telemetry yet",
                        description = "Version distribution appears once backend sync completes.",
                    )
                } else {
                    uiState.snapshot.appVersions.forEach { ver ->
                        ProgressMeterRow(
                            label = "v${ver.versionName}" + if (ver.outdated) " (Outdated)" else " (Current)",
                            valueText = "${MetricFormat.count(ver.userCount)} • ${MetricFormat.percent(ver.sharePct)}",
                            fraction = ver.sharePct?.let { (it / 100.0).toFloat() },
                            barColor = if (ver.outdated) CoralAlert else NelyticsEmerald,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipPill("Manufacturers", categoryFilter == "manufacturer", { categoryFilter = "manufacturer" })
                FilterChipPill("Models", categoryFilter == "model", { categoryFilter = "model" })
                FilterChipPill("Android OS", categoryFilter == "android_version", { categoryFilter = "android_version" })
                FilterChipPill("Resolution", categoryFilter == "resolution", { categoryFilter = "resolution" })
                FilterChipPill("Language", categoryFilter == "language", { categoryFilter = "language" })
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Device Distribution", "Filtered by $categoryFilter")
                Spacer(modifier = Modifier.height(6.dp))
                if (filteredDevices.isEmpty()) {
                    EmptyDataState(
                        icon = Icons.Rounded.Devices,
                        title = "No $categoryFilter data connected",
                        description = "GA4 device dimensions will populate automatically after backend setup.",
                    )
                } else {
                    filteredDevices.forEach { item ->
                        ProgressMeterRow(
                            label = item.label,
                            valueText = "${MetricFormat.count(item.userCount)} • ${MetricFormat.percent(item.sharePct)}",
                            fraction = item.sharePct?.let { (it / 100.0).toFloat() },
                            barColor = NelyticsGold,
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
