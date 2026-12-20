package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SettingsStore.NotificationPrefs
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.OnEmerald
import kotlin.math.roundToInt

@Composable
fun NotificationSettingsScreen(
    prefs: NotificationPrefs,
    onUpdatePrefs: (NotificationPrefs) -> Unit,
    onPreviewHarakaPay: () -> Unit,
    onPreviewRevenue: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("notification_settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Master toggle
        item {
            ObsidianPanel(glowColor = NelyticsEmeraldBright) {
                ToggleRow(
                    title = "Enable Notifications",
                    subtitle = "Master switch for all Nelytics alerts",
                    checked = prefs.enabled,
                    onCheckedChange = { onUpdatePrefs(prefs.copy(enabled = it)) },
                )
            }
        }

        // Display Preferences
        item {
            ObsidianPanel {
                SectionHeader("Display Preferences", "Choose where alerts appear")
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow("Lock Screen Notifications", "Show alerts while phone is locked", prefs.lockScreenEnabled) {
                    onUpdatePrefs(prefs.copy(lockScreenEnabled = it))
                }
                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                ToggleRow("Floating Banners", "Instant banner on top of screen", prefs.floatingBannerEnabled) {
                    onUpdatePrefs(prefs.copy(floatingBannerEnabled = it))
                }
                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                ToggleRow("Notification Panel / Shade", "Show inside Android notification shade", prefs.panelEnabled) {
                    onUpdatePrefs(prefs.copy(panelEnabled = it))
                }
                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                ToggleRow("In-App Notification Center", "Save alert history inside Nelytics", prefs.inAppCenterEnabled) {
                    onUpdatePrefs(prefs.copy(inAppCenterEnabled = it))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Banner Duration", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    Text(
                        "${prefs.bannerDurationSeconds} second${if (prefs.bannerDurationSeconds == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = NelyticsEmeraldBright,
                    )
                }
                Slider(
                    value = prefs.bannerDurationSeconds.toFloat(),
                    onValueChange = { onUpdatePrefs(prefs.copy(bannerDurationSeconds = it.roundToInt().coerceIn(2, 6))) },
                    valueRange = 2f..6f,
                    steps = 3,
                    colors = SliderDefaults.colors(
                        thumbColor = NelyticsEmeraldBright,
                        activeTrackColor = NelyticsEmeraldBright,
                        inactiveTrackColor = ObsidianBorder,
                    ),
                )
            }
        }

        // Categories (including HarakaPay)
        item {
            ObsidianPanel {
                SectionHeader("Categories", "HarakaPay, Revenue & Audience")
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow("HarakaPay Payments (TZ)", "Completed orders & Wallet+Float increases", prefs.harakaPayEnabled) {
                    onUpdatePrefs(prefs.copy(harakaPayEnabled = it))
                }
                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                ToggleRow("Revenue Notifications", "Unity Ads & Adsterra increases", prefs.revenueEnabled) {
                    onUpdatePrefs(prefs.copy(revenueEnabled = it))
                }
                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                ToggleRow("Audience Notifications", "New sign-ups, growth & live spikes", prefs.audienceEnabled) {
                    onUpdatePrefs(prefs.copy(audienceEnabled = it))
                }
            }
        }

        // Sound Behavior
        item {
            ObsidianPanel {
                SectionHeader("Notification Sound", "Control alert sound behavior")
                Spacer(modifier = Modifier.height(4.dp))
                RadioOptionRow("Smart Sound", "Sound for important alerts only", prefs.soundMode == "smart") {
                    onUpdatePrefs(prefs.copy(soundMode = "smart"))
                }
                RadioOptionRow("Every Event", "Play sound for every alert", prefs.soundMode == "every") {
                    onUpdatePrefs(prefs.copy(soundMode = "every"))
                }
                RadioOptionRow("Silent", "No sound (quiet notifications)", prefs.soundMode == "silent") {
                    onUpdatePrefs(prefs.copy(soundMode = "silent"))
                }
            }
        }

        // Grouping Behavior
        item {
            ObsidianPanel {
                SectionHeader("Multiple Notifications", "How alerts appear in Android shade")
                Spacer(modifier = Modifier.height(4.dp))
                RadioOptionRow("Individual", "One event = one notification card", prefs.groupingMode == "individual") {
                    onUpdatePrefs(prefs.copy(groupingMode = "individual"))
                }
                RadioOptionRow("Grouped", "Stack alerts under Nelytics group", prefs.groupingMode == "grouped") {
                    onUpdatePrefs(prefs.copy(groupingMode = "grouped"))
                }
                RadioOptionRow("Summary", "Single summary notification for updates", prefs.groupingMode == "summary") {
                    onUpdatePrefs(prefs.copy(groupingMode = "summary"))
                }
            }
        }

        // After Reboot Behavior
        item {
            ObsidianPanel {
                SectionHeader("After Reboot", "When phone restarts")
                Spacer(modifier = Modifier.height(4.dp))
                RadioOptionRow("Important Only", "Restore unread important alerts only", prefs.rebootMode == "important") {
                    onUpdatePrefs(prefs.copy(rebootMode = "important"))
                }
                RadioOptionRow("All Unread", "Restore all unread notifications", prefs.rebootMode == "all_unread") {
                    onUpdatePrefs(prefs.copy(rebootMode = "all_unread"))
                }
                RadioOptionRow("None", "Do not restore notifications after reboot", prefs.rebootMode == "none") {
                    onUpdatePrefs(prefs.copy(rebootMode = "none"))
                }
            }
        }

        // Screen off / Powered off info card (from user infographic)
        item {
            ObsidianPanel(borderColor = CyanTelemetry.copy(alpha = 0.45f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = CyanTelemetry, modifier = Modifier.size(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Screen Off & Phone Restart",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Text(
                            "• Screen locked/off: alerts continue arriving on the lock screen.\n• Phone powered off: notifications cannot display until powered back on.\n• After restart: unread important alerts restore automatically without duplicates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
            }
        }

        // Preview Buttons (clearly labeled Preview — does not add fake financial data)
        item {
            ObsidianPanel(borderColor = NelyticsGold.copy(alpha = 0.4f)) {
                SectionHeader("Preview Banner & Sound", "Verify display without affecting real data")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onPreviewHarakaPay,
                        colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                        modifier = Modifier.weight(1f).testTag("preview_harakapay_notif_button"),
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(5.dp))
                        Text("HarakaPay", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPreviewRevenue,
                        modifier = Modifier.weight(1f).testTag("preview_revenue_notif_button"),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = NelyticsEmeraldBright)
                        Spacer(modifier = Modifier.size(5.dp))
                        Text("Revenue", color = NelyticsEmeraldBright, maxLines = 1)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnEmerald,
                checkedTrackColor = NelyticsEmeraldBright,
            ),
        )
    }
}

@Composable
private fun RadioOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = NelyticsEmeraldBright),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
    }
}
