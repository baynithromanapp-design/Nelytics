package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeliBlue
import com.example.ui.theme.NeliCyan
import com.example.ui.theme.NeliOrange
import com.example.ui.theme.NeliPink
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.OrangeWarm
import com.example.ui.theme.VioletSeries

private data class HubItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
fun MoreHubScreen(
    onNavigateRoute: (String) -> Unit,
) {
    val modules = listOf(
        HubItem("notifications", "Notifications Center", "HarakaPay, Revenue & Audience alert history", Icons.Rounded.Notifications, NelyticsEmerald),
        HubItem("notification_settings", "Notification Settings", "Lock screen, floating banner, sound & reboot", Icons.Rounded.NotificationsActive, NeliCyan),
        HubItem("harakapay", "HarakaPay Direct (TZ)", "Mobile money wallet, completed orders & USSD collect", Icons.Rounded.Payments, NelyticsEmerald),
        HubItem("releases", "APK Releases (GitHub)", "Total APK downloads & updates (baynith1/Nelitv)", Icons.Rounded.SystemUpdate, NelyticsEmerald),
        HubItem("website", "Website & Adsterra", "NeliPlay web traffic, domains & Adsterra earnings", Icons.Rounded.Language, NeliOrange),
        HubItem("countries", "Country Analytics", "World map, TZ, KE, UG & rankings", Icons.Rounded.Public, NeliCyan),
        HubItem("devices", "Devices & App Versions", "Manufacturers, OS & outdated builds", Icons.Rounded.Devices, NeliBlue),
        HubItem("content", "Content Performance", "Movies, series, dramas & milestones", Icons.Rounded.Movie, NeliOrange),
        HubItem("search", "Search Analytics", "Top queries & zero-result titles", Icons.Rounded.Search, NeliPink),
        HubItem("downloads", "Download Analytics", "Outcomes & rewarded unlocks", Icons.Rounded.Download, CyanTelemetry),
        HubItem("retention", "Engagement & Retention", "D1 / D7 / D30 cohorts & DAU/MAU", Icons.Rounded.Timeline, VioletSeries),
        HubItem("health", "Technical Health", "Crashes, playback & API errors", Icons.Rounded.HealthAndSafety, OrangeWarm),
        HubItem("reports", "Reports & Exports", "Generate CSV & PDF analytics reports", Icons.Rounded.Assessment, NeliPink),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("more_hub_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "More tools",
                subtitle = "NeliPlay Android monitoring suite",
            )
        }
        item {
            ObsidianPanel(contentPadding = PaddingValues(0.dp)) {
                modules.forEachIndexed { idx, item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hub_${item.route}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateRoute(item.route) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(item.accent.copy(alpha = 0.14f))
                                    .border(1.dp, item.accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(item.icon, contentDescription = null, tint = item.accent, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = InkPrimary)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = InkMuted)
                        }
                        if (idx < modules.lastIndex) {
                            HorizontalDivider(
                                color = ObsidianBorder,
                                thickness = 1.dp,
                                modifier = Modifier.padding(start = 68.dp),
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
