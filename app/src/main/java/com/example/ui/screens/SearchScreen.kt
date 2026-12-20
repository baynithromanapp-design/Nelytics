package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun SearchScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
) {
    var zeroOnly by remember { mutableStateOf(false) }
    val searches = uiState.snapshot.searches
    val filtered = if (zeroOnly) searches.filter { it.zeroResults } else searches
    val totalSearches = searches.mapNotNull { it.totalSearches }.sum().takeIf { searches.isNotEmpty() }
    val zeroCount = searches.count { it.zeroResults }.takeIf { searches.isNotEmpty() }?.toLong()

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("search_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            ObsidianPanel {
                SectionHeader("Search Overview", "Demand & zero-result discovery")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("Total Searches", MetricFormat.count(totalSearches), CyanTelemetry)
                MetricStatRow("Zero-Result Queries", MetricFormat.count(zeroCount), CoralAlert, showDivider = false)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill("All Queries", !zeroOnly, { zeroOnly = false })
                FilterChipPill("No Results Only", zeroOnly, { zeroOnly = true }, CoralAlert)
            }
        }

        if (filtered.isEmpty()) {
            item {
                ObsidianPanel {
                    EmptyDataState(
                        icon = Icons.Rounded.SearchOff,
                        title = if (zeroOnly) "No zero-result queries recorded" else "No search analytics connected",
                        description = "Connect NeliPlay search_query and search_result_click events to analyze conversion.",
                    )
                }
            }
        } else {
            items(filtered, key = { "${it.query}_${it.countryCode}" }) { s ->
                ObsidianPanel(borderColor = if (s.zeroResults) CoralAlert.copy(alpha = 0.5f) else com.example.ui.theme.ObsidianBorder) {
                    Text(s.query, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Text(
                        "Country: ${s.countryCode ?: "All"} • ${if (s.zeroResults) "NO RESULTS FOUND" else "Results returned"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (s.zeroResults) CoralAlert else InkSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MetricStatRow("Total Searches", MetricFormat.count(s.totalSearches), CyanTelemetry)
                    MetricStatRow("Clicks / Plays", "${MetricFormat.count(s.clicks)} / ${MetricFormat.count(s.playsFromSearch)}", NelyticsEmerald)
                    MetricStatRow("Search-to-Play Conversion", MetricFormat.percent(s.conversionPct), NelyticsGold, showDivider = false)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
