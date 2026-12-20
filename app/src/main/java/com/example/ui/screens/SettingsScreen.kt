package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.FutureRoadmap
import com.example.data.model.UnityConfig
import com.example.ui.components.FilterChipPill
import com.example.ui.components.IntegrationStatusBadge
import com.example.ui.components.MetricFormat
import com.example.ui.components.MetricStatRow
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.OnGold
import com.example.ui.viewmodel.NelyticsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: NelyticsUiState,
    onSaveAndSyncDirect: (String, String) -> Unit,
    onImportServiceAccountJson: (String) -> Unit,
    onClearDirectCredentials: () -> Unit,
    onSaveAndTestBackend: (String, String) -> Unit,
    onTriggerSync: () -> Unit,
    onSaveExchangeRate: (String, String, String) -> Unit,
    onSaveAutoRefresh: (Int) -> Unit,
    onSaveRetentionDays: (Int) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var directUnityKey by remember { mutableStateOf(uiState.settings.directUnityApiKey) }
    var directGa4Id by remember { mutableStateOf(uiState.settings.directGa4PropertyId) }
    var backendUrl by remember { mutableStateOf(uiState.settings.backendBaseUrl) }
    var bearerToken by remember { mutableStateOf(uiState.settings.adminBearerToken) }
    var rateText by remember { mutableStateOf(uiState.settings.exchangeRate.usdToTzsRate.toString()) }
    var rateDate by remember {
        mutableStateOf(
            uiState.settings.exchangeRate.updatedDateIso.ifBlank {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            },
        )
    }
    var rateSource by remember { mutableStateOf(uiState.settings.exchangeRate.sourceLabel) }
    var copiedNotice by remember { mutableStateOf(false) }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                if (raw.isNotBlank()) onImportServiceAccountJson(raw)
            }
        }
    }

    LaunchedEffect(uiState.settings.directUnityApiKey, uiState.settings.directGa4PropertyId) {
        if (directUnityKey.isBlank() && uiState.settings.directUnityApiKey.isNotBlank()) {
            directUnityKey = uiState.settings.directUnityApiKey
        }
        if (uiState.settings.directGa4PropertyId.isNotBlank()) {
            directGa4Id = uiState.settings.directGa4PropertyId
        }
    }
    LaunchedEffect(uiState.settings.backendBaseUrl) {
        if (backendUrl.isBlank() && uiState.settings.backendBaseUrl.isNotBlank()) {
            backendUrl = uiState.settings.backendBaseUrl
        }
    }
    LaunchedEffect(uiState.settings.exchangeRate.usdToTzsRate) {
        rateText = uiState.settings.exchangeRate.usdToTzsRate.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Direct Private Mode (No external server required!)
        item {
            ObsidianPanel(borderColor = NelyticsEmerald.copy(alpha = 0.55f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = NelyticsEmerald, modifier = Modifier.size(20.dp))
                    Text(
                        "Direct Private Connections (On-Device)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NelyticsEmerald,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Connect directly from your private phone with zero hardcoded keys inside the APK. Credentials stay only in app-private storage (excluded from cloud backup).",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = directGa4Id,
                    onValueChange = { directGa4Id = it.filter { ch -> ch.isDigit() } },
                    label = { Text("GA4 Property ID") },
                    placeholder = { Text("553290538") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("direct_ga4_property_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = directUnityKey,
                    onValueChange = { directUnityKey = it },
                    label = { Text("Unity Ads Monetization Stats API Key") },
                    placeholder = { Text("Paste Unity Stats API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("direct_unity_api_key_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Secrets Status Table
                MetricStatRow("UNITY_GAME_ID", UnityConfig.GAME_ID, NelyticsEmerald)
                MetricStatRow("UNITY_ORG_CORE_ID", UnityConfig.ORGANIZATION_CORE_ID, NelyticsEmerald)
                MetricStatRow("GA4_PROPERTY_ID", directGa4Id.ifBlank { "Missing" }, if (directGa4Id.isNotBlank()) NelyticsEmerald else CoralAlert)
                val secretUnityActive = com.example.BuildConfig.UNITY_STATS_API_KEY.let {
                    it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_")
                }
                MetricStatRow(
                    "UNITY_STATS_API_KEY",
                    when {
                        directUnityKey.isNotBlank() -> "Configured (Device)"
                        secretUnityActive -> "Active (AI Studio Secrets)"
                        else -> "Not set"
                    },
                    if (directUnityKey.isNotBlank() || secretUnityActive) NelyticsEmerald else NelyticsGold,
                )
                val secretSaActive = com.example.data.remote.DirectGoogleAuthClient.fromSecrets(
                    com.example.BuildConfig.FIREBASE_PROJECT_ID,
                    com.example.BuildConfig.FIREBASE_CLIENT_EMAIL,
                    com.example.BuildConfig.FIREBASE_PRIVATE_KEY,
                ) != null
                MetricStatRow(
                    "FIREBASE_PROJECT_ID",
                    com.example.BuildConfig.FIREBASE_PROJECT_ID.ifBlank { "Not set" },
                    if (com.example.BuildConfig.FIREBASE_PROJECT_ID.isNotBlank()) NelyticsEmerald else NelyticsGold,
                )
                MetricStatRow(
                    "FIREBASE_CLIENT_EMAIL",
                    when {
                        uiState.settings.directServiceAccountEmail.isNotBlank() -> "Imported (Device)"
                        com.example.BuildConfig.FIREBASE_CLIENT_EMAIL.let { it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") } -> "Active (AI Studio Secrets)"
                        else -> "Not set"
                    },
                    if (uiState.settings.directServiceAccountEmail.isNotBlank() || secretSaActive) NelyticsEmerald else NelyticsGold,
                    helper = uiState.settings.directServiceAccountEmail.ifBlank { "Read-only GA4 Viewer / Service Account" },
                )
                MetricStatRow(
                    "FIREBASE_PRIVATE_KEY",
                    when {
                        uiState.settings.directServiceAccountEmail.isNotBlank() -> "Imported (Device)"
                        secretSaActive -> "Active (AI Studio Secrets)"
                        else -> "Not set"
                    },
                    if (uiState.settings.directServiceAccountEmail.isNotBlank() || secretSaActive) NelyticsEmerald else NelyticsGold,
                    helper = "Never printed or logged",
                )
                val adsterraSecretActive = com.example.BuildConfig.ADSTERRA_API_KEY.let {
                    it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_")
                }
                MetricStatRow(
                    "ADSTERRA_API_KEY",
                    if (adsterraSecretActive) "Active (AI Studio Secrets)" else "Not set",
                    if (adsterraSecretActive) NelyticsEmerald else NelyticsGold,
                    helper = "Read-only Adsterra Publisher API v3",
                )
                val webGa4Active = com.example.BuildConfig.WEBSITE_GA4_PROPERTY_ID.let {
                    it.isNotBlank() && !it.startsWith("MY_") && !it.startsWith("PASTE_") && it.all { ch -> ch.isDigit() }
                }
                MetricStatRow(
                    "WEBSITE_GA4_PROPERTY_ID",
                    if (webGa4Active) com.example.BuildConfig.WEBSITE_GA4_PROPERTY_ID else "Not set",
                    if (webGa4Active) NelyticsEmerald else NelyticsGold,
                    helper = "Reuses existing Service Account (Viewer)",
                    showDivider = false,
                )

                var showPasteJson by remember { mutableStateOf(false) }
                var pastedJson by remember { mutableStateOf("") }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f).testTag("import_service_account_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Pick JSON")
                    }
                    OutlinedButton(
                        onClick = { showPasteJson = !showPasteJson },
                        modifier = Modifier.weight(1f).testTag("toggle_paste_json_button"),
                    ) {
                        Text(if (showPasteJson) "Hide Paste Box" else "Paste JSON")
                    }
                }

                if (showPasteJson) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pastedJson,
                        onValueChange = { pastedJson = it },
                        label = { Text("Paste Service Account JSON") },
                        placeholder = { Text("{\"type\":\"service_account\", ...}") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("paste_service_account_input"),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (pastedJson.isNotBlank()) {
                                onImportServiceAccountJson(pastedJson)
                                pastedJson = ""
                                showPasteJson = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanTelemetry, contentColor = com.example.ui.theme.ObsidianVoid),
                        modifier = Modifier.fillMaxWidth().testTag("save_pasted_json_button"),
                    ) {
                        Text("Save JSON & Sync Live", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveAndSyncDirect(directUnityKey, directGa4Id) },
                        enabled = !uiState.isRefreshing,
                        colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                        modifier = Modifier.weight(1f).testTag("save_sync_direct_button"),
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(color = OnEmerald, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Text("Save & Sync Live", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            directUnityKey = ""
                            onClearDirectCredentials()
                        },
                        modifier = Modifier.testTag("clear_direct_credentials_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear saved credentials", tint = CoralAlert, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val envTemplate = """
                            PORT=8080
                            GA4_PROPERTY_ID=${directGa4Id.ifBlank { "553290538" }}
                            GOOGLE_APPLICATION_CREDENTIALS=/secrets/ga4-reader.json
                            NELIPLAY_FIREBASE_CREDENTIALS_PATH=/secrets/neliplay-admin.json
                            UNITY_GAME_ID=${UnityConfig.GAME_ID}
                            UNITY_ORGANIZATION_CORE_ID=${UnityConfig.ORGANIZATION_CORE_ID}
                            UNITY_STATS_API_KEY=${directUnityKey.trim().ifBlank { "PASTE_UNITY_STATS_API_KEY" }}
                            NELYTICS_ADMIN_TOKEN=${bearerToken.trim().ifBlank { "PASTE_RANDOM_SECRET_TOKEN" }}
                        """.trimIndent()
                        clipboard.setText(AnnotatedString(envTemplate))
                        copiedNotice = true
                    },
                    modifier = Modifier.fillMaxWidth().testTag("copy_env_template_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (copiedNotice) "Copied Backend .env!" else "Copy Backend .env Template")
                }
            }
        }

        // Integration Connection Status Cards
        item {
            SectionHeader("Integration Health", "Live status of every data source")
        }

        items(uiState.snapshot.integrations, key = { it.id }) { src ->
            ObsidianPanel(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(src.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkPrimary, modifier = Modifier.weight(1f))
                    IntegrationStatusBadge(src.status)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(src.summary, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                if (src.missingRequirement.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Note: ${src.missingRequirement}", style = MaterialTheme.typography.bodySmall, color = NelyticsGold)
                }
            }
        }

        // Optional External HTTPS Backend Server
        item {
            ObsidianPanel {
                SectionHeader(
                    title = "Optional HTTPS Backend Server",
                    subtitle = "If set, overrides direct mode for multi-admin security",
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = backendUrl,
                    onValueChange = { backendUrl = it },
                    label = { Text("Backend HTTPS Base URL") },
                    placeholder = { Text("https://nelytics-api.yourdomain.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backend_url_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = bearerToken,
                    onValueChange = { bearerToken = it },
                    label = { Text("Admin Bearer Token") },
                    placeholder = { Text("Role-verified owner token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backend_token_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onSaveAndTestBackend(backendUrl, bearerToken) },
                        enabled = !uiState.isTestingConnection,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanTelemetry, contentColor = com.example.ui.theme.ObsidianVoid),
                        modifier = Modifier.weight(1f).testTag("save_test_backend_button"),
                    ) {
                        if (uiState.isTestingConnection) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Text("Save & Test", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onTriggerSync,
                        modifier = Modifier.weight(1f).testTag("manual_sync_button"),
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Sync Now")
                    }
                }
                uiState.connectionTestMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.connectionTestOk == true) NelyticsEmerald else CoralAlert,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Last successful sync: ${MetricFormat.timestamp(uiState.settings.lastSyncEpochMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
            }
        }

        // Exchange Rate Settings (USD -> TZS Estimates)
        item {
            ObsidianPanel {
                SectionHeader(
                    title = "Exchange Rate (USD → TZS)",
                    subtitle = "USD remains source of truth; TZS figures are labeled estimates",
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("TZS per 1 USD") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("fx_rate_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateDate,
                        onValueChange = { rateDate = it },
                        label = { Text("Rate Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rateSource,
                        onValueChange = { rateSource = it },
                        label = { Text("Source") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onSaveExchangeRate(rateText, rateDate, rateSource) },
                    colors = ButtonDefaults.buttonColors(containerColor = NelyticsGold, contentColor = OnGold),
                    modifier = Modifier.fillMaxWidth().testTag("save_fx_rate_button"),
                ) {
                    Text("Save Exchange Rate", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Sync Interval & Data Retention
        item {
            ObsidianPanel {
                SectionHeader("Sync & Data Retention")
                Spacer(modifier = Modifier.height(8.dp))
                Text("Auto-refresh interval (Live Monitor)", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30, 60, 120, 300).forEach { sec ->
                        FilterChipPill(
                            label = "${sec}s",
                            selected = uiState.settings.autoRefreshSeconds == sec,
                            onClick = { onSaveAutoRefresh(sec) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Data Retention Policy", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(90, 180, 365, 730).forEach { days ->
                        FilterChipPill(
                            label = "${days}d",
                            selected = uiState.settings.dataRetentionDays == days,
                            onClick = { onSaveRetentionDays(days) },
                            accentColor = CyanTelemetry,
                        )
                    }
                }
            }
        }

        // App Separation Summary
        item {
            ObsidianPanel(borderColor = CyanTelemetry.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyanTelemetry, modifier = Modifier.size(18.dp))
                    Text("Monitored App Separation", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CyanTelemetry)
                }
                Spacer(modifier = Modifier.height(4.dp))
                MetricStatRow("Nelytics Package", UnityConfig.NELYTICS_PACKAGE, NelyticsEmerald)
                MetricStatRow("NeliPlay Package (Read-Only)", UnityConfig.NELIPLAY_PACKAGE, CyanTelemetry, showDivider = false)
            }
        }

        // Modular Future Expansion Roadmap
        item {
            SectionHeader("Architecture Roadmap", "Modular contracts prepared for future expansion")
        }

        items(FutureRoadmap.items, key = { it.title }) { item ->
            ObsidianPanel(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                    Text(
                        text = item.phaseLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (item.active) NelyticsEmerald else InkMuted,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
