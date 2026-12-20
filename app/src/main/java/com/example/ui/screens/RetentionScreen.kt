package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothAreaChart
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.VioletSeries
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun RetentionScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
) {
    val r = uiState.snapshot.retention

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("retention_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            ObsidianPanel {
                SectionHeader("Engagement Depth", "Stickiness & session intensity")
                Spacer(modifier = Modifier.height(6.dp))
                MetricStatRow("DAU", MetricFormat.count(r.dau), NelyticsEmerald)
                MetricStatRow("WAU", MetricFormat.count(r.wau), CyanTelemetry)
                MetricStatRow("MAU", MetricFormat.count(r.mau), VioletSeries)
                MetricStatRow("DAU / MAU Stickiness Ratio", MetricFormat.percent(r.stickinessRatioPct), NelyticsGold)
                MetricStatRow("Avg Sessions per User", MetricFormat.decimal(r.avgSessionsPerUser), CyanTelemetry)
                MetricStatRow("Avg Session Duration", MetricFormat.durationSec(r.avgSessionDurationSec), NelyticsEmerald)
                MetricStatRow("Returning Users", MetricFormat.count(r.returningUsers), NelyticsEmerald)
                MetricStatRow("New Users", MetricFormat.count(r.newUsers), CyanTelemetry, showDivider = false)
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Cohort Retention", "Only displayed when historical depth is sufficient")
                Spacer(modifier = Modifier.height(6.dp))
                ProgressMeterRow("Day 1 (D1) Retention", MetricFormat.percent(r.d1RetentionPct), r.d1RetentionPct?.let { (it / 100.0).toFloat() }, NelyticsEmerald)
                ProgressMeterRow("Day 7 (D7) Retention", MetricFormat.percent(r.d7RetentionPct), r.d7RetentionPct?.let { (it / 100.0).toFloat() }, CyanTelemetry)
                ProgressMeterRow("Day 30 (D30) Retention", MetricFormat.percent(r.d30RetentionPct), r.d30RetentionPct?.let { (it / 100.0).toFloat() }, NelyticsGold)
                if (!r.cohortAvailable) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = r.cohortNote ?: "Insufficient historical event data to compute verified retention cohorts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        }

        item {
            ObsidianPanel {
                SectionHeader("Retention Trend")
                Spacer(modifier = Modifier.height(10.dp))
                SmoothAreaChart(
                    points = r.trendSeries,
                    lineColor = CyanTelemetry,
                    emptyLabel = "Awaiting historical cohort series",
                )
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
