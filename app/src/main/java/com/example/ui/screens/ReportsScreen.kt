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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.ReportType
import com.example.ui.components.DateRangeBar
import com.example.ui.components.FilterChipPill
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.OnEmerald
import com.example.ui.viewmodel.NelyticsUiState

@Composable
fun ReportsScreen(
    uiState: NelyticsUiState,
    onSelectRange: (com.example.data.model.DateRangeFilter) -> Unit,
    onSelectCountry: (String?) -> Unit,
    onExportCsv: (android.content.Context, ReportType) -> Unit,
    onExportPdf: (android.content.Context, ReportType) -> Unit,
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("reports_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ObsidianPanel {
                SectionHeader("Report Filters", "Exports include honest UNAVAILABLE markers for disconnected metrics")
                Spacer(modifier = Modifier.height(10.dp))
                DateRangeBar(selected = uiState.selectedRange, onSelected = onSelectRange)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChipPill("All Countries", uiState.selectedCountryCode == null, { onSelectCountry(null) })
                    FilterChipPill("TZ", uiState.selectedCountryCode == "TZ", { onSelectCountry("TZ") }, NelyticsEmerald)
                    FilterChipPill("KE", uiState.selectedCountryCode == "KE", { onSelectCountry("KE") }, NelyticsGold)
                    FilterChipPill("UG", uiState.selectedCountryCode == "UG", { onSelectCountry("UG") }, NelyticsEmerald)
                    FilterChipPill("Other AF", uiState.selectedCountryCode == "AF", { onSelectCountry("AF") })
                    FilterChipPill("Intl", uiState.selectedCountryCode == "INTL", { onSelectCountry("INTL") }, CyanTelemetry)
                }
            }
        }

        items(ReportType.entries, key = { it.name }) { reportType ->
            ObsidianPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = NelyticsEmerald, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(reportType.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                        Text(reportType.description, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onExportCsv(context, reportType) },
                        modifier = Modifier.weight(1f).testTag("export_csv_${reportType.name.lowercase()}"),
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, tint = CyanTelemetry, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("CSV", color = CyanTelemetry)
                    }
                    Button(
                        onClick = { onExportPdf(context, reportType) },
                        colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                        modifier = Modifier.weight(1f).testTag("export_pdf_${reportType.name.lowercase()}"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("PDF", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
