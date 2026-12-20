package com.example.data.remote

import com.example.data.model.AppVersionMetric
import com.example.data.model.CountryMetric
import com.example.data.model.DateRangeFilter
import com.example.data.model.DeviceMetric
import com.example.data.model.TimeSeriesPoint
import com.example.data.model.UserDetailRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DirectGa4Bundle(
    val totalUsers: Long? = null,
    val activeUsers: Long? = null,
    val newUsers: Long? = null,
    val dau: Long? = null,
    val wau: Long? = null,
    val mau: Long? = null,
    val sessions: Long? = null,
    val contentViews: Long? = null,
    val eventCount: Long? = null,
    val avgSessionDurationSec: Long? = null,
    val avgSessionsPerUser: Double? = null,
    val realtimeUsers: Long? = null,
    val realtimeCountries: List<com.example.data.model.RealtimeCountryActive> = emptyList(),
    val realtimeEvents: List<com.example.data.model.LiveActivityEvent> = emptyList(),
    val realtimeMinutesSeries: List<TimeSeriesPoint> = emptyList(),
    val activitySeries: List<TimeSeriesPoint> = emptyList(),
    val countries: List<CountryMetric> = emptyList(),
    val cities: List<com.example.data.model.CityMetric> = emptyList(),
    val topPages: List<com.example.data.model.ContentPerformanceItem> = emptyList(),
    val devices: List<DeviceMetric> = emptyList(),
    val appVersions: List<AppVersionMetric> = emptyList(),
    val platformUsers: Map<String, Long> = emptyMap(),
)

data class DirectAuthSummary(
    val totalRegistered: Long,
    val newToday: Long,
    val newWeek: Long,
    val newMonth: Long,
    val returningUsers: Long,
    val lastLoginIso: String?,
    val registrationSeries: List<TimeSeriesPoint>,
)

class Ga4RateLimitException(message: String) : IllegalStateException(message)

object DirectGa4AndAuthClient {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun countryNameToCode(name: String): String {
        val n = name.trim().lowercase(Locale.US)
        return when {
            n == "tanzania" -> "TZ"
            n == "kenya" -> "KE"
            n == "uganda" -> "UG"
            n == "rwanda" -> "RW"
            n == "burundi" -> "BI"
            n.contains("congo") -> "CD"
            n == "ethiopia" -> "ET"
            n == "nigeria" -> "NG"
            n == "south africa" -> "ZA"
            n == "ghana" -> "GH"
            n == "zambia" -> "ZM"
            n == "malawi" -> "MW"
            n == "egypt" -> "EG"
            n == "morocco" -> "MA"
            n == "united states" || n == "usa" -> "US"
            n == "united kingdom" || n == "uk" -> "GB"
            n == "canada" -> "CA"
            n == "germany" -> "DE"
            n == "france" -> "FR"
            n == "india" -> "IN"
            n == "china" -> "CN"
            n == "uae" || n.contains("emirates") -> "AE"
            n == "saudi arabia" -> "SA"
            n == "oman" -> "OM"
            n == "somalia" -> "SO"
            n == "mozambique" -> "MZ"
            n == "botswana" -> "BW"
            n == "zimbabwe" -> "ZW"
            else -> name.trim().take(2).uppercase(Locale.US).ifBlank { "XX" }
        }
    }

    private fun rangeToGa4Dates(
        range: DateRangeFilter,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): Pair<String, String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return when (range) {
            DateRangeFilter.TODAY -> "today" to "today"
            DateRangeFilter.YESTERDAY -> "yesterday" to "yesterday"
            DateRangeFilter.LAST_7D -> "7daysAgo" to "today"
            DateRangeFilter.LAST_30D -> "30daysAgo" to "today"
            DateRangeFilter.LAST_90D -> "90daysAgo" to "today"
            DateRangeFilter.LAST_180D -> "180daysAgo" to "today"
            DateRangeFilter.THIS_MONTH -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                fmt.format(cal.time) to "today"
            }
            DateRangeFilter.LAST_MONTH -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                val end = fmt.format(cal.time)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                val start = fmt.format(cal.time)
                start to end
            }
            DateRangeFilter.THIS_YEAR -> {
                cal.set(java.util.Calendar.DAY_OF_YEAR, 1)
                fmt.format(cal.time) to "today"
            }
            DateRangeFilter.ALL_TIME -> "2020-01-01" to "today"
            DateRangeFilter.CUSTOM -> {
                val s = customStartIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: "30daysAgo"
                val e = customEndIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: "today"
                s to e
            }
        }
    }

    private fun runReport(propertyId: String, accessToken: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url("https://analyticsdata.googleapis.com/v1beta/properties/$propertyId:runReport")
            .header("Authorization", "Bearer $accessToken")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).getJSONObject("error").optString("message", raw.take(180)) }
                    .getOrDefault(raw.take(180))
                if (resp.code == 429) {
                    throw Ga4RateLimitException("GA4 API HTTP 429: $msg")
                }
                error("GA4 API HTTP ${resp.code}: $msg")
            }
            return JSONObject(raw)
        }
    }

    suspend fun fetchGa4(
        propertyId: String,
        account: ServiceAccountInfo,
        range: DateRangeFilter,
        customStartIso: String? = null,
        customEndIso: String? = null,
        includeRealtime: Boolean = true,
    ): Result<DirectGa4Bundle> = withContext(Dispatchers.IO) {
        runCatching {
            require(propertyId.isNotBlank()) { "Enter your numeric GA4 Property ID (e.g. 553290538)." }
            val token = DirectGoogleAuthClient.getAccessToken(account, DirectGoogleAuthClient.SCOPE_GA4).getOrThrow()
            val (startDate, endDate) = rangeToGa4Dates(range, customStartIso, customEndIso)
            val dateRanges = JSONArray().put(JSONObject().put("startDate", startDate).put("endDate", endDate))

            // 1a) Core Overview metrics (max 8 metrics — GA4 Data API v1beta strictly caps at 10!)
            val coreBody = JSONObject()
                .put("dateRanges", dateRanges)
                .put(
                    "metrics",
                    JSONArray()
                        .put(JSONObject().put("name", "totalUsers"))
                        .put(JSONObject().put("name", "activeUsers"))
                        .put(JSONObject().put("name", "newUsers"))
                        .put(JSONObject().put("name", "active1DayUsers"))
                        .put(JSONObject().put("name", "active7DayUsers"))
                        .put(JSONObject().put("name", "active28DayUsers"))
                        .put(JSONObject().put("name", "sessions"))
                        .put(JSONObject().put("name", "screenPageViews")),
                )
            val coreResp = runReport(propertyId, token, coreBody)
            val coreVals = coreResp.optJSONArray("rows")?.optJSONObject(0)?.optJSONArray("metricValues")
            val totalUsers = coreVals?.optJSONObject(0)?.optString("value")?.toLongOrNull() ?: 0L
            val activeUsers = coreVals?.optJSONObject(1)?.optString("value")?.toLongOrNull() ?: 0L
            val newUsers = coreVals?.optJSONObject(2)?.optString("value")?.toLongOrNull() ?: 0L
            val dau = coreVals?.optJSONObject(3)?.optString("value")?.toLongOrNull() ?: 0L
            val wau = coreVals?.optJSONObject(4)?.optString("value")?.toLongOrNull() ?: 0L
            val mau = coreVals?.optJSONObject(5)?.optString("value")?.toLongOrNull() ?: 0L
            val sessions = coreVals?.optJSONObject(6)?.optString("value")?.toLongOrNull() ?: 0L
            val contentViews = coreVals?.optJSONObject(7)?.optString("value")?.toLongOrNull() ?: 0L

            // 1b) Secondary engagement metrics (non-fatal separate call so we stay under 10-metric cap)
            val engVals = runCatching {
                val engBody = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put(
                        "metrics",
                        JSONArray()
                            .put(JSONObject().put("name", "eventCount"))
                            .put(JSONObject().put("name", "averageSessionDuration"))
                            .put(JSONObject().put("name", "sessionsPerUser")),
                    )
                runReport(propertyId, token, engBody)
                    .optJSONArray("rows")?.optJSONObject(0)?.optJSONArray("metricValues")
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrNull()
            val eventCount = engVals?.optJSONObject(0)?.optString("value")?.toLongOrNull()
            val avgDur = engVals?.optJSONObject(1)?.optString("value")?.toDoubleOrNull()?.toLong()
            val sessPerUser = engVals?.optJSONObject(2)?.optString("value")?.toDoubleOrNull()

            // 1c) Platform split (Android / iOS / web) — works even when App & Web share one GA4 property
            val platformUsers = runCatching {
                val pb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "platform")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "totalUsers")))
                val pr = runReport(propertyId, token, pb)
                val rows = pr.optJSONArray("rows") ?: JSONArray()
                buildMap {
                    for (i in 0 until rows.length()) {
                        val r = rows.getJSONObject(i)
                        val p = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").lowercase(Locale.US)
                        val u = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                        if (p.isNotBlank() && u > 0L) put(p, u)
                    }
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyMap())

            // 2) Daily Activity Trend
            val trendSeries = runCatching {
                val tb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "date")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers")))
                    .put("orderBys", JSONArray().put(JSONObject().put("dimension", JSONObject().put("dimensionName", "date"))))
                val tr = runReport(propertyId, token, tb)
                val rows = tr.optJSONArray("rows") ?: JSONArray()
                (0 until rows.length()).map { i ->
                    val r = rows.getJSONObject(i)
                    val d = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value")
                    val label = if (d.length == 8) "${d.substring(4, 6)}-${d.substring(6, 8)}" else d
                    val v = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toDoubleOrNull() ?: 0.0
                    TimeSeriesPoint(label, v)
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyList())

            // 3) Country breakdown
            val countries = runCatching {
                val cb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put(
                        "dimensions",
                        JSONArray()
                            .put(JSONObject().put("name", "countryId"))
                            .put(JSONObject().put("name", "country")),
                    )
                    .put(
                        "metrics",
                        JSONArray()
                            .put(JSONObject().put("name", "totalUsers"))
                            .put(JSONObject().put("name", "activeUsers"))
                            .put(JSONObject().put("name", "newUsers")),
                    )
                    .put("limit", 25)
                val cr = runReport(propertyId, token, cb)
                val rows = cr.optJSONArray("rows") ?: JSONArray()
                val rawList = (0 until rows.length()).map { i ->
                    val r = rows.getJSONObject(i)
                    val dv = r.getJSONArray("dimensionValues")
                    val mv = r.getJSONArray("metricValues")
                    val code = dv.getJSONObject(0).optString("value").ifBlank { "INTL" }
                    val name = dv.getJSONObject(1).optString("value").ifBlank { code }
                    val u = mv.getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                    val a = mv.getJSONObject(1).optString("value").toLongOrNull() ?: 0L
                    val n = mv.getJSONObject(2).optString("value").toLongOrNull() ?: 0L
                    Triple(code to name, u to a, n)
                }
                val sumUsers = rawList.sumOf { it.second.first }.coerceAtLeast(1L)
                rawList.sortedByDescending { it.second.first }.map { (cn, ua, n) ->
                    val region = when (cn.first.uppercase(Locale.US)) {
                        "TZ", "KE", "UG" -> "East Africa"
                        "RW", "BI", "CD", "ET", "NG", "ZA", "GH", "ZM", "MW", "EG", "MA" -> "Other Africa"
                        else -> "International"
                    }
                    CountryMetric(
                        countryCode = cn.first,
                        countryName = cn.second,
                        regionGroup = region,
                        totalUsers = ua.first,
                        activeUsers = ua.second,
                        newRegistrations = n,
                        sharePct = (ua.first.toDouble() / sumUsers.toDouble()) * 100.0,
                    )
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyList())

            // 4) Devices (core dimensions only to preserve GA4 hourly quota)
            val devices = mutableListOf<DeviceMetric>()
            listOf(
                "deviceCategory" to "device_category",
                "operatingSystem" to "os",
                "mobileDeviceBranding" to "manufacturer",
                "mobileDeviceModel" to "model",
            ).forEach { (dim, cat) ->
                runCatching {
                    val db = JSONObject()
                        .put("dateRanges", dateRanges)
                        .put("dimensions", JSONArray().put(JSONObject().put("name", dim)))
                        .put("metrics", JSONArray().put(JSONObject().put("name", "totalUsers")))
                        .put("limit", 10)
                    val dr = runReport(propertyId, token, db)
                    val rows = dr.optJSONArray("rows") ?: JSONArray()
                    val vals = (0 until rows.length()).map { i ->
                        val r = rows.getJSONObject(i)
                        r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").ifBlank { "Unknown" } to
                            (r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L)
                    }
                    val sum = vals.sumOf { it.second }.coerceAtLeast(1L)
                    vals.forEach { (lbl, cnt) ->
                        devices += DeviceMetric(lbl, cat, cnt, (cnt.toDouble() / sum.toDouble()) * 100.0)
                    }
                }.onFailure { err -> if (err is Ga4RateLimitException) throw err }
            }

            // 5) App versions
            val versions = runCatching {
                val vb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "appVersion")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "totalUsers")))
                    .put("limit", 15)
                val vr = runReport(propertyId, token, vb)
                val rows = vr.optJSONArray("rows") ?: JSONArray()
                val raw = (0 until rows.length()).map { i ->
                    val r = rows.getJSONObject(i)
                    r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").ifBlank { "unknown" } to
                        (r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L)
                }.sortedByDescending { it.second }
                val sum = raw.sumOf { it.second }.coerceAtLeast(1L)
                raw.mapIndexed { idx, (ver, cnt) ->
                    AppVersionMetric(
                        versionName = ver,
                        userCount = cnt,
                        sharePct = (cnt.toDouble() / sum.toDouble()) * 100.0,
                        outdated = idx >= 2,
                    )
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyList())

            // 6) Top Pages & Screens (matches GA4 "Views by Page title and screen")
            val topPages = runCatching {
                val pb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "unifiedPageScreenClass")))
                    .put(
                        "metrics",
                        JSONArray()
                            .put(JSONObject().put("name", "screenPageViews"))
                            .put(JSONObject().put("name", "activeUsers")),
                    )
                    .put(
                        "orderBys",
                        JSONArray().put(
                            JSONObject()
                                .put("metric", JSONObject().put("metricName", "screenPageViews"))
                                .put("desc", true),
                        ),
                    )
                    .put("limit", 12)
                val pr = runReport(propertyId, token, pb)
                val rows = pr.optJSONArray("rows") ?: JSONArray()
                (0 until rows.length()).mapNotNull { i ->
                    val r = rows.getJSONObject(i)
                    val title = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").trim()
                    if (title.isBlank() || title == "(not set)") return@mapNotNull null
                    val mv = r.getJSONArray("metricValues")
                    val views = mv.getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                    val users = mv.getJSONObject(1).optString("value").toLongOrNull() ?: 0L
                    com.example.data.model.ContentPerformanceItem(
                        contentId = "page_$i",
                        title = title,
                        contentType = "page",
                        opens = users,
                        plays = views,
                    )
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyList())

            // 7) Top Cities (matches GA4 "Active users by City")
            val topCities = runCatching {
                val ctb = JSONObject()
                    .put("dateRanges", dateRanges)
                    .put(
                        "dimensions",
                        JSONArray()
                            .put(JSONObject().put("name", "city"))
                            .put(JSONObject().put("name", "countryId")),
                    )
                    .put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers")))
                    .put(
                        "orderBys",
                        JSONArray().put(
                            JSONObject()
                                .put("metric", JSONObject().put("metricName", "activeUsers"))
                                .put("desc", true),
                        ),
                    )
                    .put("limit", 12)
                val ctr = runReport(propertyId, token, ctb)
                val rows = ctr.optJSONArray("rows") ?: JSONArray()
                (0 until rows.length()).mapNotNull { i ->
                    val r = rows.getJSONObject(i)
                    val dv = r.getJSONArray("dimensionValues")
                    val city = dv.getJSONObject(0).optString("value").trim()
                    if (city.isBlank() || city == "(not set)") return@mapNotNull null
                    val cc = dv.getJSONObject(1).optString("value").trim()
                    val u = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                    com.example.data.model.CityMetric(city = city, countryCode = cc, activeUsers = u)
                }
            }.onFailure { err -> if (err is Ga4RateLimitException) throw err }.getOrDefault(emptyList())

            // 8) Realtime users + active countries + live screen/event activity (skipped when caller batches separately)
            val realtimeSnap = if (includeRealtime) fetchRealtimeSnapshot(propertyId, account).getOrNull() else null

            DirectGa4Bundle(
                totalUsers = totalUsers,
                activeUsers = activeUsers,
                newUsers = newUsers,
                dau = dau,
                wau = wau,
                mau = mau,
                sessions = sessions,
                contentViews = contentViews,
                eventCount = eventCount,
                avgSessionDurationSec = avgDur,
                avgSessionsPerUser = sessPerUser,
                realtimeUsers = realtimeSnap?.totalActiveUsers,
                realtimeCountries = realtimeSnap?.countries.orEmpty(),
                realtimeEvents = realtimeSnap?.events.orEmpty(),
                realtimeMinutesSeries = realtimeSnap?.minutesSeries.orEmpty(),
                activitySeries = trendSeries,
                countries = countries,
                cities = topCities,
                topPages = topPages,
                devices = devices,
                appVersions = versions,
                platformUsers = platformUsers,
            )
        }
    }

    private fun runRealtimeReport(propertyId: String, accessToken: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url("https://analyticsdata.googleapis.com/v1beta/properties/$propertyId:runRealtimeReport")
            .header("Authorization", "Bearer $accessToken")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(raw).getJSONObject("error").optString("message", raw.take(160)) }
                    .getOrDefault(raw.take(160))
                if (resp.code == 429) {
                    throw Ga4RateLimitException("GA4 Realtime HTTP 429: $msg")
                }
                error("GA4 Realtime HTTP ${resp.code}: $msg")
            }
            return JSONObject(raw)
        }
    }

    suspend fun fetchRealtimeSnapshot(
        propertyId: String,
        account: ServiceAccountInfo,
    ): Result<com.example.data.model.RealtimePulseSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            require(propertyId.isNotBlank()) { "GA4 Property ID missing." }
            val token = DirectGoogleAuthClient.getAccessToken(account, DirectGoogleAuthClient.SCOPE_GA4).getOrThrow()
            val nowMs = System.currentTimeMillis()
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
            val nowTime = timeFmt.format(java.util.Date(nowMs))

            // 1) Batched call: platform + country + activeUsers (replaces 3 separate calls!)
            var totalActive = 0L
            var rtAppActive: Long? = null
            var rtWebActive: Long? = null
            val countryMap = linkedMapOf<String, Long>()

            val batchedOk = runCatching {
                val bb = JSONObject()
                    .put(
                        "dimensions",
                        JSONArray()
                            .put(JSONObject().put("name", "platform"))
                            .put(JSONObject().put("name", "country")),
                    )
                    .put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers")))
                    .put("limit", 40)
                val br = runRealtimeReport(propertyId, token, bb)
                val rows = br.optJSONArray("rows") ?: JSONArray()
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONObject(i)
                    val dv = r.getJSONArray("dimensionValues")
                    val p = dv.getJSONObject(0).optString("value").lowercase(Locale.US)
                    val countryName = dv.getJSONObject(1).optString("value").trim()
                    val active = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                    if (active <= 0L) continue
                    totalActive += active
                    when {
                        p.contains("web") -> rtWebActive = (rtWebActive ?: 0L) + active
                        p.contains("android") || p.contains("ios") -> rtAppActive = (rtAppActive ?: 0L) + active
                    }
                    if (countryName.isNotBlank() && countryName != "(not set)") {
                        countryMap[countryName] = (countryMap[countryName] ?: 0L) + active
                    }
                }
            }.onFailure { err ->
                if (err is Ga4RateLimitException) throw err
            }.isSuccess

            if (!batchedOk) {
                val totalResp = runRealtimeReport(
                    propertyId,
                    token,
                    JSONObject().put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers"))),
                )
                totalActive = totalResp.optJSONArray("rows")?.optJSONObject(0)
                    ?.optJSONArray("metricValues")?.optJSONObject(0)
                    ?.optString("value")?.toLongOrNull() ?: 0L
            }

            val rtCountries = countryMap.entries.map { (name, count) ->
                com.example.data.model.RealtimeCountryActive(
                    countryCode = countryNameToCode(name),
                    countryName = name,
                    activeUsers = count,
                )
            }.sortedByDescending { it.activeUsers }

            // 2) Active users per minute (last 30 min — matches GA4 Home Realtime bar chart)
            val minutesSeries = runCatching {
                val mb = JSONObject()
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "minutesAgo")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers")))
                val mr = runRealtimeReport(propertyId, token, mb)
                val rows = mr.optJSONArray("rows") ?: JSONArray()
                val bucket = mutableMapOf<Int, Double>()
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONObject(i)
                    val mins = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").toIntOrNull() ?: continue
                    val valDouble = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toDoubleOrNull() ?: 0.0
                    if (mins in 0..29) bucket[mins] = valDouble
                }
                (29 downTo 0).map { m ->
                    TimeSeriesPoint(label = if (m == 0) "now" else "-${m}m", value = bucket[m] ?: 0.0)
                }
            }.onFailure { err ->
                if (err is Ga4RateLimitException) throw err
            }.getOrDefault(emptyList())

            val liveEvents = mutableListOf<com.example.data.model.LiveActivityEvent>()

            // 3) Active screens (unifiedScreenName works for both App & Web in Realtime)
            runCatching {
                val sb = JSONObject()
                    .put("dimensions", JSONArray().put(JSONObject().put("name", "unifiedScreenName")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "activeUsers")))
                    .put("limit", 12)
                val sr = runRealtimeReport(propertyId, token, sb)
                val rows = sr.optJSONArray("rows") ?: JSONArray()
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONObject(i)
                    val screen = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value")
                        .takeIf { it.isNotBlank() && it != "(not set)" } ?: continue
                    val active = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                    if (active <= 0L) continue
                    liveEvents += com.example.data.model.LiveActivityEvent(
                        id = "screen_${screen}_$i",
                        category = "session",
                        title = screen,
                        detail = "$active viewer${if (active == 1L) "" else "s"} right now",
                        countryCode = rtCountries.firstOrNull()?.countryCode,
                        timestampIso = nowTime,
                        activeUsersCount = active,
                    )
                }
            }.onFailure { err ->
                if (err is Ga4RateLimitException) throw err
            }

            // 4) Live activity events (only if there are active users in the last 30 min — saves quota when idle!)
            if (totalActive > 0L) {
                runCatching {
                    val eb = JSONObject()
                        .put("dimensions", JSONArray().put(JSONObject().put("name", "eventName")))
                        .put("metrics", JSONArray().put(JSONObject().put("name", "eventCount")))
                        .put("limit", 20)
                    val er = runRealtimeReport(propertyId, token, eb)
                    val rows = er.optJSONArray("rows") ?: JSONArray()
                    for (i in 0 until rows.length()) {
                        val r = rows.getJSONObject(i)
                        val evName = r.getJSONArray("dimensionValues").getJSONObject(0).optString("value").ifBlank { continue }
                        val count = r.getJSONArray("metricValues").getJSONObject(0).optString("value").toLongOrNull() ?: 0L
                        if (count <= 0L) continue
                        val category = when {
                            evName.contains("sign", true) || evName.contains("register", true) -> "registration"
                            evName.contains("login", true) -> "login"
                            evName.contains("play", true) || evName.contains("video", true) || evName.contains("watch", true) -> "movie_play"
                            evName.contains("search", true) -> "search"
                            evName.contains("download", true) -> "download"
                            evName.contains("error", true) || evName.contains("exception", true) || evName.contains("crash", true) -> "error"
                            evName.contains("first_open", true) || evName.contains("app_open", true) -> "app_open"
                            else -> "session"
                        }
                        val pretty = evName.replace('_', ' ').replaceFirstChar { it.uppercase() }
                        liveEvents += com.example.data.model.LiveActivityEvent(
                            id = "${evName}_$i",
                            category = category,
                            title = pretty,
                            detail = "$count live event${if (count == 1L) "" else "s"} in last 30 min",
                            countryCode = rtCountries.firstOrNull()?.countryCode,
                            timestampIso = nowTime,
                            activeUsersCount = count,
                        )
                    }
                }.onFailure { err ->
                    if (err is Ga4RateLimitException) throw err
                }
            }

            com.example.data.model.RealtimePulseSnapshot(
                totalActiveUsers = totalActive,
                appActiveUsers = rtAppActive,
                webActiveUsers = rtWebActive,
                countries = rtCountries,
                events = liveEvents.sortedByDescending { it.activeUsersCount },
                minutesSeries = minutesSeries,
                fetchedAtEpochMs = nowMs,
            )
        }
    }

    /**
     * Fetches real GA4 totalUsers for Today, Yesterday, Last 7 Days, and Last 30 Days
     * in ONE single runReport call (4 dateRanges supported by GA4 Data API v1beta),
     * plus This Year in a lightweight second call — minimizing quota usage.
     */
    suspend fun fetchVisitorPeriodSummary(
        propertyId: String,
        account: ServiceAccountInfo,
    ): Result<com.example.data.model.VisitorPeriodSummary> = withContext(Dispatchers.IO) {
        runCatching {
            require(propertyId.isNotBlank()) { "GA4 Property ID missing." }
            val token = DirectGoogleAuthClient.getAccessToken(account, DirectGoogleAuthClient.SCOPE_GA4).getOrThrow()
            val body = JSONObject()
                .put(
                    "dateRanges",
                    JSONArray()
                        .put(JSONObject().put("startDate", "today").put("endDate", "today"))
                        .put(JSONObject().put("startDate", "yesterday").put("endDate", "yesterday"))
                        .put(JSONObject().put("startDate", "7daysAgo").put("endDate", "today"))
                        .put(JSONObject().put("startDate", "30daysAgo").put("endDate", "today")),
                )
                .put("metrics", JSONArray().put(JSONObject().put("name", "totalUsers")))

            val resp = runReport(propertyId, token, body)
            val rows = resp.optJSONArray("rows") ?: JSONArray()
            var todayUsers: Long? = 0L
            var yesterdayUsers: Long? = 0L
            var last7dUsers: Long? = 0L
            var last30dUsers: Long? = 0L
            for (i in 0 until rows.length()) {
                val r = rows.getJSONObject(i)
                val drName = r.optJSONArray("dimensionValues")?.optJSONObject(0)?.optString("value").orEmpty()
                val valLong = r.optJSONArray("metricValues")?.optJSONObject(0)?.optString("value")?.toLongOrNull() ?: 0L
                when (drName) {
                    "date_range_0" -> todayUsers = valLong
                    "date_range_1" -> yesterdayUsers = valLong
                    "date_range_2" -> last7dUsers = valLong
                    "date_range_3" -> last30dUsers = valLong
                    "" -> if (i == 0) todayUsers = valLong
                }
            }

            val thisYearUsers = runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    set(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                val yb = JSONObject()
                    .put("dateRanges", JSONArray().put(JSONObject().put("startDate", fmt.format(cal.time)).put("endDate", "today")))
                    .put("metrics", JSONArray().put(JSONObject().put("name", "totalUsers")))
                runReport(propertyId, token, yb)
                    .optJSONArray("rows")?.optJSONObject(0)
                    ?.optJSONArray("metricValues")?.optJSONObject(0)
                    ?.optString("value")?.toLongOrNull()
            }.onFailure { err ->
                if (err is Ga4RateLimitException) throw err
            }.getOrNull()

            com.example.data.model.VisitorPeriodSummary(
                todayUsers = todayUsers,
                yesterdayUsers = yesterdayUsers,
                last7dUsers = last7dUsers,
                last30dUsers = last30dUsers,
                thisYearUsers = thisYearUsers,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
        }
    }

    suspend fun fetchFirebaseAuthSummary(account: ServiceAccountInfo): Result<DirectAuthSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val token = DirectGoogleAuthClient.getAccessToken(account, DirectGoogleAuthClient.SCOPE_FIREBASE_AUTH).getOrThrow()
            var total = 0L
            var today = 0L
            var week = 0L
            var month = 0L
            var returning = 0L
            var maxLoginMs = 0L
            val dayCounts = sortedMapOf<String, Int>()
            val nowMs = System.currentTimeMillis()
            val dayMs = 86_400_000L
            val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

            var nextPageToken: String? = null
            var pages = 0
            do {
                val url = buildString {
                    append("https://identitytoolkit.googleapis.com/v1/projects/${account.projectId}/accounts:batchGet?maxResults=1000")
                    if (!nextPageToken.isNullOrBlank()) append("&nextPageToken=$nextPageToken")
                }
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Firebase Auth API HTTP ${resp.code}: ${raw.take(180)}")
                    }
                    val json = JSONObject(raw)
                    val users = json.optJSONArray("users") ?: JSONArray()
                    for (i in 0 until users.length()) {
                        val u = users.getJSONObject(i)
                        total++
                        val createdMs = u.optString("createdAt").toLongOrNull() ?: 0L
                        val lastLoginMs = u.optString("lastLoginAt").toLongOrNull() ?: 0L
                        if (createdMs > 0L) {
                            val age = nowMs - createdMs
                            if (age <= dayMs) today++
                            if (age <= 7 * dayMs) week++
                            if (age <= 30 * dayMs) month++
                            if (age <= 30 * dayMs) {
                                val dk = isoFmt.format(java.util.Date(createdMs))
                                dayCounts[dk] = (dayCounts[dk] ?: 0) + 1
                            }
                        }
                        if (lastLoginMs > maxLoginMs) maxLoginMs = lastLoginMs
                        if (createdMs > 0L && lastLoginMs - createdMs > dayMs) returning++
                    }
                    nextPageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
                }
                pages++
            } while (nextPageToken != null && pages < 20)

            val lastLoginIso = if (maxLoginMs > 0L) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(java.util.Date(maxLoginMs))
            } else null

            DirectAuthSummary(
                totalRegistered = total,
                newToday = today,
                newWeek = week,
                newMonth = month,
                returningUsers = returning,
                lastLoginIso = lastLoginIso,
                registrationSeries = dayCounts.entries.map { TimeSeriesPoint(it.key.takeLast(5), it.value.toDouble()) },
            )
        }
    }

    suspend fun lookupUserByUid(account: ServiceAccountInfo, localId: String): Result<UserDetailRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val token = DirectGoogleAuthClient.getAccessToken(account, DirectGoogleAuthClient.SCOPE_FIREBASE_AUTH).getOrThrow()
            val body = JSONObject().put("localId", JSONArray().put(localId.trim()))
            val req = Request.Builder()
                .url("https://identitytoolkit.googleapis.com/v1/projects/${account.projectId}/accounts:lookup")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Lookup HTTP ${resp.code}: ${raw.take(180)}")
                val user = JSONObject(raw).optJSONArray("users")?.optJSONObject(0)
                    ?: error("No account found for ID $localId")
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val created = user.optString("createdAt").toLongOrNull()?.let { fmt.format(java.util.Date(it)) }
                val lastLogin = user.optString("lastLoginAt").toLongOrNull()?.let { fmt.format(java.util.Date(it)) }
                val disabled = user.optBoolean("disabled", false)
                UserDetailRecord(
                    internalUserId = user.optString("localId", localId),
                    registeredAtIso = created,
                    lastLoginIso = lastLogin,
                    accountStatus = if (disabled) "Disabled" else "Active",
                    lastActivityIso = lastLogin,
                )
            }
        }
    }
}
