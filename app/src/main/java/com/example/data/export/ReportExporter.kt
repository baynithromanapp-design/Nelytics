package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.PayoutRecordEntity
import com.example.data.model.DashboardSnapshot
import com.example.data.model.DateRangeFilter
import com.example.data.model.ExchangeRateConfig
import com.example.data.model.UnityConfig
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportType(val label: String, val description: String) {
    DASHBOARD_SUMMARY("Dashboard Summary", "Realtime data, App vs Web users, shared accounts, ad estimates & devices"),
    MONTHLY_EARNINGS_COMBINED("Combined Monthly Earnings", "Unity Ads (App) + Adsterra (Web) + HarakaPay (TZ) USD/TZS statement"),
    HARAKAPAY_EARNINGS("HarakaPay Direct (TZ)", "Tanzania TZS wallet balance, time earnings & completed transactions"),
    UNITY_REVENUE("Unity Ads Revenue", "App ad earnings, eCPM, fill rate, placements & payout ledger"),
    ADSTERRA_REVENUE("Adsterra Website Revenue", "Website ad earnings, impressions, clicks, CTR, CPM & domains"),
    USERS("Users & Countries Report", "Total App + Web users, shared registrations & full country table"),
    LIVE_SNAPSHOT("Live Activity Snapshot", "Current App vs Web viewers, live countries & active screens"),
    WEBSITE_ANALYTICS("NeliPlay Website Analytics", "Visitors, page views, top movies/pages, cities & countries"),
    COMPLETE("Complete Business Report", "Full executive pack covering users, web, app & monetization"),
    REGISTRATIONS("Registrations Report", "Shared registered accounts, sign-ups & growth"),
    LOGINS("Login Analytics", "Unique login users vs total successful login events"),
    COUNTRIES("Country Report", "Combined App + Web rankings across all countries"),
    DEVICES("Device & App Versions", "Web & mobile device categories, OS & app builds"),
    CONTENT("Content Performance", "Movies, series, pages & playback milestones"),
    SEARCH("Search Analytics", "Top queries, zero-result titles & conversion"),
    DOWNLOADS("Download Analytics", "Attempts, successes, failures & rewarded unlocks"),
    APK_RELEASES_DOWNLOADS("Total NeliPlay App Downloads", "GitHub APK releases, total downloads from first tag to latest & updates"),
    RETENTION("Retention & Engagement", "D1/D7/D30 cohorts, DAU/MAU ratio & session duration"),
}

private sealed class PdfBlock {
    data class Section(val title: String) : PdfBlock()
    data class Row(val label: String, val value: String, val highlight: Boolean = false) : PdfBlock()
}

private data class PdfKpi(val label: String, val value: String, val sub: String)

object ReportExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun timestampSlug(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun fmt(v: Any?): String = v?.toString() ?: "UNAVAILABLE"

    private fun fmtUsd(v: Double?, decimals: Int = 2): String {
        if (v == null) return "UNAVAILABLE"
        val useDec = if (kotlin.math.abs(v) > 0.0 && kotlin.math.abs(v) < 1.0 && decimals < 4) 4 else decimals
        return String.format(Locale.US, "$%,.${useDec}f", v)
    }

    private fun fmtTzs(v: Double?, rate: ExchangeRateConfig): String =
        if (v == null) "UNAVAILABLE" else String.format(Locale.US, "TZS %,.0f (est.)", v * rate.usdToTzsRate)

    private fun fmtRange(snapshot: DashboardSnapshot): String =
        if (snapshot.range == DateRangeFilter.CUSTOM &&
            !snapshot.customStartDateIso.isNullOrBlank() &&
            !snapshot.customEndDateIso.isNullOrBlank()
        ) {
            "${snapshot.customStartDateIso} to ${snapshot.customEndDateIso}"
        } else {
            snapshot.range.displayLabel
        }

    private fun csvEscape(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun buildKpis(
        type: ReportType,
        snapshot: DashboardSnapshot,
        exchangeRate: ExchangeRateConfig,
        appPropertyId: String? = null,
    ): List<PdfKpi> {
        val ov = snapshot.overview
        val web = snapshot.website
        val unity = snapshot.unity
        val adsterra = snapshot.adsterra
        val appUsers = ov.totalUsers
        val webUsers = web.totalUsers ?: web.activeUsers
        val combinedUsers = if (appUsers == null && webUsers == null) null else (appUsers ?: 0L) + (webUsers ?: 0L)
        val rate = exchangeRate.usdToTzsRate.coerceAtLeast(1.0)
        val hp = snapshot.harakaPay
        val hpTotalBalTzs: Double? = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
            (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
        } else null
        val hpActive = hpTotalBalTzs != null || hp.apiConfigured || hp.connected || hp.completedCount > 0 || hp.thisMonthTzs > 0.0 || hp.allTimeTzs > 0.0
        val hpRealMtdTzs: Double? = when {
            hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.thisMonthTzs)
            hp.thisMonthTzs > 0.0 -> hp.thisMonthTzs
            hpActive -> 0.0
            else -> null
        }
        val hpRealAllTzs: Double? = when {
            hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.allTimeTzs)
            hp.allTimeTzs > 0.0 -> hp.allTimeTzs
            hpActive -> 0.0
            else -> null
        }
        val hpRealMtdUsd = hpRealMtdTzs?.let { it / rate }
        val hpRealAllUsd = hpRealAllTzs?.let { it / rate }
        val unityMonth = unity.revenueThisMonthUsd ?: ov.unityRevenueUsd
        val adsMonth = if (adsterra.apiConfigured) adsterra.revenueThisMonthUsd else null
        val adsCombinedMonth = sumNullable(unityMonth, adsMonth)
        val totalEarningsMtdUsd = sumNullable(unityMonth, adsMonth, hpRealMtdUsd)

        return when (type) {
            ReportType.MONTHLY_EARNINGS_COMBINED, ReportType.COMPLETE -> listOf(
                PdfKpi("TOTAL EARNINGS", fmtUsd(totalEarningsMtdUsd), fmtTzs(totalEarningsMtdUsd, exchangeRate)),
                PdfKpi(
                    "HARAKAPAY (REAL)",
                    hpRealMtdTzs?.let { String.format(Locale.US, "TZS %,.0f", it) } ?: "UNAVAILABLE",
                    hpRealMtdUsd?.let { "≈ ${fmtUsd(it)} • W+F live" } ?: "Not configured",
                ),
                PdfKpi("ADS (UNITY+ADST.)", fmtUsd(adsCombinedMonth), "U ${fmtUsd(unityMonth)} • A ${fmtUsd(adsMonth)}"),
            )
            ReportType.UNITY_REVENUE -> listOf(
                PdfKpi("THIS MONTH", fmtUsd(unity.revenueThisMonthUsd), fmtTzs(unity.revenueThisMonthUsd, exchangeRate)),
                PdfKpi("LAST 30 DAYS", fmtUsd(unity.revenueLast30dUsd), "eCPM ${fmtUsd(unity.observedEcpmUsd)}"),
                PdfKpi("FORECAST (EST.)", fmtUsd(unity.forecastMonthUsd), "All-time ${fmtUsd(unity.revenueAllTimeUsd)}"),
            )
            ReportType.ADSTERRA_REVENUE -> listOf(
                PdfKpi("THIS MONTH", fmtUsd(adsMonth), fmtTzs(adsMonth, exchangeRate)),
                PdfKpi("LAST 30 DAYS", fmtUsd(if (adsterra.apiConfigured) adsterra.revenueLast30dUsd else null), "CPM ${fmtUsd(adsterra.avgCpmUsd, 3)}"),
                PdfKpi("IMPRESSIONS", fmt(adsterra.totalImpressions), "Clicks ${fmt(adsterra.totalClicks)}"),
            )
            ReportType.HARAKAPAY_EARNINGS -> listOf(
                PdfKpi(
                    "TOTAL EARNINGS",
                    hpRealAllTzs?.let { String.format(Locale.US, "TZS %,.0f", it) } ?: "UNAVAILABLE",
                    hpRealAllUsd?.let { "≈ ${fmtUsd(it)} • Real W+F" } ?: "Tanzania (TZ) live",
                ),
                PdfKpi(
                    "WALLET BALANCE",
                    hp.walletBalanceTzs?.let { String.format(Locale.US, "TZS %,.0f", it) } ?: "UNAVAILABLE",
                    "Float ${hp.floatBalanceTzs?.let { String.format(Locale.US, "TZS %,.0f", it) } ?: "—"}",
                ),
                PdfKpi("COMPLETED (TX)", String.format(Locale.US, "TZS %,.0f", hp.allTimeTzs), "${hp.completedCount} completed tx"),
            )
            ReportType.LIVE_SNAPSHOT -> listOf(
                PdfKpi("TOTAL LIVE NOW", fmt(ov.currentlyActiveUsers), "${snapshot.realtimeCountries.size} active countries"),
                PdfKpi("WEB LIVE", fmt(web.activeUsersNow), "NeliPlay Website"),
                PdfKpi("APP LIVE", fmt(snapshot.users.currentlyActiveUsers), "NeliPlay Android"),
            )
            ReportType.WEBSITE_ANALYTICS -> listOf(
                PdfKpi("WEB VISITORS", fmt(webUsers), "Live now ${fmt(web.activeUsersNow)}"),
                PdfKpi("PAGE VIEWS", fmt(web.pageViews), "Events ${fmt(web.eventCount)}"),
                PdfKpi("ADSTERRA", fmtUsd(if (adsterra.apiConfigured) adsterra.selectedPeriodRevenueUsd else null), "Web ads"),
            )
            ReportType.APK_RELEASES_DOWNLOADS -> {
                val gh = snapshot.gitHubReleases
                val span = when {
                    !gh.firstTag.isNullOrBlank() && !gh.latestTag.isNullOrBlank() && gh.firstTag != gh.latestTag ->
                        "${gh.firstTag} → ${gh.latestTag}"
                    !gh.latestTag.isNullOrBlank() -> gh.latestTag
                    else -> gh.fullRepoName
                }
                listOf(
                    PdfKpi("TOTAL APK DLs", if (gh.connected) String.format(Locale.US, "%,d", gh.totalApkDownloads) else "UNAVAILABLE", span),
                    PdfKpi("UPDATE RELEASES", if (gh.connected) gh.updateReleasesCount.toString() else "UNAVAILABLE", if (gh.connected) "${String.format(Locale.US, "%,d", gh.updateTagsApkDownloads)} update DLs" else "After first tag"),
                    PdfKpi("TOP TAG", gh.topTag ?: "—", if (gh.connected) "${String.format(Locale.US, "%,d", gh.topTagApkDownloads)} APK DLs" else "Most downloaded"),
                )
            }
            else -> listOf(
                PdfKpi("TOTAL EARNINGS", fmtUsd(totalEarningsMtdUsd), fmtTzs(totalEarningsMtdUsd, exchangeRate)),
                PdfKpi(
                    "HARAKAPAY (REAL)",
                    hpRealMtdTzs?.let { String.format(Locale.US, "TZS %,.0f", it) } ?: "UNAVAILABLE",
                    hpRealMtdUsd?.let { "≈ ${fmtUsd(it)} • W+F live" } ?: "Not configured",
                ),
                PdfKpi("TOTAL USERS", fmt(combinedUsers), "App ${fmt(appUsers)} • Web ${fmt(webUsers)}"),
            )
        }
    }

    private fun buildStructuredBlocks(
        type: ReportType,
        snapshot: DashboardSnapshot,
        exchangeRate: ExchangeRateConfig,
        payouts: List<PayoutRecordEntity>,
        countryFilter: String?,
        appPropertyId: String? = null,
    ): List<PdfBlock> {
        val out = mutableListOf<PdfBlock>()
        val ov = snapshot.overview
        val web = snapshot.website
        val unity = snapshot.unity
        val adsterra = snapshot.adsterra
        val sameProperty = !appPropertyId.isNullOrBlank() && web.propertyId == appPropertyId

        val rate = exchangeRate.usdToTzsRate.coerceAtLeast(1.0)
        val hp = snapshot.harakaPay
        val hpTotalBalTzs: Double? = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
            (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
        } else null
        val hpActive = hpTotalBalTzs != null || hp.apiConfigured || hp.connected || hp.completedCount > 0 || hp.thisMonthTzs > 0.0 || hp.allTimeTzs > 0.0
        val hpRealMtdTzs: Double? = when {
            hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.thisMonthTzs)
            hp.thisMonthTzs > 0.0 -> hp.thisMonthTzs
            hpActive -> 0.0
            else -> null
        }
        val hpRealAllTzs: Double? = when {
            hpTotalBalTzs != null -> maxOf(hpTotalBalTzs, hp.allTimeTzs)
            hp.allTimeTzs > 0.0 -> hp.allTimeTzs
            hpActive -> 0.0
            else -> null
        }
        val hpRealMtdUsd = hpRealMtdTzs?.let { it / rate }
        val hpRealAllUsd = hpRealAllTzs?.let { it / rate }
        val unityMtd = unity.revenueThisMonthUsd ?: ov.unityRevenueUsd
        val adsMtd = if (adsterra.apiConfigured) adsterra.revenueThisMonthUsd else null
        val grandTotalMtdUsd = sumNullable(unityMtd, adsMtd, hpRealMtdUsd)
        val tzsExact: (Double?) -> String = { v ->
            if (v == null) "UNAVAILABLE" else String.format(Locale.US, "TZS %,.0f", v)
        }

        // Top executive summary placed first on Page 1 so Total Earnings & real HarakaPay money appear right at the top
        if (type == ReportType.MONTHLY_EARNINGS_COMBINED ||
            type == ReportType.COMPLETE ||
            type == ReportType.DASHBOARD_SUMMARY ||
            type == ReportType.HARAKAPAY_EARNINGS
        ) {
            out += PdfBlock.Section("Total Earnings Summary")
            if (type == ReportType.HARAKAPAY_EARNINGS) {
                out += PdfBlock.Row("HarakaPay Real Earnings (TZS)", tzsExact(hpRealAllTzs), highlight = true)
                out += PdfBlock.Row("HarakaPay Real Earnings (USD est.)", fmtUsd(hpRealAllUsd), highlight = true)
                out += PdfBlock.Row("Wallet Balance (Live)", tzsExact(hp.walletBalanceTzs))
                out += PdfBlock.Row("Float Balance (Live)", tzsExact(hp.floatBalanceTzs))
                out += PdfBlock.Row("Recorded Completed Tx (All-Time)", "${tzsExact(hp.allTimeTzs)} (${hp.completedCount} tx)")
            } else {
                out += PdfBlock.Row("TOTAL EARNINGS (Combined USD)", fmtUsd(grandTotalMtdUsd), highlight = true)
                out += PdfBlock.Row("TOTAL EARNINGS (Combined TZS)", fmtTzs(grandTotalMtdUsd, exchangeRate), highlight = true)
                out += PdfBlock.Row(
                    "HarakaPay Real (Wallet + Float)",
                    if (hpRealMtdTzs != null) "${tzsExact(hpRealMtdTzs)} (${fmtUsd(hpRealMtdUsd)})" else "UNAVAILABLE",
                    highlight = true,
                )
                out += PdfBlock.Row("Unity Ads (App MTD)", "${fmtUsd(unityMtd)} (${fmtTzs(unityMtd, exchangeRate)})")
                out += PdfBlock.Row("Adsterra (Web MTD)", "${fmtUsd(adsMtd)} (${fmtTzs(adsMtd, exchangeRate)})")
                out += PdfBlock.Row("HarakaPay Completed Tx (MTD)", "${tzsExact(hp.thisMonthTzs)} (${hp.completedCount} tx)")
            }
        }

        out += PdfBlock.Section("Report Metadata")
        out += PdfBlock.Row("Report Title", type.label)
        out += PdfBlock.Row("Date Range", fmtRange(snapshot))
        out += PdfBlock.Row("Country Filter", countryFilter ?: "All Countries")
        out += PdfBlock.Row("Generated At", SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).format(Date()))
        out += PdfBlock.Row("Data Source Status", if (snapshot.isBackendReachable) "CONNECTED (Live API)" else "DISCONNECTED")

        if (type == ReportType.APK_RELEASES_DOWNLOADS || type == ReportType.COMPLETE) {
            val gh = snapshot.gitHubReleases
            val span = when {
                !gh.firstTag.isNullOrBlank() && !gh.latestTag.isNullOrBlank() && gh.firstTag != gh.latestTag ->
                    "${gh.firstTag} → ${gh.latestTag}"
                !gh.latestTag.isNullOrBlank() -> gh.latestTag
                else -> "UNAVAILABLE"
            }
            out += PdfBlock.Section("NeliPlay APK Download Summary")
            out += PdfBlock.Row("GitHub Repository", gh.fullRepoName)
            out += PdfBlock.Row("Sync Status", if (gh.connected) "CONNECTED (GitHub Releases API)" else (gh.errorMessage ?: "UNAVAILABLE"))
            out += PdfBlock.Row("Tag Span (First → Latest)", span)
            out += PdfBlock.Row(
                "Total APK Downloads (All Tags)",
                if (gh.connected) String.format(Locale.US, "%,d", gh.totalApkDownloads) else "UNAVAILABLE",
                highlight = true,
            )
            out += PdfBlock.Row("Total Published Releases", if (gh.connected) gh.totalReleases.toString() else "UNAVAILABLE")
            out += PdfBlock.Row(
                "Update Releases (After First Tag)",
                if (gh.connected) gh.updateReleasesCount.toString() else "UNAVAILABLE",
                highlight = true,
            )
            out += PdfBlock.Row(
                "Update Tag APK Downloads",
                if (gh.connected) String.format(Locale.US, "%,d", gh.updateTagsApkDownloads) else "UNAVAILABLE",
            )
            out += PdfBlock.Row(
                "First Tag (${gh.firstTag ?: "—"}) Downloads",
                if (gh.connected) String.format(Locale.US, "%,d", gh.firstTagApkDownloads) else "UNAVAILABLE",
            )
            out += PdfBlock.Row(
                "Latest Tag (${gh.latestTag ?: "—"}) Downloads",
                if (gh.connected) String.format(Locale.US, "%,d", gh.latestTagApkDownloads) else "UNAVAILABLE",
                highlight = true,
            )
            out += PdfBlock.Row(
                "Top Tag (${gh.topTag ?: "—"}) Downloads",
                if (gh.connected) String.format(Locale.US, "%,d", gh.topTagApkDownloads) else "UNAVAILABLE",
            )
            out += PdfBlock.Row(
                "All Release Asset Downloads",
                if (gh.connected) String.format(Locale.US, "%,d", gh.totalAllAssetDownloads) else "UNAVAILABLE",
            )
            out += PdfBlock.Row("Measurement Note", "GitHub counts every .apk download (fresh + updates)")

            if (gh.releases.isNotEmpty()) {
                out += PdfBlock.Section("Release Tags Breakdown (${gh.releases.size})")
                gh.releases.forEach { rel ->
                    val flags = buildList {
                        if (rel.isLatestTag) add("LATEST")
                        if (rel.isFirstTag) add("FIRST")
                        if (rel.isPrerelease) add("PRE")
                    }.joinToString(", ")
                    val pubDate = rel.publishedAtIso.take(10).ifBlank { "—" }
                    val tagLabel = if (flags.isNotEmpty()) "${rel.tagName} ($flags) • $pubDate" else "${rel.tagName} • $pubDate"
                    out += PdfBlock.Row(
                        tagLabel,
                        String.format(Locale.US, "%,d APK DLs", rel.apkDownloads),
                        highlight = rel.isLatestTag,
                    )
                    rel.apkAssets.forEach { asset ->
                        val sizeMb = String.format(Locale.US, "%.1f MB", asset.sizeBytes / (1024.0 * 1024.0))
                        out += PdfBlock.Row(
                            "  ↳ ${asset.name} ($sizeMb)",
                            String.format(Locale.US, "%,d DLs", asset.downloadCount),
                        )
                    }
                }
            } else {
                out += PdfBlock.Row("Release Tags", "No published GitHub releases loaded yet.")
            }
        }

        if (type == ReportType.DASHBOARD_SUMMARY || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Executive Audience & Revenue")
            out += PdfBlock.Row("Web Users (${snapshot.range.shortLabel})", fmt(web.totalUsers ?: web.activeUsers))
            out += PdfBlock.Row("App Users (${snapshot.range.shortLabel})", fmt(ov.totalUsers))
            out += PdfBlock.Row("Shared Registered Accounts (App & Web)", fmt(ov.totalRegisteredUsers), highlight = true)
            out += PdfBlock.Row("Live Active Now (Combined)", fmt(ov.currentlyActiveUsers), highlight = true)
            out += PdfBlock.Row("Adsterra Estimate (Web USD)", fmtUsd(if (adsterra.apiConfigured) adsterra.selectedPeriodRevenueUsd else null))
            out += PdfBlock.Row("Adsterra Estimate (Web TZS)", fmtTzs(if (adsterra.apiConfigured) adsterra.selectedPeriodRevenueUsd else null, exchangeRate))
            out += PdfBlock.Row("Unity Ads Estimate (App USD)", fmtUsd(ov.unityRevenueUsd))
            out += PdfBlock.Row("Unity Ads Estimate (App TZS)", fmtTzs(ov.unityRevenueUsd, exchangeRate))
        }

        if (type == ReportType.MONTHLY_EARNINGS_COMBINED || type == ReportType.COMPLETE) {
            val adsTd = if (adsterra.apiConfigured) adsterra.revenueTodayUsd else null
            val ads7 = if (adsterra.apiConfigured) adsterra.revenueLast7dUsd else null
            val ads30 = if (adsterra.apiConfigured) adsterra.revenueLast30dUsd else null
            val adsAll = if (adsterra.apiConfigured) adsterra.revenueAllTimeUsd else null

            val hpTdUsd = if (hpActive) hp.todayTzs / rate else null
            val hp7Usd = if (hpActive) hp.thisWeekTzs / rate else null
            val hp30Usd = if (hpActive) hp.last30dTzs / rate else null

            val combinedTd = sumNullable(unity.revenueTodayUsd, adsTd, hpTdUsd)
            val combined7 = sumNullable(unity.revenueLast7dUsd, ads7, hp7Usd)
            val combined30 = sumNullable(unity.revenueLast30dUsd, ads30, hp30Usd)
            val combinedAll = sumNullable(unity.revenueAllTimeUsd, adsAll, hpRealAllUsd)

            out += PdfBlock.Section("Combined Earnings (Unity + Adsterra + HarakaPay)")
            out += PdfBlock.Row("Unity Ads — This Month (MTD)", fmtUsd(unityMtd))
            out += PdfBlock.Row("Adsterra Web — This Month (MTD)", fmtUsd(adsMtd))
            out += PdfBlock.Row(
                "HarakaPay Real (Wallet + Float)",
                if (hpTotalBalTzs != null) "${tzsExact(hpTotalBalTzs)} (${fmtUsd(hpTotalBalTzs / rate)})" else "UNAVAILABLE",
                highlight = true,
            )
            out += PdfBlock.Row(
                "HarakaPay Completed Tx (MTD)",
                if (hpActive) "${tzsExact(hp.thisMonthTzs)} (${fmtUsd(hp.thisMonthTzs / rate)})" else "UNAVAILABLE",
            )
            out += PdfBlock.Row("Today (All 3 Combined USD)", fmtUsd(combinedTd))
            out += PdfBlock.Row("Last 7 Days (All 3 Combined USD)", fmtUsd(combined7))
            out += PdfBlock.Row("Last 30 Days (All 3 Combined USD)", fmtUsd(combined30))
            out += PdfBlock.Row("This Month Total Earnings (USD)", fmtUsd(grandTotalMtdUsd), highlight = true)
            out += PdfBlock.Row("This Month Total Earnings (TZS)", fmtTzs(grandTotalMtdUsd, exchangeRate), highlight = true)
            out += PdfBlock.Row("All-Time History Combined (USD)", fmtUsd(combinedAll))
            out += PdfBlock.Row("All-Time History Combined (TZS)", fmtTzs(combinedAll, exchangeRate))
            out += PdfBlock.Row("Exchange Rate Used", String.format(Locale.US, "1 USD = %,.1f TZS (%s)", exchangeRate.usdToTzsRate, exchangeRate.sourceLabel))
        }

        if (type == ReportType.USERS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("User Analytics (App & Web)")
            out += PdfBlock.Row("App Users", fmt(ov.totalUsers))
            out += PdfBlock.Row("Web Users", fmt(web.totalUsers ?: web.activeUsers))
            out += PdfBlock.Row("Shared Registered Accounts", fmt(snapshot.users.totalRegisteredAccounts ?: ov.totalRegisteredUsers), highlight = true)
            out += PdfBlock.Row("DAU (App) / DAU (Web)", "${fmt(ov.dau)} / ${fmt(web.dau)}")
            out += PdfBlock.Row("WAU (App) / MAU (App)", "${fmt(ov.wau)} / ${fmt(ov.mau)}")
            out += PdfBlock.Row("Sessions (App) / Sessions (Web)", "${fmt(ov.totalSessions)} / ${fmt(web.sessions)}")
            out += PdfBlock.Row("Live Active (App / Web)", "${fmt(snapshot.users.currentlyActiveUsers)} / ${fmt(web.activeUsersNow)}")
        }

        if (type == ReportType.REGISTRATIONS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Shared Registrations")
            out += PdfBlock.Row("Total Registered Accounts", fmt(snapshot.users.totalRegisteredAccounts ?: ov.totalRegisteredUsers), highlight = true)
            out += PdfBlock.Row("New Today", fmt(snapshot.users.newRegistrationsToday))
            out += PdfBlock.Row("New This Week", fmt(snapshot.users.newRegistrationsWeek))
            out += PdfBlock.Row("New This Month", fmt(snapshot.users.newRegistrationsMonth))
            out += PdfBlock.Row("Returning Users", fmt(snapshot.users.returningUsers))
        }

        if (type == ReportType.LOGINS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Login Analytics")
            out += PdfBlock.Row("Total Unique Login Users", fmt(snapshot.users.totalUniqueLoginUsers ?: ov.uniqueLoginUsers))
            out += PdfBlock.Row("Total Successful Login Events", fmt(snapshot.users.totalLoginEvents))
            out += PdfBlock.Row("Failed Login Attempts", fmt(snapshot.users.failedLoginAttempts))
            out += PdfBlock.Row("Last Successful Login", snapshot.users.lastSuccessfulLoginIso ?: "UNAVAILABLE")
        }

        if (type == ReportType.LIVE_SNAPSHOT) {
            out += PdfBlock.Section("Live Viewers Now")
            out += PdfBlock.Row("Combined Live Now", fmt(ov.currentlyActiveUsers), highlight = true)
            out += PdfBlock.Row("App Live Now", fmt(snapshot.users.currentlyActiveUsers))
            out += PdfBlock.Row("Web Live Now", fmt(web.activeUsersNow))
            if (snapshot.realtimeCountries.isNotEmpty()) {
                out += PdfBlock.Section("Live Countries Right Now")
                snapshot.realtimeCountries.forEach { c ->
                    out += PdfBlock.Row("${c.countryName} (${c.countryCode})", "${c.activeUsers} live")
                }
            }
            if (snapshot.liveEvents.isNotEmpty()) {
                out += PdfBlock.Section("Active Screens & Events")
                snapshot.liveEvents.take(25).forEach { ev ->
                    out += PdfBlock.Row("[${ev.platform}] ${ev.title}", ev.detail)
                }
            }
        }

        if (type == ReportType.COUNTRIES || type == ReportType.USERS || type == ReportType.DASHBOARD_SUMMARY || type == ReportType.COMPLETE) {
            val map = linkedMapOf<String, Triple<String, Long, Long>>()
            snapshot.countries.filter { countryFilter == null || it.countryCode == countryFilter }.forEach { c ->
                val u = c.totalUsers ?: c.activeUsers ?: 0L
                val key = c.countryCode.uppercase()
                val prev = map[key]
                map[key] = Triple(prev?.first ?: c.countryName, (prev?.second ?: 0L) + u, prev?.third ?: 0L)
            }
            if (!sameProperty) {
                web.countries.filter { countryFilter == null || it.countryCode == countryFilter }.forEach { c ->
                    val u = c.totalUsers ?: c.activeUsers ?: 0L
                    val key = c.countryCode.uppercase()
                    val prev = map[key]
                    map[key] = Triple(prev?.first ?: c.countryName, prev?.second ?: 0L, (prev?.third ?: 0L) + u)
                }
            }
            val sorted = map.entries.sortedByDescending { it.value.second + it.value.third }.take(30)
            if (sorted.isNotEmpty()) {
                out += PdfBlock.Section("Countries Breakdown (Sorted by Total)")
                sorted.forEach { (code, triple) ->
                    val total = triple.second + triple.third
                    out += PdfBlock.Row(
                        "${triple.first} ($code)",
                        "Total=$total  (App=${triple.second}, Web=${triple.third})",
                    )
                }
            }
        }

        if (type == ReportType.WEBSITE_ANALYTICS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("NeliPlay Website GA4")
            out += PdfBlock.Row("Website Visitors", fmt(web.totalUsers ?: web.activeUsers))
            out += PdfBlock.Row("Page Views", fmt(web.pageViews))
            out += PdfBlock.Row("Event Count", fmt(web.eventCount))
            out += PdfBlock.Row("Sessions", fmt(web.sessions))
            if (web.topPages.isNotEmpty()) {
                out += PdfBlock.Section("Top Website Pages & Movies")
                web.topPages.take(12).forEach { p ->
                    out += PdfBlock.Row(p.title, "${fmt(p.plays)} views")
                }
            }
            if (web.cities.isNotEmpty()) {
                out += PdfBlock.Section("Top Website Cities")
                web.cities.take(12).forEach { c ->
                    out += PdfBlock.Row("${c.city} (${c.countryCode})", "${c.activeUsers} users")
                }
            }
        }

        if (type == ReportType.DEVICES || type == ReportType.DASHBOARD_SUMMARY || type == ReportType.COMPLETE) {
            val cats = (snapshot.devices + web.devices).filter {
                (it.category == "device_category" || it.category == "os" || it.category == "manufacturer") &&
                    (it.userCount ?: 0L) > 0L
            }.groupBy { it.label.replaceFirstChar { ch -> ch.uppercase() } }
                .mapValues { (_, list) -> list.sumOf { it.userCount ?: 0L } }
                .entries.sortedByDescending { it.value }.take(15)
            if (cats.isNotEmpty()) {
                out += PdfBlock.Section("Devices (Web & Mobile App)")
                cats.forEach { (label, cnt) ->
                    out += PdfBlock.Row(label, "$cnt users")
                }
            }
            if (snapshot.appVersions.isNotEmpty() && (type == ReportType.DEVICES || type == ReportType.COMPLETE)) {
                out += PdfBlock.Section("Android App Versions")
                snapshot.appVersions.forEach { v ->
                    out += PdfBlock.Row("v${v.versionName}", "${fmt(v.userCount)} users${if (v.outdated) " (outdated)" else ""}")
                }
            }
        }

        if (type == ReportType.CONTENT || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Content Performance")
            out += PdfBlock.Row("Total Content Views", fmt(ov.totalContentViews))
            snapshot.content.take(15).forEach { item ->
                out += PdfBlock.Row(item.title, "views=${fmt(item.plays)}, opens=${fmt(item.opens)}")
            }
        }

        if (type == ReportType.SEARCH || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Search Analytics")
            out += PdfBlock.Row("Tracked Queries", if (snapshot.searches.isEmpty()) "UNAVAILABLE" else snapshot.searches.size.toString())
            snapshot.searches.take(15).forEach { s ->
                out += PdfBlock.Row(s.query, "count=${fmt(s.totalSearches)}, zero=${s.zeroResults}")
            }
        }

        if (type == ReportType.DOWNLOADS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Download Analytics")
            out += PdfBlock.Row("Total Attempts", fmt(snapshot.downloads.totalAttempts))
            out += PdfBlock.Row("Successful", fmt(snapshot.downloads.successfulDownloads))
            out += PdfBlock.Row("Failed", fmt(snapshot.downloads.failedDownloads))
            out += PdfBlock.Row("Rewarded Unlocks", fmt(snapshot.downloads.rewardedUnlocks))
        }

        if (type == ReportType.RETENTION || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Retention & Engagement")
            out += PdfBlock.Row("DAU/MAU Stickiness", snapshot.retention.stickinessRatioPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "UNAVAILABLE")
            out += PdfBlock.Row("Avg Sessions / User", snapshot.retention.avgSessionsPerUser?.let { String.format(Locale.US, "%.2f", it) } ?: "UNAVAILABLE")
            out += PdfBlock.Row("D1 / D7 / D30", "${fmt(snapshot.retention.d1RetentionPct)} / ${fmt(snapshot.retention.d7RetentionPct)} / ${fmt(snapshot.retention.d30RetentionPct)}")
        }

        if (type == ReportType.UNITY_REVENUE || type == ReportType.MONTHLY_EARNINGS_COMBINED || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Unity Ads (NeliPlay Android)")
            out += PdfBlock.Row("Game ID / Org Core ID", "${UnityConfig.GAME_ID} / ${UnityConfig.ORGANIZATION_CORE_ID}")
            out += PdfBlock.Row("Today (USD)", fmtUsd(unity.revenueTodayUsd))
            out += PdfBlock.Row("Yesterday (USD)", fmtUsd(unity.revenueYesterdayUsd))
            out += PdfBlock.Row("Last 7 Days (USD)", fmtUsd(unity.revenueLast7dUsd))
            out += PdfBlock.Row("Last 30 Days (USD)", fmtUsd(unity.revenueLast30dUsd))
            out += PdfBlock.Row("This Month (USD)", fmtUsd(unity.revenueThisMonthUsd), highlight = true)
            out += PdfBlock.Row("This Month (TZS Estimate)", fmtTzs(unity.revenueThisMonthUsd, exchangeRate))
            out += PdfBlock.Row("All Available History (USD)", fmtUsd(unity.revenueAllTimeUsd))
            out += PdfBlock.Row("Requests / Starts / Impressions", "${fmt(unity.totalRequests)} / ${fmt(unity.totalStarts)} / ${fmt(unity.totalImpressions)}")
            out += PdfBlock.Row("Observed eCPM / Fill Rate", "${fmtUsd(unity.observedEcpmUsd)} / ${unity.fillRatePct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"}")
            if (unity.byCountry.isNotEmpty()) {
                out += PdfBlock.Section("Top Unity Revenue Countries")
                unity.byCountry.take(10).forEach { c ->
                    out += PdfBlock.Row("${c.countryName} (${c.countryCode})", fmtUsd(c.revenueUsd))
                }
            }
            if (payouts.isNotEmpty() && type == ReportType.UNITY_REVENUE) {
                out += PdfBlock.Section("Owner Payout Ledger")
                payouts.forEach { p ->
                    out += PdfBlock.Row("${p.periodLabel} (${p.payoutStatus.label})", "Rep=${fmtUsd(p.reportedRevenueUsd)}, Rec=${fmtUsd(p.receivedAmountUsd)}")
                }
            }
        }

        if (type == ReportType.ADSTERRA_REVENUE || type == ReportType.MONTHLY_EARNINGS_COMBINED || type == ReportType.WEBSITE_ANALYTICS || type == ReportType.COMPLETE) {
            out += PdfBlock.Section("Adsterra Publisher API v3 (NeliPlay Website)")
            out += PdfBlock.Row("API Status", if (adsterra.apiConfigured) "CONNECTED (Real data)" else "NOT CONFIGURED (Add ADSTERRA_API_KEY)")
            out += PdfBlock.Row("Today (USD)", fmtUsd(if (adsterra.apiConfigured) adsterra.revenueTodayUsd else null))
            out += PdfBlock.Row("Last 7 Days (USD)", fmtUsd(if (adsterra.apiConfigured) adsterra.revenueLast7dUsd else null))
            out += PdfBlock.Row("Last 30 Days (USD)", fmtUsd(if (adsterra.apiConfigured) adsterra.revenueLast30dUsd else null))
            out += PdfBlock.Row("This Month (USD)", fmtUsd(if (adsterra.apiConfigured) adsterra.revenueThisMonthUsd else null), highlight = true)
            out += PdfBlock.Row("This Month (TZS Estimate)", fmtTzs(if (adsterra.apiConfigured) adsterra.revenueThisMonthUsd else null, exchangeRate))
            out += PdfBlock.Row("Impressions / Clicks", "${fmt(adsterra.totalImpressions)} / ${fmt(adsterra.totalClicks)}")
            out += PdfBlock.Row("Avg CPM / Avg CTR", "${fmtUsd(adsterra.avgCpmUsd, 3)} / ${adsterra.avgCtrPct?.let { String.format(Locale.US, "%.2f%%", it) } ?: "—"}")
            if (adsterra.domains.isNotEmpty()) {
                out += PdfBlock.Section("Adsterra Domains")
                adsterra.domains.forEach { d ->
                    out += PdfBlock.Row(d.title, "${fmtUsd(d.revenueUsd)} (${d.impressions ?: 0L} imps)")
                }
            }
            if (adsterra.byCountry.isNotEmpty()) {
                out += PdfBlock.Section("Top Adsterra Revenue Countries")
                adsterra.byCountry.take(10).forEach { c ->
                    out += PdfBlock.Row("${c.countryName} (${c.countryCode})", fmtUsd(c.revenueUsd))
                }
            }
        }

        if (type == ReportType.HARAKAPAY_EARNINGS || type == ReportType.MONTHLY_EARNINGS_COMBINED || type == ReportType.COMPLETE) {
            val hp = snapshot.harakaPay
            fun tzsExact(v: Double?): String =
                if (v == null) "UNAVAILABLE" else String.format(Locale.US, "TZS %,.0f", v)
            val totalBalTzs = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
                (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
            } else null
            val totalBalUsd = totalBalTzs?.let { it / exchangeRate.usdToTzsRate.coerceAtLeast(1.0) }

            out += PdfBlock.Section("HarakaPay Direct Payments (Tanzania • TZS Only)")
            out += PdfBlock.Row("API Status", if (hp.connected) "CONNECTED (Live)" else if (hp.apiConfigured) "ERROR" else "NOT CONFIGURED (Add HARAKAPAY_API_KEY)")
            out += PdfBlock.Row("Total Balance (Wallet + Float TZS)", tzsExact(totalBalTzs), highlight = true)
            out += PdfBlock.Row("Total Balance (USD Estimate)", totalBalUsd?.let { String.format(Locale.US, "$%,.2f", it) } ?: "UNAVAILABLE")
            out += PdfBlock.Row("Wallet Balance (Live)", tzsExact(hp.walletBalanceTzs))
            out += PdfBlock.Row("Float Balance (Live)", tzsExact(hp.floatBalanceTzs))
            out += PdfBlock.Row("Region", "Tanzania (TZ) — Completed transactions only")

            out += PdfBlock.Section("HarakaPay Completed Earnings by Time")
            out += PdfBlock.Row("Today", tzsExact(hp.todayTzs))
            out += PdfBlock.Row("Yesterday", tzsExact(hp.yesterdayTzs))
            out += PdfBlock.Row("This Week (7 Days)", tzsExact(hp.thisWeekTzs), highlight = true)
            out += PdfBlock.Row("Last 30 Days (1 Month)", tzsExact(hp.last30dTzs))
            out += PdfBlock.Row("This Month (MTD)", tzsExact(hp.thisMonthTzs), highlight = true)
            out += PdfBlock.Row("Last Month", tzsExact(hp.lastMonthTzs))
            out += PdfBlock.Row("This Year (1 Year)", tzsExact(hp.thisYearTzs))
            out += PdfBlock.Row("All Time (Gross Completed)", tzsExact(hp.allTimeTzs), highlight = true)
            out += PdfBlock.Row("All Time (Net After Fees)", tzsExact(hp.totalNetCompletedTzs))
            out += PdfBlock.Row("Total Fees", tzsExact(hp.totalFeesTzs))
            out += PdfBlock.Row("Completed Transaction Count", hp.completedCount.toString())
            out += PdfBlock.Row(
                "Total Completed Payers (Unique)",
                if (hp.uniqueCompletedPayers > 0) hp.uniqueCompletedPayers.toString() else "UNAVAILABLE (phone not returned by HarakaPay v1 /status)",
                highlight = true,
            )

            if (hp.completedTransactions.isNotEmpty()) {
                out += PdfBlock.Section("Completed Transactions Ledger (${hp.completedTransactions.size})")
                hp.completedTransactions.take(60).forEach { tx ->
                    val datePart = tx.completedAtIso.ifBlank { tx.createdAtIso }.replace("T", " ").take(16)
                        .ifBlank { "Completed" }
                    val label = "${tx.orderId} • $datePart${if (tx.phoneMasked.isNotBlank()) " • ${tx.phoneMasked}" else ""}"
                    val value = "${tzsExact(tx.amountTzs)} (Net ${tzsExact(tx.netAmountTzs)})"
                    out += PdfBlock.Row(label, value)
                }
            } else {
                out += PdfBlock.Row("Completed Transactions", "No verified completed transactions recorded yet.")
            }
        }

        return out
    }

    fun buildReportLines(
        type: ReportType,
        snapshot: DashboardSnapshot,
        exchangeRate: ExchangeRateConfig,
        payouts: List<PayoutRecordEntity>,
        countryFilter: String?,
        appPropertyId: String? = null,
    ): List<Pair<String, String>> =
        buildStructuredBlocks(type, snapshot, exchangeRate, payouts, countryFilter, appPropertyId).mapNotNull {
            if (it is PdfBlock.Row) it.label to it.value else null
        }

    fun exportCsv(
        context: Context,
        type: ReportType,
        snapshot: DashboardSnapshot,
        exchangeRate: ExchangeRateConfig,
        payouts: List<PayoutRecordEntity>,
        countryFilter: String?,
        appPropertyId: String? = null,
    ): Result<File> = runCatching {
        val fileName = "nelytics_${type.name.lowercase(Locale.US)}_${timestampSlug()}.csv"
        val file = File(exportsDir(context), fileName)
        val lines = buildReportLines(type, snapshot, exchangeRate, payouts, countryFilter, appPropertyId)
        val content = buildString {
            appendLine("Metric,Value")
            lines.forEach { (k, v) -> appendLine("${csvEscape(k)},${csvEscape(v)}") }
        }
        file.writeText(content)
        file
    }

    private fun loadLogoBitmap(context: Context): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.nelytics_green_n_icon_1797690972816)
    }.getOrNull()

    private fun loadNeliPlayLogoBitmap(context: Context): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.neliplay_logo_n)
    }.getOrNull()

    private fun loadNeliPlayWatermarkBitmap(context: Context): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.neliplay_wordmark_watermark)
    }.getOrNull()

    fun exportPdf(
        context: Context,
        type: ReportType,
        snapshot: DashboardSnapshot,
        exchangeRate: ExchangeRateConfig,
        payouts: List<PayoutRecordEntity>,
        countryFilter: String?,
        appPropertyId: String? = null,
    ): Result<File> = runCatching {
        val fileName = "nelytics_${type.name.lowercase(Locale.US)}_${timestampSlug()}.pdf"
        val file = File(exportsDir(context), fileName)
        val blocks = buildStructuredBlocks(type, snapshot, exchangeRate, payouts, countryFilter, appPropertyId)
        val kpis = buildKpis(type, snapshot, exchangeRate, appPropertyId)
        val logoBitmap = loadLogoBitmap(context)
        val neliPlayLogoBitmap = loadNeliPlayLogoBitmap(context)
        val neliPlayBitmap = loadNeliPlayWatermarkBitmap(context)

        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentW = pageWidth - margin * 2

        // Pre-paginate blocks keeping clear space above the bottom NeliPlay watermark + footer
        val pagesBlocks = mutableListOf<List<PdfBlock>>()
        var currentList = mutableListOf<PdfBlock>()
        var simY = 208f // Page 1 starts lower (dual-logo hero header + KPI strip)
        blocks.forEach { blk ->
            val h = if (blk is PdfBlock.Section) 32f else 22f
            if (simY + h > pageHeight - 168f && currentList.isNotEmpty()) {
                pagesBlocks += currentList
                currentList = mutableListOf()
                simY = 90f
            }
            currentList += blk
            simY += h
        }
        if (currentList.isNotEmpty() || pagesBlocks.isEmpty()) pagesBlocks += currentList
        val totalPages = pagesBlocks.size

        // Paints
        val whiteBg = Paint().apply { color = Color.WHITE }
        val headerDark = Paint().apply { color = Color.parseColor("#0D1510") }
        val emeraldPaint = Paint().apply { color = Color.parseColor("#00C853"); isAntiAlias = true }
        val emeraldBrightPaint = Paint().apply { color = Color.parseColor("#1ED760"); isAntiAlias = true }
        val kpiBgPaint = Paint().apply { color = Color.parseColor("#F3FAF5"); isAntiAlias = true }
        val kpiBorderPaint = Paint().apply {
            color = Color.parseColor("#CBE8D5")
            style = Paint.Style.STROKE
            strokeWidth = 1f
            isAntiAlias = true
        }
        val rowStripePaint = Paint().apply { color = Color.parseColor("#F6FBF7") }
        val rowHighlightPaint = Paint().apply { color = Color.parseColor("#E5F8EC") }
        val linePaint = Paint().apply { color = Color.parseColor("#DFE9E2"); strokeWidth = 0.7f }
        val watermarkPaint = Paint().apply { alpha = 22; isFilterBitmap = true; isAntiAlias = true }
        val watermarkTextPaint = Paint().apply {
            color = Color.parseColor("#00A84B")
            alpha = 20
            textSize = 54f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val vectorNStroke = Paint().apply {
            color = Color.parseColor("#00C853")
            alpha = 26
            style = Paint.Style.STROKE
            strokeWidth = 28f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.parseColor("#B5C9BC")
            textSize = 10f
            isAntiAlias = true
        }
        val sectionTextPaint = Paint().apply {
            color = Color.parseColor("#0B3D1F")
            textSize = 11.5f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val rowKeyPaint = Paint().apply {
            color = Color.parseColor("#2A352F")
            textSize = 9.5f
            isAntiAlias = true
        }
        val rowValPaint = Paint().apply {
            color = Color.parseColor("#0C6B32")
            textSize = 9.5f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val kpiLabelPaint = Paint().apply {
            color = Color.parseColor("#4B6355")
            textSize = 8f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val kpiValPaint = Paint().apply {
            color = Color.parseColor("#0D1510")
            textSize = 16f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val kpiSubPaint = Paint().apply {
            color = Color.parseColor("#008C3A")
            textSize = 8.2f
            isAntiAlias = true
        }
        val footerPaint = Paint().apply {
            color = Color.parseColor("#6B7F72")
            textSize = 8.5f
            isAntiAlias = true
        }

        val generatedDate = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(Date())
        val pdf = PdfDocument()

        pagesBlocks.forEachIndexed { pageIdx, pageItems ->
            val pageNum = pageIdx + 1
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas

            // 1) Crisp white paper background
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), whiteBg)

            // 2) Translucent centered Nelytics logo watermark on EVERY page
            if (logoBitmap != null) {
                val wmSize = 230f
                val left = (pageWidth - wmSize) / 2f
                val top = (pageHeight - wmSize) / 2f - 45f
                canvas.save()
                canvas.rotate(-18f, pageWidth / 2f, pageHeight / 2f - 40f)
                canvas.drawBitmap(logoBitmap, null, RectF(left, top, left + wmSize, top + wmSize), watermarkPaint)
                canvas.drawText("NELYTICS", pageWidth / 2f, top + wmSize + 40f, watermarkTextPaint)
                canvas.restore()
            } else {
                canvas.save()
                canvas.rotate(-18f, pageWidth / 2f, pageHeight / 2f - 40f)
                val cx = pageWidth / 2f
                val cy = pageHeight / 2f - 40f
                val path = Path().apply {
                    moveTo(cx - 75f, cy + 80f)
                    lineTo(cx - 75f, cy - 80f)
                    lineTo(cx + 75f, cy + 80f)
                    lineTo(cx + 75f, cy - 80f)
                }
                canvas.drawPath(path, vectorNStroke)
                canvas.drawText("NELYTICS", cx, cy + 135f, watermarkTextPaint)
                canvas.restore()
            }

            // 2b) Large, clearly visible NeliPlay wordmark watermark positioned cleanly at the bottom above footer
            if (neliPlayBitmap != null && neliPlayBitmap.width > 0 && neliPlayBitmap.height > 0) {
                val maxW = 340f
                val maxH = 108f
                val ratio = minOf(maxW / neliPlayBitmap.width.toFloat(), maxH / neliPlayBitmap.height.toFloat())
                val drawW = neliPlayBitmap.width * ratio
                val drawH = neliPlayBitmap.height * ratio
                val left = (pageWidth - drawW) / 2f
                val bottomY = pageHeight - 50f
                val topY = bottomY - drawH
                val neliPlayWmPaint = Paint().apply {
                    alpha = 148 // ~58% opacity — large, sharp, clearly visible yet softly watermarked
                    isFilterBitmap = true
                    isAntiAlias = true
                }
                canvas.drawBitmap(neliPlayBitmap, null, RectF(left, topY, left + drawW, bottomY), neliPlayWmPaint)
            }

            // 3) Unified Dual-Logo Header Band (Left: NeliPlay N Logo | Center: Title | Right: Nelytics Logo)
            val bitmapPaint = Paint().apply { isFilterBitmap = true; isAntiAlias = true }
            val centerX = pageWidth / 2f
            var y: Float
            if (pageNum == 1) {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 104f, headerDark)
                canvas.drawRect(0f, 104f, pageWidth.toFloat(), 109f, emeraldBrightPaint)

                val logoSize = 52f
                val logoTop = 26f
                // Left: NeliPlay App N-shape Logo
                val leftRect = RectF(margin, logoTop, margin + logoSize, logoTop + logoSize)
                canvas.drawRoundRect(leftRect, 12f, 12f, whiteBg)
                if (neliPlayLogoBitmap != null) {
                    canvas.save()
                    val leftClip = Path().apply { addRoundRect(leftRect, 12f, 12f, Path.Direction.CW) }
                    canvas.clipPath(leftClip)
                    canvas.drawBitmap(neliPlayLogoBitmap, null, leftRect, bitmapPaint)
                    canvas.restore()
                } else {
                    canvas.drawText("N", margin + 17f, logoTop + 36f, Paint().apply { color = Color.parseColor("#0D1510"); textSize = 26f; isFakeBoldText = true; isAntiAlias = true })
                }

                // Right: Nelytics App Logo
                val rightLeft = pageWidth - margin - logoSize
                val rightRect = RectF(rightLeft, logoTop, rightLeft + logoSize, logoTop + logoSize)
                if (logoBitmap != null) {
                    canvas.save()
                    val rightClip = Path().apply { addRoundRect(rightRect, 12f, 12f, Path.Direction.CW) }
                    canvas.clipPath(rightClip)
                    canvas.drawBitmap(logoBitmap, null, rightRect, bitmapPaint)
                    canvas.restore()
                } else {
                    canvas.drawRoundRect(rightRect, 12f, 12f, emeraldPaint)
                    canvas.drawText("N", rightLeft + 17f, logoTop + 36f, Paint().apply { color = Color.BLACK; textSize = 26f; isFakeBoldText = true; isAntiAlias = true })
                }

                // Centered simple, understandable title between both logos
                val maxTitleW = contentW - logoSize * 2f - 28f
                val centeredTitlePaint = Paint(titlePaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 18f
                }
                while (centeredTitlePaint.measureText(type.label) > maxTitleW && centeredTitlePaint.textSize > 11.5f) {
                    centeredTitlePaint.textSize -= 0.5f
                }
                val centeredSubPaint = Paint(subHeaderPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 9.5f
                }
                val centeredTagPaint = Paint(subHeaderPaint).apply {
                    textAlign = Paint.Align.CENTER
                    color = Color.parseColor("#1ED760")
                    textSize = 8.6f
                }
                canvas.drawText(type.label, centerX, 46f, centeredTitlePaint)
                canvas.drawText(
                    "NeliPlay Data  •  ${fmtRange(snapshot)}",
                    centerX,
                    65f,
                    centeredSubPaint,
                )
                canvas.drawText(
                    "Nelytics Analytics  •  $generatedDate",
                    centerX,
                    81f,
                    centeredTagPaint,
                )

                // KPI Summary Cards Row (3-up)
                val gap = 10f
                val cardW = (contentW - gap * 2) / 3f
                val cardTop = 124f
                val cardBottom = 184f
                kpis.take(3).forEachIndexed { i, kpi ->
                    val x0 = margin + i * (cardW + gap)
                    val rect = RectF(x0, cardTop, x0 + cardW, cardBottom)
                    canvas.drawRoundRect(rect, 8f, 8f, kpiBgPaint)
                    canvas.drawRoundRect(rect, 8f, 8f, kpiBorderPaint)
                    canvas.drawRect(x0 + 12f, cardTop, x0 + cardW - 12f, cardTop + 3f, emeraldPaint)
                    canvas.drawText(kpi.label, x0 + 12f, cardTop + 18f, kpiLabelPaint)
                    val displayVal = kpi.value.take(18)
                    val dynamicValPaint = Paint(kpiValPaint).apply {
                        textSize = when {
                            displayVal.length >= 14 -> 12.2f
                            displayVal.length >= 12 -> 13.6f
                            else -> 16f
                        }
                    }
                    canvas.drawText(displayVal, x0 + 12f, cardTop + 39f, dynamicValPaint)
                    canvas.drawText(kpi.sub.take(28), x0 + 12f, cardTop + 53f, kpiSubPaint)
                }
                y = 208f
            } else {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 58f, headerDark)
                canvas.drawRect(0f, 58f, pageWidth.toFloat(), 62f, emeraldBrightPaint)

                val smSize = 30f
                val smTop = 14f
                val smLeftRect = RectF(margin, smTop, margin + smSize, smTop + smSize)
                canvas.drawRoundRect(smLeftRect, 7f, 7f, whiteBg)
                if (neliPlayLogoBitmap != null) {
                    canvas.save()
                    val leftClip = Path().apply { addRoundRect(smLeftRect, 7f, 7f, Path.Direction.CW) }
                    canvas.clipPath(leftClip)
                    canvas.drawBitmap(neliPlayLogoBitmap, null, smLeftRect, bitmapPaint)
                    canvas.restore()
                }
                val smRightLeft = pageWidth - margin - smSize
                val smRightRect = RectF(smRightLeft, smTop, smRightLeft + smSize, smTop + smSize)
                if (logoBitmap != null) {
                    canvas.save()
                    val rightClip = Path().apply { addRoundRect(smRightRect, 7f, 7f, Path.Direction.CW) }
                    canvas.clipPath(rightClip)
                    canvas.drawBitmap(logoBitmap, null, smRightRect, bitmapPaint)
                    canvas.restore()
                }

                val smTitlePaint = Paint(titlePaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 13f
                }
                val smSubPaint = Paint(subHeaderPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 8.2f
                }
                canvas.drawText(type.label, centerX, 29f, smTitlePaint)
                canvas.drawText("NeliPlay Data  •  ${fmtRange(snapshot)}", centerX, 43f, smSubPaint)
                y = 90f
            }

            // 4) Table Content
            var rowIdx = 0
            pageItems.forEach { blk ->
                when (blk) {
                    is PdfBlock.Section -> {
                        y += 6f
                        canvas.drawRect(margin, y - 12f, margin + 4f, y + 3f, emeraldPaint)
                        canvas.drawText(blk.title.uppercase(Locale.US), margin + 11f, y - 1f, sectionTextPaint)
                        canvas.drawLine(margin, y + 6f, pageWidth - margin, y + 6f, linePaint)
                        y += 22f
                        rowIdx = 0
                    }
                    is PdfBlock.Row -> {
                        val rowTop = y - 13f
                        val rowBottom = y + 7f
                        when {
                            blk.highlight -> canvas.drawRect(margin, rowTop, pageWidth - margin, rowBottom, rowHighlightPaint)
                            rowIdx % 2 == 1 -> canvas.drawRect(margin, rowTop, pageWidth - margin, rowBottom, rowStripePaint)
                        }
                        val k = if (blk.label.length > 46) blk.label.take(44) + "…" else blk.label
                        val v = if (blk.value.length > 36) blk.value.take(34) + "…" else blk.value
                        canvas.drawText(k, margin + 8f, y, rowKeyPaint)
                        canvas.drawText(v, pageWidth - margin - 8f, y, rowValPaint)
                        canvas.drawLine(margin, rowBottom, pageWidth - margin, rowBottom, linePaint)
                        y += 22f
                        rowIdx++
                    }
                }
            }

            // 5) Footer (NeliPlay bottom watermark is drawn underneath content in step 2b)
            canvas.drawLine(margin, pageHeight - 38f, pageWidth - margin, pageHeight - 38f, linePaint)
            canvas.drawText(
                "Nelytics Private Report  •  NeliPlay (${UnityConfig.NELIPLAY_PACKAGE})  •  Generated $generatedDate",
                margin,
                pageHeight - 22f,
                footerPaint,
            )
            canvas.drawText(
                "Page $pageNum of $totalPages",
                pageWidth - margin,
                pageHeight - 22f,
                Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT; isFakeBoldText = true },
            )

            pdf.finishPage(page)
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Nelytics Report: ${file.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Nelytics Report"))
    }

    private fun sumNullable(vararg values: Double?): Double? {
        val present = values.filterNotNull()
        return if (present.isEmpty()) null else present.sum()
    }
}
