package com.example.data.local

import android.content.Context
import com.example.data.model.AdsterraDomainStat
import com.example.data.model.AdsterraMonetizationSummary
import com.example.data.model.AdsterraPlacementStat
import com.example.data.model.AppVersionMetric
import com.example.data.model.CityMetric
import com.example.data.model.ContentPerformanceItem
import com.example.data.model.CountryMetric
import com.example.data.model.DashboardSnapshot
import com.example.data.model.DateRangeFilter
import com.example.data.model.DeviceMetric
import com.example.data.model.GitHubApkAsset
import com.example.data.model.GitHubReleaseItem
import com.example.data.model.GitHubReleasesSummary
import com.example.data.model.LiveActivityEvent
import com.example.data.model.OverviewMetrics
import com.example.data.model.RealtimeCountryActive
import com.example.data.model.RetentionMetrics
import com.example.data.model.TimeSeriesPoint
import com.example.data.model.UnityMonetizationSummary
import com.example.data.model.UnityPlacementStat
import com.example.data.model.UserAnalytics
import com.example.data.model.VisitorPeriodSummary
import com.example.data.model.WebsiteAnalyticsSummary
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists the latest real, successfully fetched DashboardSnapshot on-device
 * so screens keep displaying real last-known data immediately on restart or
 * while GA4 / API rate limits (HTTP 429) cool down.
 */
class SnapshotCacheStore(context: Context) {

    private val cacheFile = File(context.applicationContext.filesDir, "nelytics_last_good_snapshot.json")

    fun save(snapshot: DashboardSnapshot) {
        if (!snapshot.isBackendReachable) return
        runCatching {
            val root = JSONObject()
                .put("range", snapshot.range.name)
                .put("customStart", snapshot.customStartDateIso ?: JSONObject.NULL)
                .put("customEnd", snapshot.customEndDateIso ?: JSONObject.NULL)
                .put("lastUpdatedEpochMs", snapshot.lastUpdatedEpochMs ?: System.currentTimeMillis())
                .put("overview", encodeOverview(snapshot.overview))
                .put("users", encodeUsers(snapshot.users))
                .put("countries", encodeCountries(snapshot.countries))
                .put("devices", encodeDevices(snapshot.devices))
                .put("appVersions", encodeVersions(snapshot.appVersions))
                .put("liveEvents", encodeLiveEvents(snapshot.liveEvents))
                .put("realtimeCountries", encodeRtCountries(snapshot.realtimeCountries))
                .put("realtimeMinutesSeries", encodePoints(snapshot.realtimeMinutesSeries))
                .put("visitorPeriods", encodeVisitorPeriods(snapshot.visitorPeriods))
                .put("content", encodeContent(snapshot.content))
                .put("retention", encodeRetention(snapshot.retention))
                .put("unity", encodeUnity(snapshot.unity))
                .put("adsterra", encodeAdsterra(snapshot.adsterra))
                .put("gitHubReleases", encodeGitHubReleases(snapshot.gitHubReleases))
                .put("website", encodeWebsite(snapshot.website))

            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(root.toString())
            if (cacheFile.exists()) cacheFile.delete()
            tmp.renameTo(cacheFile)
        }
    }

    fun load(): DashboardSnapshot? = runCatching {
        if (!cacheFile.exists()) return null
        val root = JSONObject(cacheFile.readText())
        val rangeName = root.optString("range", DateRangeFilter.LAST_30D.name)
        val range = runCatching { DateRangeFilter.valueOf(rangeName) }.getOrDefault(DateRangeFilter.LAST_30D)
        val updated = root.optLongOrNull("lastUpdatedEpochMs")
        DashboardSnapshot(
            range = range,
            customStartDateIso = root.optStringOrNull("customStart"),
            customEndDateIso = root.optStringOrNull("customEnd"),
            overview = root.optJSONObject("overview")?.let(::decodeOverview) ?: OverviewMetrics(),
            users = root.optJSONObject("users")?.let(::decodeUsers) ?: UserAnalytics(),
            countries = root.optJSONArray("countries")?.let(::decodeCountries)
                ?.ifEmpty { DashboardSnapshot.defaultPriorityCountries() }
                ?: DashboardSnapshot.defaultPriorityCountries(),
            devices = root.optJSONArray("devices")?.let(::decodeDevices).orEmpty(),
            appVersions = root.optJSONArray("appVersions")?.let(::decodeVersions).orEmpty(),
            liveEvents = root.optJSONArray("liveEvents")?.let(::decodeLiveEvents).orEmpty(),
            realtimeCountries = root.optJSONArray("realtimeCountries")?.let(::decodeRtCountries).orEmpty(),
            realtimeMinutesSeries = root.optJSONArray("realtimeMinutesSeries")?.let(::decodePoints).orEmpty(),
            visitorPeriods = root.optJSONObject("visitorPeriods")?.let(::decodeVisitorPeriods) ?: VisitorPeriodSummary(),
            content = root.optJSONArray("content")?.let(::decodeContent).orEmpty(),
            retention = root.optJSONObject("retention")?.let(::decodeRetention) ?: RetentionMetrics(),
            unity = root.optJSONObject("unity")?.let(::decodeUnity) ?: UnityMonetizationSummary(),
            adsterra = root.optJSONObject("adsterra")?.let(::decodeAdsterra) ?: AdsterraMonetizationSummary(),
            gitHubReleases = root.optJSONObject("gitHubReleases")?.let(::decodeGitHubReleases) ?: GitHubReleasesSummary(),
            website = root.optJSONObject("website")?.let(::decodeWebsite) ?: WebsiteAnalyticsSummary(),
            isBackendReachable = true,
            lastUpdatedEpochMs = updated,
        )
    }.getOrNull()

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { !it.isNaN() && !it.isInfinite() } else null

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun encodePoints(list: List<TimeSeriesPoint>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("l", it.label)
                    .put("v", it.value)
                    .put("s", it.secondaryValue ?: JSONObject.NULL),
            )
        }
    }

    private fun decodePoints(arr: JSONArray): List<TimeSeriesPoint> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        TimeSeriesPoint(o.optString("l"), o.optDouble("v", 0.0), o.optDoubleOrNull("s"))
    }

    private fun encodeOverview(o: OverviewMetrics): JSONObject = JSONObject()
        .put("totalUsers", o.totalUsers ?: JSONObject.NULL)
        .put("totalRegisteredUsers", o.totalRegisteredUsers ?: JSONObject.NULL)
        .put("uniqueLoginUsers", o.uniqueLoginUsers ?: JSONObject.NULL)
        .put("dau", o.dau ?: JSONObject.NULL)
        .put("wau", o.wau ?: JSONObject.NULL)
        .put("mau", o.mau ?: JSONObject.NULL)
        .put("currentlyActiveUsers", o.currentlyActiveUsers ?: JSONObject.NULL)
        .put("totalSessions", o.totalSessions ?: JSONObject.NULL)
        .put("newSignups", o.newSignups ?: JSONObject.NULL)
        .put("totalContentViews", o.totalContentViews ?: JSONObject.NULL)
        .put("unityRevenueUsd", o.unityRevenueUsd ?: JSONObject.NULL)
        .put("userActivitySeries", encodePoints(o.userActivitySeries))
        .put("revenueSeries", encodePoints(o.revenueSeries))

    private fun decodeOverview(o: JSONObject): OverviewMetrics = OverviewMetrics(
        totalUsers = o.optLongOrNull("totalUsers"),
        totalRegisteredUsers = o.optLongOrNull("totalRegisteredUsers"),
        uniqueLoginUsers = o.optLongOrNull("uniqueLoginUsers"),
        dau = o.optLongOrNull("dau"),
        wau = o.optLongOrNull("wau"),
        mau = o.optLongOrNull("mau"),
        currentlyActiveUsers = o.optLongOrNull("currentlyActiveUsers"),
        totalSessions = o.optLongOrNull("totalSessions"),
        newSignups = o.optLongOrNull("newSignups"),
        totalContentViews = o.optLongOrNull("totalContentViews"),
        unityRevenueUsd = o.optDoubleOrNull("unityRevenueUsd"),
        userActivitySeries = o.optJSONArray("userActivitySeries")?.let(::decodePoints).orEmpty(),
        revenueSeries = o.optJSONArray("revenueSeries")?.let(::decodePoints).orEmpty(),
    )

    private fun encodeUsers(u: UserAnalytics): JSONObject = JSONObject()
        .put("totalRegisteredAccounts", u.totalRegisteredAccounts ?: JSONObject.NULL)
        .put("totalSignups", u.totalSignups ?: JSONObject.NULL)
        .put("newRegistrationsToday", u.newRegistrationsToday ?: JSONObject.NULL)
        .put("newRegistrationsWeek", u.newRegistrationsWeek ?: JSONObject.NULL)
        .put("newRegistrationsMonth", u.newRegistrationsMonth ?: JSONObject.NULL)
        .put("returningUsers", u.returningUsers ?: JSONObject.NULL)
        .put("lastSuccessfulLoginIso", u.lastSuccessfulLoginIso ?: JSONObject.NULL)
        .put("dau", u.dau ?: JSONObject.NULL)
        .put("wau", u.wau ?: JSONObject.NULL)
        .put("mau", u.mau ?: JSONObject.NULL)
        .put("currentlyActiveUsers", u.currentlyActiveUsers ?: JSONObject.NULL)
        .put("newActiveUsers", u.newActiveUsers ?: JSONObject.NULL)
        .put("registrationSeries", encodePoints(u.registrationSeries))

    private fun decodeUsers(u: JSONObject): UserAnalytics = UserAnalytics(
        totalRegisteredAccounts = u.optLongOrNull("totalRegisteredAccounts"),
        totalSignups = u.optLongOrNull("totalSignups"),
        newRegistrationsToday = u.optLongOrNull("newRegistrationsToday"),
        newRegistrationsWeek = u.optLongOrNull("newRegistrationsWeek"),
        newRegistrationsMonth = u.optLongOrNull("newRegistrationsMonth"),
        returningUsers = u.optLongOrNull("returningUsers"),
        lastSuccessfulLoginIso = u.optStringOrNull("lastSuccessfulLoginIso"),
        dau = u.optLongOrNull("dau"),
        wau = u.optLongOrNull("wau"),
        mau = u.optLongOrNull("mau"),
        currentlyActiveUsers = u.optLongOrNull("currentlyActiveUsers"),
        newActiveUsers = u.optLongOrNull("newActiveUsers"),
        registrationSeries = u.optJSONArray("registrationSeries")?.let(::decodePoints).orEmpty(),
    )

    private fun encodeCountries(list: List<CountryMetric>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("cc", it.countryCode)
                    .put("cn", it.countryName)
                    .put("rg", it.regionGroup)
                    .put("tu", it.totalUsers ?: JSONObject.NULL)
                    .put("au", it.activeUsers ?: JSONObject.NULL)
                    .put("nr", it.newRegistrations ?: JSONObject.NULL)
                    .put("rv", it.revenueUsd ?: JSONObject.NULL)
                    .put("sh", it.sharePct ?: JSONObject.NULL),
            )
        }
    }

    private fun decodeCountries(arr: JSONArray): List<CountryMetric> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        CountryMetric(
            countryCode = o.optString("cc"),
            countryName = o.optString("cn"),
            regionGroup = o.optString("rg"),
            totalUsers = o.optLongOrNull("tu"),
            activeUsers = o.optLongOrNull("au"),
            newRegistrations = o.optLongOrNull("nr"),
            revenueUsd = o.optDoubleOrNull("rv"),
            sharePct = o.optDoubleOrNull("sh"),
        )
    }

    private fun encodeDevices(list: List<DeviceMetric>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("l", it.label)
                    .put("c", it.category)
                    .put("u", it.userCount ?: JSONObject.NULL)
                    .put("s", it.sharePct ?: JSONObject.NULL),
            )
        }
    }

    private fun decodeDevices(arr: JSONArray): List<DeviceMetric> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        DeviceMetric(o.optString("l"), o.optString("c"), o.optLongOrNull("u"), o.optDoubleOrNull("s"))
    }

    private fun encodeVersions(list: List<AppVersionMetric>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("v", it.versionName)
                    .put("u", it.userCount ?: JSONObject.NULL)
                    .put("s", it.sharePct ?: JSONObject.NULL)
                    .put("o", it.outdated),
            )
        }
    }

    private fun decodeVersions(arr: JSONArray): List<AppVersionMetric> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        AppVersionMetric(
            versionName = o.optString("v"),
            userCount = o.optLongOrNull("u"),
            sharePct = o.optDoubleOrNull("s"),
            outdated = o.optBoolean("o", false),
        )
    }

    private fun encodeLiveEvents(list: List<LiveActivityEvent>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("id", it.id)
                    .put("cat", it.category)
                    .put("t", it.title)
                    .put("d", it.detail)
                    .put("cc", it.countryCode ?: JSONObject.NULL)
                    .put("ts", it.timestampIso)
                    .put("p", it.platform)
                    .put("cnt", it.activeUsersCount),
            )
        }
    }

    private fun decodeLiveEvents(arr: JSONArray): List<LiveActivityEvent> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        LiveActivityEvent(
            id = o.optString("id"),
            category = o.optString("cat"),
            title = o.optString("t"),
            detail = o.optString("d"),
            countryCode = o.optStringOrNull("cc"),
            timestampIso = o.optString("ts"),
            platform = o.optString("p", "APP"),
            activeUsersCount = o.optLong("cnt", 0L),
        )
    }

    private fun encodeRtCountries(list: List<RealtimeCountryActive>): JSONArray = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("cc", it.countryCode).put("cn", it.countryName).put("a", it.activeUsers))
        }
    }

    private fun decodeRtCountries(arr: JSONArray): List<RealtimeCountryActive> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RealtimeCountryActive(o.optString("cc"), o.optString("cn"), o.optLong("a", 0L))
    }

    private fun encodeVisitorPeriods(v: VisitorPeriodSummary): JSONObject = JSONObject()
        .put("t", v.todayUsers ?: JSONObject.NULL)
        .put("y", v.yesterdayUsers ?: JSONObject.NULL)
        .put("w", v.last7dUsers ?: JSONObject.NULL)
        .put("m", v.last30dUsers ?: JSONObject.NULL)
        .put("yr", v.thisYearUsers ?: JSONObject.NULL)
        .put("ts", v.updatedAtEpochMs ?: JSONObject.NULL)

    private fun decodeVisitorPeriods(o: JSONObject): VisitorPeriodSummary = VisitorPeriodSummary(
        todayUsers = o.optLongOrNull("t"),
        yesterdayUsers = o.optLongOrNull("y"),
        last7dUsers = o.optLongOrNull("w"),
        last30dUsers = o.optLongOrNull("m"),
        thisYearUsers = o.optLongOrNull("yr"),
        updatedAtEpochMs = o.optLongOrNull("ts"),
    )

    private fun encodeContent(list: List<ContentPerformanceItem>): JSONArray = JSONArray().apply {
        list.forEach {
            put(
                JSONObject()
                    .put("id", it.contentId)
                    .put("t", it.title)
                    .put("ty", it.contentType)
                    .put("op", it.opens ?: JSONObject.NULL)
                    .put("pl", it.plays ?: JSONObject.NULL),
            )
        }
    }

    private fun decodeContent(arr: JSONArray): List<ContentPerformanceItem> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ContentPerformanceItem(
            contentId = o.optString("id"),
            title = o.optString("t"),
            contentType = o.optString("ty"),
            opens = o.optLongOrNull("op"),
            plays = o.optLongOrNull("pl"),
        )
    }

    private fun encodeCities(list: List<CityMetric>): JSONArray = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("city", it.city).put("cc", it.countryCode).put("a", it.activeUsers))
        }
    }

    private fun decodeCities(arr: JSONArray): List<CityMetric> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        CityMetric(o.optString("city"), o.optString("cc"), o.optLong("a", 0L))
    }

    private fun encodeRetention(r: RetentionMetrics): JSONObject = JSONObject()
        .put("dau", r.dau ?: JSONObject.NULL)
        .put("wau", r.wau ?: JSONObject.NULL)
        .put("mau", r.mau ?: JSONObject.NULL)
        .put("stickinessRatioPct", r.stickinessRatioPct ?: JSONObject.NULL)
        .put("avgSessionsPerUser", r.avgSessionsPerUser ?: JSONObject.NULL)
        .put("avgSessionDurationSec", r.avgSessionDurationSec ?: JSONObject.NULL)
        .put("newUsers", r.newUsers ?: JSONObject.NULL)
        .put("trendSeries", encodePoints(r.trendSeries))

    private fun decodeRetention(r: JSONObject): RetentionMetrics = RetentionMetrics(
        dau = r.optLongOrNull("dau"),
        wau = r.optLongOrNull("wau"),
        mau = r.optLongOrNull("mau"),
        stickinessRatioPct = r.optDoubleOrNull("stickinessRatioPct"),
        avgSessionsPerUser = r.optDoubleOrNull("avgSessionsPerUser"),
        avgSessionDurationSec = r.optLongOrNull("avgSessionDurationSec"),
        newUsers = r.optLongOrNull("newUsers"),
        trendSeries = r.optJSONArray("trendSeries")?.let(::decodePoints).orEmpty(),
    )

    private fun encodeUnity(u: UnityMonetizationSummary): JSONObject = JSONObject()
        .put("revenueTodayUsd", u.revenueTodayUsd ?: JSONObject.NULL)
        .put("revenueYesterdayUsd", u.revenueYesterdayUsd ?: JSONObject.NULL)
        .put("revenueLast7dUsd", u.revenueLast7dUsd ?: JSONObject.NULL)
        .put("revenueLast30dUsd", u.revenueLast30dUsd ?: JSONObject.NULL)
        .put("revenueThisMonthUsd", u.revenueThisMonthUsd ?: JSONObject.NULL)
        .put("revenueLastMonthUsd", u.revenueLastMonthUsd ?: JSONObject.NULL)
        .put("revenueThisYearUsd", u.revenueThisYearUsd ?: JSONObject.NULL)
        .put("revenueAllTimeUsd", u.revenueAllTimeUsd ?: JSONObject.NULL)
        .put("totalRequests", u.totalRequests ?: JSONObject.NULL)
        .put("totalStarts", u.totalStarts ?: JSONObject.NULL)
        .put("totalImpressions", u.totalImpressions ?: JSONObject.NULL)
        .put("observedEcpmUsd", u.observedEcpmUsd ?: JSONObject.NULL)
        .put("fillRatePct", u.fillRatePct ?: JSONObject.NULL)
        .put("arpuUsd", u.arpuUsd ?: JSONObject.NULL)
        .put("forecastMonthUsd", u.forecastMonthUsd ?: JSONObject.NULL)
        .put("apiConfigured", u.apiConfigured)
        .put("dailyRevenueSeries", encodePoints(u.dailyRevenueSeries))
        .put("byCountry", encodeCountries(u.byCountry))
        .put(
            "placements",
            JSONArray().apply {
                u.placements.forEach {
                    put(
                        JSONObject()
                            .put("id", it.placementId)
                            .put("f", it.format)
                            .put("r", it.requests ?: JSONObject.NULL)
                            .put("s", it.starts ?: JSONObject.NULL)
                            .put("i", it.impressions ?: JSONObject.NULL)
                            .put("rev", it.revenueUsd ?: JSONObject.NULL)
                            .put("ecpm", it.ecpmUsd ?: JSONObject.NULL)
                            .put("fill", it.fillRatePct ?: JSONObject.NULL),
                    )
                }
            },
        )

    private fun decodeUnity(u: JSONObject): UnityMonetizationSummary {
        val placementsArr = u.optJSONArray("placements")
        val placements = if (placementsArr != null && placementsArr.length() > 0) {
            (0 until placementsArr.length()).map { i ->
                val o = placementsArr.getJSONObject(i)
                UnityPlacementStat(
                    placementId = o.optString("id"),
                    format = o.optString("f"),
                    requests = o.optLongOrNull("r"),
                    starts = o.optLongOrNull("s"),
                    impressions = o.optLongOrNull("i"),
                    revenueUsd = o.optDoubleOrNull("rev"),
                    ecpmUsd = o.optDoubleOrNull("ecpm"),
                    fillRatePct = o.optDoubleOrNull("fill"),
                )
            }
        } else {
            UnityMonetizationSummary.defaultPlacements()
        }
        return UnityMonetizationSummary(
            revenueTodayUsd = u.optDoubleOrNull("revenueTodayUsd"),
            revenueYesterdayUsd = u.optDoubleOrNull("revenueYesterdayUsd"),
            revenueLast7dUsd = u.optDoubleOrNull("revenueLast7dUsd"),
            revenueLast30dUsd = u.optDoubleOrNull("revenueLast30dUsd"),
            revenueThisMonthUsd = u.optDoubleOrNull("revenueThisMonthUsd"),
            revenueLastMonthUsd = u.optDoubleOrNull("revenueLastMonthUsd"),
            revenueThisYearUsd = u.optDoubleOrNull("revenueThisYearUsd"),
            revenueAllTimeUsd = u.optDoubleOrNull("revenueAllTimeUsd"),
            totalRequests = u.optLongOrNull("totalRequests"),
            totalStarts = u.optLongOrNull("totalStarts"),
            totalImpressions = u.optLongOrNull("totalImpressions"),
            observedEcpmUsd = u.optDoubleOrNull("observedEcpmUsd"),
            fillRatePct = u.optDoubleOrNull("fillRatePct"),
            arpuUsd = u.optDoubleOrNull("arpuUsd"),
            forecastMonthUsd = u.optDoubleOrNull("forecastMonthUsd"),
            apiConfigured = u.optBoolean("apiConfigured", false),
            placements = placements,
            dailyRevenueSeries = u.optJSONArray("dailyRevenueSeries")?.let(::decodePoints).orEmpty(),
            byCountry = u.optJSONArray("byCountry")?.let(::decodeCountries).orEmpty(),
        )
    }

    private fun encodeAdsterra(a: AdsterraMonetizationSummary): JSONObject = JSONObject()
        .put("apiConfigured", a.apiConfigured)
        .put("selectedPeriodRevenueUsd", a.selectedPeriodRevenueUsd ?: JSONObject.NULL)
        .put("revenueTodayUsd", a.revenueTodayUsd ?: JSONObject.NULL)
        .put("revenueYesterdayUsd", a.revenueYesterdayUsd ?: JSONObject.NULL)
        .put("revenueLast7dUsd", a.revenueLast7dUsd ?: JSONObject.NULL)
        .put("revenueLast30dUsd", a.revenueLast30dUsd ?: JSONObject.NULL)
        .put("revenueThisMonthUsd", a.revenueThisMonthUsd ?: JSONObject.NULL)
        .put("revenueLastMonthUsd", a.revenueLastMonthUsd ?: JSONObject.NULL)
        .put("revenueThisYearUsd", a.revenueThisYearUsd ?: JSONObject.NULL)
        .put("revenueAllTimeUsd", a.revenueAllTimeUsd ?: JSONObject.NULL)
        .put("totalImpressions", a.totalImpressions ?: JSONObject.NULL)
        .put("totalClicks", a.totalClicks ?: JSONObject.NULL)
        .put("avgCpmUsd", a.avgCpmUsd ?: JSONObject.NULL)
        .put("avgCtrPct", a.avgCtrPct ?: JSONObject.NULL)
        .put("dailyRevenueSeries", encodePoints(a.dailyRevenueSeries))
        .put("byCountry", encodeCountries(a.byCountry))
        .put(
            "domains",
            JSONArray().apply {
                a.domains.forEach {
                    put(
                        JSONObject()
                            .put("id", it.id).put("t", it.title).put("rev", it.revenueUsd)
                            .put("i", it.impressions).put("c", it.clicks)
                            .put("ctr", it.ctrPct ?: JSONObject.NULL).put("cpm", it.cpmUsd ?: JSONObject.NULL),
                    )
                }
            },
        )
        .put(
            "placements",
            JSONArray().apply {
                a.placements.forEach {
                    put(
                        JSONObject()
                            .put("id", it.id).put("t", it.title).put("d", it.domainId ?: JSONObject.NULL)
                            .put("rev", it.revenueUsd).put("i", it.impressions).put("c", it.clicks)
                            .put("cpm", it.cpmUsd ?: JSONObject.NULL),
                    )
                }
            },
        )

    private fun decodeAdsterra(a: JSONObject): AdsterraMonetizationSummary = AdsterraMonetizationSummary(
        apiConfigured = a.optBoolean("apiConfigured", false),
        selectedPeriodRevenueUsd = a.optDoubleOrNull("selectedPeriodRevenueUsd"),
        revenueTodayUsd = a.optDoubleOrNull("revenueTodayUsd"),
        revenueYesterdayUsd = a.optDoubleOrNull("revenueYesterdayUsd"),
        revenueLast7dUsd = a.optDoubleOrNull("revenueLast7dUsd"),
        revenueLast30dUsd = a.optDoubleOrNull("revenueLast30dUsd"),
        revenueThisMonthUsd = a.optDoubleOrNull("revenueThisMonthUsd"),
        revenueLastMonthUsd = a.optDoubleOrNull("revenueLastMonthUsd"),
        revenueThisYearUsd = a.optDoubleOrNull("revenueThisYearUsd"),
        revenueAllTimeUsd = a.optDoubleOrNull("revenueAllTimeUsd"),
        totalImpressions = a.optLongOrNull("totalImpressions"),
        totalClicks = a.optLongOrNull("totalClicks"),
        avgCpmUsd = a.optDoubleOrNull("avgCpmUsd"),
        avgCtrPct = a.optDoubleOrNull("avgCtrPct"),
        dailyRevenueSeries = a.optJSONArray("dailyRevenueSeries")?.let(::decodePoints).orEmpty(),
        byCountry = a.optJSONArray("byCountry")?.let(::decodeCountries).orEmpty(),
        domains = a.optJSONArray("domains")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AdsterraDomainStat(
                    o.optString("id"),
                    o.optString("t"),
                    o.optDouble("rev", 0.0),
                    o.optLong("i", 0L),
                    o.optLong("c", 0L),
                    o.optDoubleOrNull("ctr"),
                    o.optDoubleOrNull("cpm"),
                )
            }
        }.orEmpty(),
        placements = a.optJSONArray("placements")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AdsterraPlacementStat(
                    o.optString("id"),
                    o.optString("t"),
                    o.optStringOrNull("d"),
                    o.optDouble("rev", 0.0),
                    o.optLong("i", 0L),
                    o.optLong("c", 0L),
                    o.optDoubleOrNull("cpm"),
                )
            }
        }.orEmpty(),
    )

    private fun encodeWebsite(w: WebsiteAnalyticsSummary): JSONObject = JSONObject()
        .put("propertyId", w.propertyId)
        .put("configured", w.configured)
        .put("activeUsersNow", w.activeUsersNow ?: JSONObject.NULL)
        .put("totalUsers", w.totalUsers ?: JSONObject.NULL)
        .put("activeUsers", w.activeUsers ?: JSONObject.NULL)
        .put("newUsers", w.newUsers ?: JSONObject.NULL)
        .put("sessions", w.sessions ?: JSONObject.NULL)
        .put("pageViews", w.pageViews ?: JSONObject.NULL)
        .put("eventCount", w.eventCount ?: JSONObject.NULL)
        .put("dau", w.dau ?: JSONObject.NULL)
        .put("wau", w.wau ?: JSONObject.NULL)
        .put("mau", w.mau ?: JSONObject.NULL)
        .put("avgSessionDurationSec", w.avgSessionDurationSec ?: JSONObject.NULL)
        .put("activitySeries", encodePoints(w.activitySeries))
        .put("countries", encodeCountries(w.countries))
        .put("cities", encodeCities(w.cities))
        .put("topPages", encodeContent(w.topPages))
        .put("devices", encodeDevices(w.devices))

    private fun decodeWebsite(w: JSONObject): WebsiteAnalyticsSummary = WebsiteAnalyticsSummary(
        propertyId = w.optString("propertyId"),
        configured = w.optBoolean("configured", false),
        activeUsersNow = w.optLongOrNull("activeUsersNow"),
        totalUsers = w.optLongOrNull("totalUsers"),
        activeUsers = w.optLongOrNull("activeUsers"),
        newUsers = w.optLongOrNull("newUsers"),
        sessions = w.optLongOrNull("sessions"),
        pageViews = w.optLongOrNull("pageViews"),
        eventCount = w.optLongOrNull("eventCount"),
        dau = w.optLongOrNull("dau"),
        wau = w.optLongOrNull("wau"),
        mau = w.optLongOrNull("mau"),
        avgSessionDurationSec = w.optLongOrNull("avgSessionDurationSec"),
        activitySeries = w.optJSONArray("activitySeries")?.let(::decodePoints).orEmpty(),
        countries = w.optJSONArray("countries")?.let(::decodeCountries).orEmpty(),
        cities = w.optJSONArray("cities")?.let(::decodeCities).orEmpty(),
        topPages = w.optJSONArray("topPages")?.let(::decodeContent).orEmpty(),
        devices = w.optJSONArray("devices")?.let(::decodeDevices).orEmpty(),
    )

    private fun encodeGitHubReleases(g: GitHubReleasesSummary): JSONObject = JSONObject()
        .put("owner", g.owner)
        .put("repo", g.repo)
        .put("connected", g.connected)
        .put("totalReleases", g.totalReleases)
        .put("updateReleasesCount", g.updateReleasesCount)
        .put("firstTag", g.firstTag ?: JSONObject.NULL)
        .put("firstTagPublishedIso", g.firstTagPublishedIso ?: JSONObject.NULL)
        .put("firstTagApkDownloads", g.firstTagApkDownloads)
        .put("latestTag", g.latestTag ?: JSONObject.NULL)
        .put("latestTagPublishedIso", g.latestTagPublishedIso ?: JSONObject.NULL)
        .put("latestTagApkDownloads", g.latestTagApkDownloads)
        .put("topTag", g.topTag ?: JSONObject.NULL)
        .put("topTagApkDownloads", g.topTagApkDownloads)
        .put("totalApkDownloads", g.totalApkDownloads)
        .put("updateTagsApkDownloads", g.updateTagsApkDownloads)
        .put("totalAllAssetDownloads", g.totalAllAssetDownloads)
        .put("lastSyncedEpochMs", g.lastSyncedEpochMs ?: JSONObject.NULL)
        .put("downloadSeries", encodePoints(g.downloadSeries))
        .put(
            "releases",
            JSONArray().apply {
                g.releases.forEach { r ->
                    put(
                        JSONObject()
                            .put("tag", r.tagName)
                            .put("name", r.releaseName)
                            .put("pub", r.publishedAtIso)
                            .put("pre", r.isPrerelease)
                            .put("first", r.isFirstTag)
                            .put("latest", r.isLatestTag)
                            .put("url", r.htmlUrl)
                            .put("apkDl", r.apkDownloads)
                            .put("allDl", r.allAssetDownloads)
                            .put(
                                "assets",
                                JSONArray().apply {
                                    r.apkAssets.forEach { a ->
                                        put(
                                            JSONObject()
                                                .put("n", a.name)
                                                .put("dl", a.downloadCount)
                                                .put("sz", a.sizeBytes)
                                                .put("u", a.downloadUrl),
                                        )
                                    }
                                },
                            ),
                    )
                }
            },
        )

    private fun decodeGitHubReleases(g: JSONObject): GitHubReleasesSummary = GitHubReleasesSummary(
        owner = g.optString("owner", "baynith1"),
        repo = g.optString("repo", "Nelitv"),
        connected = g.optBoolean("connected", false),
        totalReleases = g.optInt("totalReleases", 0),
        updateReleasesCount = g.optInt("updateReleasesCount", 0),
        firstTag = g.optStringOrNull("firstTag"),
        firstTagPublishedIso = g.optStringOrNull("firstTagPublishedIso"),
        firstTagApkDownloads = g.optLong("firstTagApkDownloads", 0L),
        latestTag = g.optStringOrNull("latestTag"),
        latestTagPublishedIso = g.optStringOrNull("latestTagPublishedIso"),
        latestTagApkDownloads = g.optLong("latestTagApkDownloads", 0L),
        topTag = g.optStringOrNull("topTag"),
        topTagApkDownloads = g.optLong("topTagApkDownloads", 0L),
        totalApkDownloads = g.optLong("totalApkDownloads", 0L),
        updateTagsApkDownloads = g.optLong("updateTagsApkDownloads", 0L),
        totalAllAssetDownloads = g.optLong("totalAllAssetDownloads", 0L),
        lastSyncedEpochMs = g.optLongOrNull("lastSyncedEpochMs"),
        downloadSeries = g.optJSONArray("downloadSeries")?.let(::decodePoints).orEmpty(),
        releases = g.optJSONArray("releases")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val assets = o.optJSONArray("assets")?.let { aArr ->
                    (0 until aArr.length()).map { j ->
                        val ao = aArr.getJSONObject(j)
                        GitHubApkAsset(
                            name = ao.optString("n"),
                            downloadCount = ao.optLong("dl", 0L),
                            sizeBytes = ao.optLong("sz", 0L),
                            downloadUrl = ao.optString("u"),
                        )
                    }
                }.orEmpty()
                GitHubReleaseItem(
                    tagName = o.optString("tag"),
                    releaseName = o.optString("name"),
                    publishedAtIso = o.optString("pub"),
                    isPrerelease = o.optBoolean("pre", false),
                    isFirstTag = o.optBoolean("first", false),
                    isLatestTag = o.optBoolean("latest", false),
                    htmlUrl = o.optString("url"),
                    apkDownloads = o.optLong("apkDl", 0L),
                    allAssetDownloads = o.optLong("allDl", 0L),
                    apkAssets = assets,
                )
            }
        }.orEmpty(),
    )
}
