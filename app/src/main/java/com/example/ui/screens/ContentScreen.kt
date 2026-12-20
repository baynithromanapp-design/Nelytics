package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun ContentScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
) {
    var typeFilter by remember { mutableStateOf("all") }
    val filtered = uiState.snapshot.content.filter {
        typeFilter == "all" || it.contentType == typeFilter
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("content_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipPill("All", typeFilter == "all", { typeFilter = "all" })
                FilterChipPill("Movies", typeFilter == "movie", { typeFilter = "movie" })
                FilterChipPill("Series", typeFilter == "series", { typeFilter = "series" })
                FilterChipPill("Episodes", typeFilter == "episode", { typeFilter = "episode" })
                FilterChipPill("Short Dramas", typeFilter == "short_drama", { typeFilter = "short_drama" })
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Playback Milestone Funnel", "Average watch progression across tracked titles")
                Spacer(modifier = Modifier.height(6.dp))
                val avg25 = filtered.mapNotNull { it.milestone25Pct }.takeIf { it.isNotEmpty() }?.average()
                val avg50 = filtered.mapNotNull { it.milestone50Pct }.takeIf { it.isNotEmpty() }?.average()
                val avg75 = filtered.mapNotNull { it.milestone75Pct }.takeIf { it.isNotEmpty() }?.average()
                val avg100 = filtered.mapNotNull { it.milestone100Pct }.takeIf { it.isNotEmpty() }?.average()
                ProgressMeterRow("25% Milestone", MetricFormat.percent(avg25), avg25?.let { (it / 100.0).toFloat() }, CyanTelemetry)
                ProgressMeterRow("50% Milestone", MetricFormat.percent(avg50), avg50?.let { (it / 100.0).toFloat() }, NelyticsEmerald)
                ProgressMeterRow("75% Milestone", MetricFormat.percent(avg75), avg75?.let { (it / 100.0).toFloat() }, NelyticsGold)
                ProgressMeterRow("100% Completed", MetricFormat.percent(avg100), avg100?.let { (it / 100.0).toFloat() }, NelyticsEmerald)
            }
        }

        item {
            SectionHeader("Content Rankings", "Most opened, played, completed & abandoned")
        }

        if (filtered.isEmpty()) {
            item {
                ObsidianPanel {
                    EmptyDataState(
                        icon = Icons.Rounded.Movie,
                        title = "No content performance data yet",
                        description = "Add the NeliPlay playback instrumentation events listed in the integration guide to populate real rankings.",
                    )
                }
            }
        } else {
            items(filtered, key = { it.contentId }) { item ->
                ObsidianPanel {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                        Text(
                            "Type: ${item.contentType} • TMDB: ${item.tmdbId ?: "—"} • Lang: ${item.language ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    MetricStatRow("Opens / Plays", "${MetricFormat.count(item.opens)} / ${MetricFormat.count(item.plays)}", CyanTelemetry)
                    MetricStatRow("Completed / Abandoned", "${MetricFormat.count(item.completions)} / ${MetricFormat.count(item.abandonments)}", NelyticsEmerald)
                    MetricStatRow("Avg Watch Duration", MetricFormat.durationSec(item.avgWatchDurationSec), NelyticsGold)
                    MetricStatRow("Playback Errors", MetricFormat.count(item.playbackErrors), CoralAlert, showDivider = false)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
