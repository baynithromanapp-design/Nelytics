package com.example.data.model

data class GitHubApkAsset(
    val name: String,
    val downloadCount: Long,
    val sizeBytes: Long,
    val downloadUrl: String = "",
)

data class GitHubReleaseItem(
    val tagName: String,
    val releaseName: String,
    val publishedAtIso: String,
    val isPrerelease: Boolean,
    val isFirstTag: Boolean = false,
    val isLatestTag: Boolean = false,
    val htmlUrl: String = "",
    val apkDownloads: Long = 0L,
    val allAssetDownloads: Long = 0L,
    val apkAssets: List<GitHubApkAsset> = emptyList(),
)

data class GitHubReleasesSummary(
    val owner: String = "baynith1",
    val repo: String = "Nelitv",
    val connected: Boolean = false,
    val totalReleases: Int = 0,
    val updateReleasesCount: Int = 0,
    val firstTag: String? = null,
    val firstTagPublishedIso: String? = null,
    val firstTagApkDownloads: Long = 0L,
    val latestTag: String? = null,
    val latestTagPublishedIso: String? = null,
    val latestTagApkDownloads: Long = 0L,
    val topTag: String? = null,
    val topTagApkDownloads: Long = 0L,
    val totalApkDownloads: Long = 0L,
    val updateTagsApkDownloads: Long = 0L,
    val totalAllAssetDownloads: Long = 0L,
    val releases: List<GitHubReleaseItem> = emptyList(), // newest -> oldest
    val downloadSeries: List<TimeSeriesPoint> = emptyList(), // oldest -> newest
    val errorMessage: String? = null,
    val lastSyncedEpochMs: Long? = null,
) {
    val fullRepoName: String get() = "$owner/$repo"
}
