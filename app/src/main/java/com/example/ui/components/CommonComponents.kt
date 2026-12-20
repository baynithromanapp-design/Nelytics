package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateRangeFilter
import com.example.data.model.RealtimeCountryActive
import com.example.data.model.SourceStatus
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MetricRowValueStyle
import com.example.ui.theme.MetricValueStyle
import com.example.ui.theme.NeliAmber
import com.example.ui.theme.NeliBlue
import com.example.ui.theme.NeliCyan
import com.example.ui.theme.NeliOrange
import com.example.ui.theme.NeliPink
import com.example.ui.theme.NeliViolet
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsEmeraldContainer
import com.example.ui.theme.NelyticsEmeraldDeep
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.NelyticsGoldContainer
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnEmerald

@Composable
fun ObsidianPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    glowColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val clickableMod = if (onClick != null) {
        modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        modifier
    }
    val effectiveBorder = if (glowColor != null && borderColor == ObsidianBorder) {
        glowColor.copy(alpha = 0.28f)
    } else {
        borderColor
    }
    Surface(
        modifier = clickableMod,
        shape = shape,
        color = ObsidianCard,
        border = BorderStroke(1.dp, effectiveBorder),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun ActiveNowBanner(
    activeUsersNow: Long?,
    countries: List<RealtimeCountryActive>,
    liveSyncLabel: String,
    secondsToNextSync: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    appActiveNow: Long? = null,
    webActiveNow: Long? = null,
) {
    val infinite = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseScale",
    )

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag("active_now_live_banner"),
    ) {
        // Crisp green N-logo gradient top accent bar (YT Studio Realtime card style)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Brush.horizontalGradient(listOf(NelyticsEmeraldBright, NelyticsEmerald, CyanTelemetry))),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .size((8f * pulseScale).dp)
                                    .clip(CircleShape)
                                    .background(NelyticsEmeraldBright.copy(alpha = 0.28f)),
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(NelyticsEmeraldBright.copy(alpha = pulseAlpha)),
                            )
                        }
                        Text(
                            text = "Realtime",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                    }
                    Text(
                        text = if (liveSyncLabel.contains("cooling", ignoreCase = true)) {
                            liveSyncLabel
                        } else {
                            "$liveSyncLabel • next ${secondsToNextSync}s"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = InkSecondary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MetricFormat.count(activeUsersNow),
                        style = MetricValueStyle.copy(fontSize = 24.sp),
                        color = if (activeUsersNow == null) InkMuted else NelyticsEmeraldBright,
                    )
                    Text(
                        text = "Live now",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = InkSecondary,
                    )
                }
            }

            if (appActiveNow != null || webActiveNow != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(NelyticsEmeraldContainer)
                            .border(1.dp, NelyticsEmerald.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text("APP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp), color = InkSecondary)
                        Text(MetricFormat.count(appActiveNow), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NelyticsEmeraldBright)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF0E2621))
                            .border(1.dp, CyanTelemetry.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text("WEB", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp), color = InkSecondary)
                        Text(MetricFormat.count(webActiveNow), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CyanTelemetry)
                    }
                }
            }

            if (countries.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    countries.take(8).forEach { c ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF102619))
                                .border(1.dp, NelyticsEmerald.copy(alpha = 0.38f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = MetricFormat.countryFlag(c.countryCode),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NelyticsGold,
                            )
                            Text(
                                text = c.countryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = "${c.activeUsers}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NelyticsEmeraldBright,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmeraldHeroKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    delta: String? = null,
    accentStyle: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    val mod = if (onClick != null) {
        modifier.clip(shape).clickable(onClick = onClick)
    } else {
        modifier
    }
    val bgBrush = if (accentStyle) {
        Brush.linearGradient(listOf(NelyticsEmeraldBright, NelyticsEmerald, NeliBlue))
    } else {
        Brush.linearGradient(listOf(ObsidianCard, ObsidianCard))
    }
    val textColor = if (accentStyle) OnEmerald else InkPrimary
    val mutedColor = if (accentStyle) OnEmerald.copy(alpha = 0.78f) else InkSecondary
    val iconTint = if (accentStyle) OnEmerald else NelyticsEmeraldBright
    val borderStroke = if (accentStyle) {
        BorderStroke(1.dp, NeliAmber.copy(alpha = 0.65f))
    } else {
        BorderStroke(1.dp, ObsidianBorder)
    }

    Box(
        modifier = mod
            .border(borderStroke, shape)
            .background(bgBrush, shape)
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp),
                )
            }

            Text(
                text = value,
                style = MetricValueStyle.copy(fontSize = 24.sp),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (delta != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (accentStyle) OnEmerald.copy(alpha = 0.14f) else NelyticsEmeraldContainer)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = delta,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (accentStyle) OnEmerald else NelyticsEmeraldBright,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetricStatRow(
    label: String,
    value: String,
    dotColor: Color = CyanTelemetry,
    helper: String? = null,
    showDivider: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .border(2.dp, dotColor, CircleShape)
                        .background(dotColor.copy(alpha = 0.25f)),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (helper != null) {
                        Text(
                            text = helper,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MetricRowValueStyle,
                color = if (value == "—") InkMuted else dotColor,
            )
        }
        if (showDivider) {
            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.65f), thickness = 1.dp)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = NelyticsEmerald,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun DateRangeBar(
    selected: DateRangeFilter,
    onSelected: (DateRangeFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DateRangeFilter.dashboardEntries.forEach { filter ->
            val isSelected = filter == selected
            val bg by animateColorAsState(
                if (isSelected) NelyticsEmerald else ObsidianElevated,
                label = "rangeBg",
            )
            val fg by animateColorAsState(
                if (isSelected) OnEmerald else InkSecondary,
                label = "rangeFg",
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, if (isSelected) NelyticsEmerald else ObsidianBorder, RoundedCornerShape(50))
                    .clickable { onSelected(filter) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("date_range_${filter.apiValue}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = filter.shortLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = fg,
                )
            }
        }
    }
}

@Composable
fun IntegrationStatusBadge(
    status: SourceStatus,
    modifier: Modifier = Modifier,
) {
    val (bg, fg, icon) = when (status) {
        SourceStatus.CONNECTED -> Triple(NelyticsEmeraldContainer, NelyticsEmeraldBright, Icons.Rounded.CheckCircle)
        SourceStatus.PARTIAL -> Triple(NelyticsGoldContainer, NelyticsGold, Icons.Rounded.Info)
        SourceStatus.NOT_CONFIGURED -> Triple(ObsidianElevated, InkSecondary, Icons.Rounded.CloudOff)
        SourceStatus.ERROR -> Triple(CoralContainer, CoralAlert, Icons.Rounded.ErrorOutline)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}

@Composable
fun UnavailableBanner(
    title: String,
    message: String,
    actionLabel: String = "Configure Backend",
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = NelyticsGoldContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, NelyticsGold.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = NelyticsGold,
                modifier = Modifier.padding(top = 2.dp).size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = NelyticsGold,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary.copy(alpha = 0.88f),
                )
                if (onActionClick != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$actionLabel →",
                        style = MaterialTheme.typography.labelLarge,
                        color = NelyticsEmeraldBright,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onActionClick)
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TopAppHeader(
    title: String,
    subtitle: String,
    isConnected: Boolean,
    isRefreshing: Boolean,
    showCurrencyInTzs: Boolean = false,
    onToggleCurrency: () -> Unit = {},
    onExportPdf: (() -> Unit)? = null,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    onLogoTap: () -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("header_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = InkPrimary,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onLogoTap,
                    ),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    ),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(10.dp),
                            strokeWidth = 1.6.dp,
                            color = NelyticsEmeraldBright,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isConnected) NelyticsEmeraldBright else NelyticsGold),
                        )
                    }
                    Text(
                        text = if (isRefreshing) "Syncing..." else subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isConnected || isRefreshing) NelyticsEmeraldBright else NelyticsGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (onOpenNotifications != null) {
                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ObsidianElevated)
                            .border(1.dp, ObsidianBorder, CircleShape)
                            .testTag("header_notifications_button")
                            .semantics { contentDescription = "Open notifications" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Notifications",
                            tint = if (unreadNotificationCount > 0) NelyticsEmeraldBright else InkPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (unreadNotificationCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NelyticsEmeraldBright)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (unreadNotificationCount > 9) "9+" else "$unreadNotificationCount",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = OnEmerald,
                            )
                        }
                    }
                }
            }
            if (onExportPdf != null) {
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ObsidianElevated)
                        .border(1.dp, ObsidianBorder, CircleShape)
                        .testTag("header_pdf_button")
                        .semantics { contentDescription = "Download PDF report" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "Download PDF",
                        tint = NelyticsEmeraldBright,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Surface(
                onClick = onToggleCurrency,
                shape = RoundedCornerShape(50),
                color = if (showCurrencyInTzs) NelyticsGoldContainer else ObsidianElevated,
                border = BorderStroke(
                    1.dp,
                    if (showCurrencyInTzs) NelyticsGold.copy(alpha = 0.7f) else NelyticsEmerald.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("header_currency_button")
                    .semantics { contentDescription = "Switch currency between USD and TZS" },
            ) {
                Text(
                    text = if (showCurrencyInTzs) "TZS" else "USD",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (showCurrencyInTzs) NelyticsGold else NelyticsEmeraldBright,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
fun PlatformSplitBar(
    webCount: Long?,
    appCount: Long?,
    title: String = "Audience share (Web vs App)",
    leftLabel: String = "Web",
    rightLabel: String = "App",
    modifier: Modifier = Modifier,
) {
    val w = (webCount ?: 0L).coerceAtLeast(0L)
    val a = (appCount ?: 0L).coerceAtLeast(0L)
    val total = w + a
    val webPct = if (total > 0L) (w.toDouble() / total.toDouble()) * 100.0 else 0.0
    val appPct = if (total > 0L) (a.toDouble() / total.toDouble()) * 100.0 else 0.0

    ObsidianPanel(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
            )
            Text(
                text = if (total > 0L) "${MetricFormat.compactCount(total)} total" else "—",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianElevated)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(50)),
        ) {
            if (total > 0L) {
                if (w > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(w.toFloat().coerceAtLeast(0.01f))
                            .height(18.dp)
                            .background(Brush.horizontalGradient(listOf(CyanTelemetry, NeliBlue))),
                    )
                }
                if (a > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(a.toFloat().coerceAtLeast(0.01f))
                            .height(18.dp)
                            .background(Brush.horizontalGradient(listOf(NelyticsEmerald, NelyticsEmeraldBright))),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(CyanTelemetry))
                Text(
                    text = "$leftLabel: ${if (total > 0L) String.format(java.util.Locale.US, "%.1f%%", webPct) else "—"} (${MetricFormat.compactCount(webCount)})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "$rightLabel: ${if (total > 0L) String.format(java.util.Locale.US, "%.1f%%", appPct) else "—"} (${MetricFormat.compactCount(appCount)})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                )
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(NelyticsEmeraldBright))
            }
        }
    }
}

@Composable
fun PdfDownloadButton(
    label: String = "Download PDF Report",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
) {
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            border = BorderStroke(1.dp, NelyticsEmerald.copy(alpha = 0.6f)),
            modifier = modifier.minimumInteractiveComponentSize(),
        ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = NelyticsEmeraldBright, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = NelyticsEmeraldBright, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    } else {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
            modifier = modifier.minimumInteractiveComponentSize(),
        ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun CustomDateRangeDialog(
    initialStartIso: String?,
    initialEndIso: String?,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit,
) {
    val today = remember {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }
    val thirtyDaysAgo = remember {
        val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -30) }
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
    }
    var startText by remember { mutableStateOf(initialStartIso ?: thirtyDaysAgo) }
    var endText by remember { mutableStateOf(initialEndIso ?: today) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text(
                "Custom Date Range",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter dates in YYYY-MM-DD format.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it.trim(); errorMsg = null },
                    label = { Text("Start Date") },
                    placeholder = { Text("2026-01-01") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_start_date_input"),
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it.trim(); errorMsg = null },
                    label = { Text("End Date") },
                    placeholder = { Text(today) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_end_date_input"),
                )
                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CoralAlert) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val iso = Regex("^\\d{4}-\\d{2}-\\d{2}$")
                    if (!iso.matches(startText) || !iso.matches(endText)) {
                        errorMsg = "Use YYYY-MM-DD format (e.g. $today)."
                    } else if (startText > endText) {
                        errorMsg = "Start date must be before or equal to end date."
                    } else {
                        onApply(startText, endText)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NelyticsEmerald, contentColor = OnEmerald),
                modifier = Modifier.testTag("apply_custom_date_button"),
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        },
    )
}

enum class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    OVERVIEW("overview", "Dashboard", Icons.Rounded.SpaceDashboard, Icons.Outlined.Analytics),
    USERS("users", "Users", Icons.Rounded.People, Icons.Outlined.People),
    LIVE("live", "Live", Icons.Rounded.Sensors, Icons.Outlined.Sensors),
    REVENUE("revenue", "Earn", Icons.Rounded.MonetizationOn, Icons.Outlined.AttachMoney),
    MORE("more", "More", Icons.Rounded.GridView, Icons.Outlined.GridView),
}

@Composable
fun NelyticsBottomBar(
    currentRoute: String,
    onSelect: (BottomNavTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = ObsidianVoid,
    ) {
        Column {
            HorizontalDivider(color = ObsidianBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(tab) }
                            .padding(vertical = 6.dp)
                            .testTag("nav_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else InkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (selected) Color.White else InkMuted,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .width(if (selected) 22.dp else 0.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NelyticsEmeraldBright, NelyticsEmerald, CyanTelemetry),
                                    ),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = NelyticsEmerald,
) {
    val bg = if (selected) accentColor.copy(alpha = 0.18f) else ObsidianElevated
    val fg = if (selected) accentColor else InkSecondary
    val border = if (selected) accentColor else ObsidianBorder
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun EmptyDataState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(ObsidianElevated)
                .border(1.dp, ObsidianBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = InkMuted, modifier = Modifier.size(22.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = InkPrimary,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = InkMuted,
        )
    }
}
