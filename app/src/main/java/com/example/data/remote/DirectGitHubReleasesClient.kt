package com.example.data.remote

import com.example.data.model.GitHubApkAsset
import com.example.data.model.GitHubReleaseItem
import com.example.data.model.GitHubReleasesSummary
import com.example.data.model.TimeSeriesPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object DirectGitHubReleasesClient {

    const val DEFAULT_OWNER = "baynith1"
    const val DEFAULT_REPO = "Nelitv"
    private const val API_BASE = "https://api.github.com"
    private const val PER_PAGE = 100
    private const val MAX_PAGES = 10

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun fetchReleases(
        owner: String = DEFAULT_OWNER,
        repo: String = DEFAULT_REPO,
        bearerToken: String = "",
    ): Result<GitHubReleasesSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim().removeSuffix(".git")
            require(cleanOwner.isNotBlank() && cleanRepo.isNotBlank()) {
                "Invalid GitHub repository ($owner/$repo)."
            }

            val rawReleases = mutableListOf<JSONObject>()
            var hasMore = true
            for (page in 1..MAX_PAGES) {
                if (!hasMore) break
                val url = "$API_BASE/repos/$cleanOwner/$cleanRepo/releases?per_page=$PER_PAGE&page=$page"
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", "Nelytics-Android")
                if (bearerToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
                }

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val hint = when (resp.code) {
                            404 -> "Repository $cleanOwner/$cleanRepo not found or is private."
                            403, 429 -> "GitHub API rate limit reached (try again shortly)."
                            else -> "GitHub API HTTP ${resp.code}"
                        }
                        error(hint)
                    }
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { obj ->
                            if (!obj.optBoolean("draft", false)) {
                                rawReleases += obj
                            }
                        }
                    }
                    hasMore = arr.length() >= PER_PAGE
                }
            }

            val parsedAscending = rawReleases.map { obj ->
                val tag = obj.optString("tag_name").ifBlank { obj.optString("name", "release") }
                val title = obj.optString("name").ifBlank { tag }
                val published = obj.optString("published_at")
                    .ifBlank { obj.optString("created_at") }
                val prerelease = obj.optBoolean("prerelease", false)
                val htmlUrl = obj.optString("html_url")
                val assetsArr = obj.optJSONArray("assets") ?: JSONArray()

                val apkAssets = mutableListOf<GitHubApkAsset>()
                var apkSum = 0L
                var allAssetsSum = 0L
                for (j in 0 until assetsArr.length()) {
                    val asset = assetsArr.optJSONObject(j) ?: continue
                    val name = asset.optString("name")
                    val contentType = asset.optString("content_type")
                    val dl = asset.optLong("download_count", 0L).coerceAtLeast(0L)
                    val size = asset.optLong("size", 0L).coerceAtLeast(0L)
                    val dlUrl = asset.optString("browser_download_url")
                    allAssetsSum += dl
                    val isApk = name.endsWith(".apk", ignoreCase = true) ||
                        contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
                    if (isApk) {
                        apkSum += dl
                        apkAssets += GitHubApkAsset(
                            name = name,
                            downloadCount = dl,
                            sizeBytes = size,
                            downloadUrl = dlUrl,
                        )
                    }
                }
                GitHubReleaseItem(
                    tagName = tag,
                    releaseName = title,
                    publishedAtIso = published,
                    isPrerelease = prerelease,
                    htmlUrl = htmlUrl,
                    apkDownloads = apkSum,
                    allAssetDownloads = allAssetsSum,
                    apkAssets = apkAssets.sortedByDescending { it.downloadCount },
                )
            }.sortedBy { it.publishedAtIso }

            val markedAscending = parsedAscending.mapIndexed { index, item ->
                item.copy(
                    isFirstTag = index == 0,
                    isLatestTag = index == parsedAscending.lastIndex,
                )
            }

            val first = markedAscending.firstOrNull()
            val latest = markedAscending.lastOrNull()
            val top = markedAscending.maxByOrNull { it.apkDownloads }
            val totalApk = markedAscending.sumOf { it.apkDownloads }
            val totalAllAssets = markedAscending.sumOf { it.allAssetDownloads }
            val updateCount = (markedAscending.size - 1).coerceAtLeast(0)
            val updateTagsDownloads = if (markedAscending.size > 1) {
                markedAscending.drop(1).sumOf { it.apkDownloads }
            } else {
                0L
            }

            val series = markedAscending.map { item ->
                TimeSeriesPoint(
                    label = item.tagName.take(10),
                    value = item.apkDownloads.toDouble(),
                )
            }

            GitHubReleasesSummary(
                owner = cleanOwner,
                repo = cleanRepo,
                connected = true,
                totalReleases = markedAscending.size,
                updateReleasesCount = updateCount,
                firstTag = first?.tagName,
                firstTagPublishedIso = first?.publishedAtIso,
                firstTagApkDownloads = first?.apkDownloads ?: 0L,
                latestTag = latest?.tagName,
                latestTagPublishedIso = latest?.publishedAtIso,
                latestTagApkDownloads = latest?.apkDownloads ?: 0L,
                topTag = top?.tagName,
                topTagApkDownloads = top?.apkDownloads ?: 0L,
                totalApkDownloads = totalApk,
                updateTagsApkDownloads = updateTagsDownloads,
                totalAllAssetDownloads = totalAllAssets,
                releases = markedAscending.asReversed(), // newest -> oldest for list UI
                downloadSeries = series,
                errorMessage = null,
                lastSyncedEpochMs = System.currentTimeMillis(),
            )
        }
    }
}
