package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NotificationEntity
import com.example.ui.components.EmptyDataState
import com.example.ui.components.FilterChipPill
import com.example.ui.components.ObsidianPanel
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    unreadCount: Int,
    onMarkRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateTarget: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf("all") }

    val filtered = remember(notifications, selectedTab) {
        when (selectedTab) {
            "harakapay" -> notifications.filter { it.category == "harakapay" }
            "revenue" -> notifications.filter { it.category == "revenue" || it.category == "harakapay" }
            "audience" -> notifications.filter { it.category == "audience" }
            else -> notifications
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("notifications_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top action strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (unreadCount > 0) "$unreadCount unread alert${if (unreadCount == 1) "" else "s"}" else "All caught up",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (unreadCount > 0) NelyticsEmeraldBright else InkSecondary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read"),
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = NelyticsEmeraldBright)
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Mark all", color = NelyticsEmeraldBright)
                        }
                    }
                    if (notifications.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("notifications_clear_all"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear all", tint = InkSecondary)
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("notifications_open_settings"),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Notification settings", tint = NelyticsEmeraldBright)
                    }
                }
            }
        }

        // Category Tabs matching infographic + HarakaPay tab
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All",
                    "harakapay" to "HarakaPay",
                    "revenue" to "Revenue",
                    "audience" to "Audience",
                ).forEach { (key, label) ->
                    FilterChipPill(
                        label = label,
                        selected = selectedTab == key,
                        onClick = { selectedTab = key },
                        accentColor = when (key) {
                            "harakapay" -> NelyticsGold
                            "audience" -> CyanTelemetry
                            else -> NelyticsEmeraldBright
                        },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ObsidianPanel {
                    EmptyDataState(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "No notifications yet",
                        description = if (selectedTab == "harakapay") {
                            "Completed HarakaPay payments & Wallet+Float increases appear here automatically."
                        } else {
                            "Revenue, HarakaPay, registration & audience alerts appear here as NeliPlay updates."
                        },
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                NotificationRowCard(
                    item = item,
                    onClick = {
                        if (!item.isRead) onMarkRead(item.id)
                        if (item.targetRoute.isNotBlank()) onNavigateTarget(item.targetRoute)
                    },
                    onDelete = { onDelete(item.id) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun NotificationRowCard(
    item: NotificationEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = when (item.category) {
        "harakapay" -> NelyticsGold
        "audience" -> CyanTelemetry
        else -> NelyticsEmeraldBright
    }
    val icon = when (item.category) {
        "harakapay" -> Icons.Rounded.Payments
        "audience" -> Icons.Rounded.People
        else -> Icons.Rounded.TrendingUp
    }
    val timeText = remember(item.createdAtEpochMs) {
        val diffMin = ((System.currentTimeMillis() - item.createdAtEpochMs) / 60_000L).coerceAtLeast(0L)
        when {
            diffMin < 1L -> "Just now"
            diffMin < 60L -> "${diffMin}m ago"
            diffMin < 1440L -> "${diffMin / 60L}h ago"
            else -> SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(item.createdAtEpochMs))
        }
    }

    ObsidianPanel(
        borderColor = if (!item.isRead) accent.copy(alpha = 0.55f) else ObsidianBorder,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_item_${item.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.15f))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!item.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = InkMuted,
                    )
                }

                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = when (item.category) {
                                    "harakapay" -> "HARAKAPAY"
                                    "audience" -> "AUDIENCE"
                                    else -> "REVENUE"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }
                        if (item.amountLabel.isNotBlank()) {
                            Text(
                                text = item.amountLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete alert",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
