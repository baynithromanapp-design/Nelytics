package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GitHubReleaseItem
import com.example.ui.components.EmeraldHeroKpiCard
import com.example.ui.components.EmptyDataState
import com.example.ui.components.MetricFormat
import com.example.ui.components.ObsidianPanel
import com.example.ui.components.PdfDownloadButton
import com.example.ui.components.PillBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NeliOrange
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.viewmodel.NelyticsUiState
import java.util.Locale

@Composable
fun GitHubReleasesScreen(
    uiState: NelyticsUiState,
    onRefresh: () -> Unit,
    onExportPdf: () -> Unit = {},
) {
    val g = uiState.snapshot.gitHubReleases
    val context = LocalContext.current
    val isBusy = uiState.isGitHubBusy || uiState.isRefreshing
    val tagSpanLabel = when {
        !g.firstTag.isNullOrBlank() && !g.latestTag.isNullOrBlank() && g.firstTag != g.latestTag ->
            "${g.firstTag} → ${g.latestTag}"
        !g.latestTag.isNullOrBlank() -> g.latestTag
        else -> "No tags yet"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("github_releases_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header status panel
        item {
            ObsidianPanel(
                glowColor = if (g.connected) NelyticsEmerald else null,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NelyticsEmerald.copy(alpha = 0.16f))
                                .border(1.dp, NelyticsEmerald.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = "GitHub APK Releases",
                                tint = NelyticsEmeraldBright,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = g.fullRepoName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(if (g.connected) "Live • " else "Waiting • ")
                                    append(tagSpanLabel)
                                    g.lastSyncedEpochMs?.let {
                                        append(" • ")
                                        append(MetricFormat.timestamp(it))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("github_refresh_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = NelyticsEmeraldBright,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh GitHub releases",
                                tint = NelyticsEmeraldBright,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // Error banner if API failed or rate-limited
        if (!g.errorMessage.isNullOrBlank()) {
            item {
                ObsidianPanel(
                    borderColor = CoralAlert.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("github_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "GitHub sync error",
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (g.connected) "Showing cached data" else "GitHub sync issue",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = CoralAlert,
                            )
                            Text(
                                text = g.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Top 2-up Hero KPIs: Total APK Downloads & Update Releases
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmeraldHeroKpiCard(
                        title = "Total APK downloads",
                        value = if (g.connected) MetricFormat.count(g.totalApkDownloads) else "—",
                        subtitle = tagSpanLabel,
                        icon = Icons.Rounded.Download,
                        accentStyle = true,
                        modifier = Modifier.weight(1f).testTag("github_total_downloads_card"),
                    )
                    EmeraldHeroKpiCard(
                        title = "Update releases",
                        value = if (g.connected) "${g.updateReleasesCount}" else "—",
                        subtitle = if (g.connected) {
                            "${MetricFormat.count(g.updateTagsApkDownloads)} update tag DLs"
                        } else {
                            "${g.totalReleases} tags total"
                        },
                        icon = Icons.Rounded.NewReleases,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("github_update_releases_card"),
                    )
                }

                // Second 2-up Hero KPIs: Latest Tag & Top Tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmeraldHeroKpiCard(
                        title = "Latest tag",
                        value = g.latestTag ?: "—",
                        subtitle = if (g.connected) {
                            "${MetricFormat.count(g.latestTagApkDownloads)} APK DLs"
                        } else {
                            "Waiting for sync"
                        },
                        icon = Icons.Rounded.Android,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("github_latest_tag_card"),
                    )
                    EmeraldHeroKpiCard(
                        title = "Top tag",
                        value = g.topTag ?: "—",
                        subtitle = if (g.connected) {
                            "${MetricFormat.count(g.topTagApkDownloads)} APK DLs"
                        } else {
                            "Most downloaded"
                        },
                        icon = Icons.Rounded.Star,
                        accentStyle = false,
                        modifier = Modifier.weight(1f).testTag("github_top_tag_card"),
                    )
                }
            }
        }

        // Downloads trend chart (first tag -> latest tag)
        item {
            ObsidianPanel(modifier = Modifier.testTag("github_trend_chart_card")) {
                SectionHeader(
                    title = "APK downloads by tag",
                    subtitle = if (g.totalReleases > 0) {
                        "From ${g.firstTag ?: "first tag"} to ${g.latestTag ?: "latest tag"} (${g.totalReleases} releases)"
                    } else {
                        "Historical download trend across tags"
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                PillBarChart(
                    points = g.downloadSeries,
                    primaryColor = NelyticsEmeraldBright,
                    secondaryColor = CyanTelemetry,
                    emptyLabel = "Tap refresh to load GitHub releases",
                )
            }
        }

        // PDF Export for Total NeliPlay App Downloads sheet
        item {
            PdfDownloadButton(
                label = "Download Total App Downloads PDF",
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("github_releases_pdf_button"),
            )
        }

        // Honest measurement note
        item {
            ObsidianPanel(
                borderColor = CyanTelemetry.copy(alpha = 0.28f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = CyanTelemetry,
                        modifier = Modifier.size(18.dp).padding(top = 1.dp),
                    )
                    Text(
                        text = "GitHub counts every .apk file download (download_count) across tags. It cannot separate a fresh install from an in-place update — \"Update Releases\" counts tags published after your first tag (${g.firstTag ?: "v1"}), and \"update tag DLs\" sums downloads on those update tags.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        }

        // Releases list header
        item {
            SectionHeader(
                title = "All release tags (${g.releases.size})",
                subtitle = if (g.totalAllAssetDownloads > g.totalApkDownloads) {
                    "${MetricFormat.count(g.totalApkDownloads)} APK • ${MetricFormat.count(g.totalAllAssetDownloads)} all assets"
                } else {
                    "Newest to oldest • tap a release to open on GitHub"
                },
            )
        }

        if (g.releases.isEmpty()) {
            item {
                ObsidianPanel {
                    EmptyDataState(
                        icon = Icons.Rounded.SystemUpdate,
                        title = if (isBusy) "Fetching GitHub releases..." else "No releases loaded yet",
                        description = if (g.errorMessage.isNullOrBlank()) {
                            "Tap the refresh button above to pull APK download counts from ${g.fullRepoName}."
                        } else {
                            g.errorMessage
                        },
                    )
                }
            }
        } else {
            val maxApkDls = g.topTagApkDownloads.coerceAtLeast(1L)
            items(g.releases, key = { it.tagName }) { release ->
                ReleaseItemCard(
                    release = release,
                    maxDownloads = maxApkDls,
                    onOpen = {
                        if (release.htmlUrl.isNotBlank()) {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
                                context.startActivity(intent)
                            }
                        }
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun ReleaseItemCard(
    release: GitHubReleaseItem,
    maxDownloads: Long,
    onOpen: () -> Unit,
) {
    val progress = (release.apkDownloads.toFloat() / maxDownloads.toFloat()).coerceIn(0f, 1f)
    val pubDate = release.publishedAtIso.take(10).ifBlank { "—" }

    ObsidianPanel(
        onClick = if (release.htmlUrl.isNotBlank()) onOpen else null,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_release_${release.tagName}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                ReleaseBadge(
                    label = release.tagName,
                    color = if (release.isLatestTag) NelyticsEmeraldBright else CyanTelemetry,
                )
                if (release.isLatestTag) {
                    ReleaseBadge(label = "LATEST", color = NelyticsEmerald)
                }
                if (release.isFirstTag) {
                    ReleaseBadge(label = "FIRST", color = NelyticsGold)
                }
                if (release.isPrerelease) {
                    ReleaseBadge(label = "PRE", color = NeliOrange)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = MetricFormat.count(release.apkDownloads),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = NelyticsEmeraldBright,
                )
                Text(
                    text = "DLs",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted,
                )
                if (release.htmlUrl.isNotBlank()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open release on GitHub",
                        tint = InkMuted,
                        modifier = Modifier.size(15.dp).padding(start = 2.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = release.releaseName.ifBlank { release.tagName },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                text = pubDate,
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Progress bar relative to top downloaded tag
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianElevated),
        ) {
            if (release.apkDownloads > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceAtLeast(0.03f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(NelyticsEmerald, NelyticsEmeraldBright),
                            ),
                        ),
                )
            }
        }

        if (release.apkAssets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.5f), thickness = 1.dp)
            Spacer(modifier = Modifier.height(6.dp))
            release.apkAssets.forEachIndexed { idx, asset ->
                val sizeMb = asset.sizeBytes / (1024.0 * 1024.0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Android,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f MB • %s", sizeMb, MetricFormat.count(asset.downloadCount)),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = InkMuted,
                    )
                }
                if (idx < release.apkAssets.lastIndex) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "No .apk asset attached to this tag",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
            )
        }
    }
}

@Composable
private fun ReleaseBadge(
    label: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = color,
            maxLines = 1,
        )
    }
}
