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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.DateRangeBar
import com.example.ui.components.FilterChipPill
import com.example.ui.components.InteractiveWorldMap
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.ProgressMeterRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OrangeWarm
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun CountryScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
    onSelectCountry: (String?) -> Unit,
) {
    val countries = uiState.snapshot.countries
    val filtered = if (uiState.selectedCountryCode == null) {
        countries
    } else {
        countries.filter { it.countryCode == uiState.selectedCountryCode }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("country_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange) }

        item {
            InteractiveWorldMap(selectedCountryCode = uiState.selectedCountryCode)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipPill("All Markets", uiState.selectedCountryCode == null, { onSelectCountry(null) })
                FilterChipPill("Tanzania", uiState.selectedCountryCode == "TZ", { onSelectCountry("TZ") }, NelyticsEmerald)
                FilterChipPill("Kenya", uiState.selectedCountryCode == "KE", { onSelectCountry("KE") }, NelyticsGold)
                FilterChipPill("Uganda", uiState.selectedCountryCode == "UG", { onSelectCountry("UG") }, NelyticsEmerald)
                FilterChipPill("Other Africa", uiState.selectedCountryCode == "AF", { onSelectCountry("AF") }, OrangeWarm)
                FilterChipPill("International", uiState.selectedCountryCode == "INTL", { onSelectCountry("INTL") }, CyanTelemetry)
            }
        }

        item {
            SectionHeader(
                title = "Priority Country Rankings",
                subtitle = "Distribution, registrations, views, downloads & ad revenue",
            )
        }

        items(filtered, key = { it.countryCode }) { country ->
            ObsidianPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = MetricFormat.countryFlag(country.countryCode),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = NelyticsEmerald,
                            )
                        }
                        Column {
                            Text(country.countryName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text(country.regionGroup, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                    }
                    Text(
                        text = MetricFormat.percent(country.sharePct),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = NelyticsGold,
                    )
                }

                ProgressMeterRow(
                    label = "User Share",
                    valueText = MetricFormat.count(country.totalUsers),
                    fraction = country.sharePct?.let { (it / 100.0).toFloat() },
                    barColor = when (country.countryCode) {
                        "TZ", "UG" -> NelyticsEmerald
                        "KE" -> NelyticsGold
                        "AF" -> OrangeWarm
                        else -> CyanTelemetry
                    },
                )

                MetricStatRow("Registered Users", MetricFormat.count(country.registeredUsers), NelyticsEmerald)
                MetricStatRow("Unique Login Users", MetricFormat.count(country.uniqueLoginUsers), CyanTelemetry)
                MetricStatRow("Active Users", MetricFormat.count(country.activeUsers), NelyticsEmerald)
                MetricStatRow("New Registrations", MetricFormat.count(country.newRegistrations), CyanTelemetry)
                MetricStatRow("Movie Views", MetricFormat.count(country.movieViews), OrangeWarm)
                MetricStatRow("Downloads", MetricFormat.count(country.downloads), CyanTelemetry)
                MetricStatRow(
                    "Ad Revenue (USD)",
                    MetricFormat.currency(country.revenueUsd, uiState.showCurrencyInTzs, uiState.settings.exchangeRate),
                    NelyticsGold,
                    showDivider = false,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
