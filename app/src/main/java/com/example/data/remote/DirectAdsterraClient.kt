package com.example.data.remote

import com.example.data.model.AdsterraDomainStat
import com.example.data.model.AdsterraMonetizationSummary
import com.example.data.model.AdsterraPlacementStat
import com.example.data.model.CountryMetric
import com.example.data.model.DateRangeFilter
import com.example.data.model.TimeSeriesPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object DirectAdsterraClient {

    private const val BASE_URL = "https://api3.adsterratools.com/publisher"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun dateKeyUtc(daysAgo: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    private fun monthPrefixUtc(monthsAgo: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -monthsAgo)
        }
        return SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    private fun yearPrefixUtc(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return SimpleDateFormat("yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    private fun getJson(url: String, apiKey: String): String {
        val req = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey.trim())
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Adsterra API HTTP ${resp.code}: ${body.take(180)}")
            }
            return body
        }
    }

    private fun extractItems(rawJson: String): List<JSONObject> {
        val trimmed = rawJson.trim()
        val arr = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("items")
                    ?: obj.optJSONArray("data")
                    ?: obj.optJSONArray("results")
                    ?: JSONArray()
            }
            else -> JSONArray()
        }
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(it) }
            }
        }
    }

    private fun JSONObject.optFlexibleDouble(vararg keys: String): Double {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val v = opt(k)
            val parsed = when (v) {
                is Number -> v.toDouble()
                is String -> v.trim().toDoubleOrNull()
                else -> null
            }
            if (parsed != null) return parsed
        }
        return 0.0
    }

    private fun JSONObject.optFlexibleLong(vararg keys: String): Long {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val v = opt(k)
            val parsed = when (v) {
                is Number -> v.toLong()
                is String -> v.trim().toDoubleOrNull()?.toLong()
                else -> null
            }
            if (parsed != null) return parsed
        }
        return 0L
    }

    suspend fun fetchMonetization(
        apiKey: String,
        selectedRange: DateRangeFilter,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): Result<AdsterraMonetizationSummary> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Add ADSTERRA_API_KEY in AI Studio Secrets." }

            val todayKey = dateKeyUtc(0)
            val yestKey = dateKeyUtc(1)
            val sevenDaysKey = dateKeyUtc(6)
            val thirtyDaysKey = dateKeyUtc(29)
            val thisMonthPrefix = monthPrefixUtc(0)
            val lastMonthPrefix = monthPrefixUtc(1)
            val thisYearPrefix = yearPrefixUtc()

            // Fetch domain & placement dictionaries (non-fatal)
            val domainNames = runCatching {
                extractItems(getJson("$BASE_URL/domains.json", apiKey)).associate { item ->
                    val id = item.opt("id")?.toString().orEmpty()
                    val title = item.optString("title").ifBlank { item.optString("domain", id) }
                    id to title
                }
            }.getOrDefault(emptyMap())

            val placementMeta = runCatching {
                extractItems(getJson("$BASE_URL/placements.json", apiKey)).associate { item ->
                    val id = item.opt("id")?.toString().orEmpty()
                    val title = item.optString("title").ifBlank { item.optString("alias", "Placement $id") }
                    val domainId = item.opt("domain_id")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                    id to (title to domainId)
                }
            }.getOrDefault(emptyMap())

            // Primary daily stats rollup (90d or 180d for 6M)
            val lookback = if (selectedRange == DateRangeFilter.LAST_180D) 179 else 89
            val startDaily = dateKeyUtc(lookback)
            val dailyItems = extractItems(
                getJson("$BASE_URL/stats.json?start_date=$startDaily&finish_date=$todayKey&group_by%5B%5D=date", apiKey),
            )

            // Wider 365-day rollup for Year / All-Time totals (non-fatal fallback)
            val yearlyItems = runCatching {
                val start365 = dateKeyUtc(365)
                extractItems(
                    getJson("$BASE_URL/stats.json?start_date=$start365&finish_date=$todayKey&group_by%5B%5D=date", apiKey),
                )
            }.getOrDefault(emptyList())

            var revToday = 0.0
            var revYest = 0.0
            var rev7d = 0.0
            var rev30d = 0.0
            var revThisMonth = 0.0
            var revLastMonth = 0.0
            var revThisYear = 0.0
            var revAll = 0.0

            val useYearly = yearlyItems.isNotEmpty()
            if (useYearly) {
                for (item in yearlyItems) {
                    val day = item.optString("date").take(10)
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings")
                    revAll += rev
                    if (day.startsWith(thisYearPrefix)) revThisYear += rev
                }
            }

            var revCustomSum = 0.0
            val periodStartKey = when (selectedRange) {
                DateRangeFilter.TODAY -> todayKey
                DateRangeFilter.YESTERDAY -> yestKey
                DateRangeFilter.LAST_7D -> sevenDaysKey
                DateRangeFilter.LAST_30D -> thirtyDaysKey
                DateRangeFilter.LAST_90D -> dateKeyUtc(89)
                DateRangeFilter.LAST_180D -> dateKeyUtc(179)
                DateRangeFilter.THIS_MONTH -> "$thisMonthPrefix-01"
                DateRangeFilter.LAST_MONTH -> "$lastMonthPrefix-01"
                DateRangeFilter.THIS_YEAR -> "$thisYearPrefix-01-01"
                DateRangeFilter.ALL_TIME -> "2020-01-01"
                DateRangeFilter.CUSTOM -> customStartIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: thirtyDaysKey
            }
            val periodEndKey = when (selectedRange) {
                DateRangeFilter.YESTERDAY -> yestKey
                DateRangeFilter.CUSTOM -> customEndIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: todayKey
                else -> todayKey
            }

            val dailyRev = sortedMapOf<String, Double>()
            var periodImp = 0L
            var periodClicks = 0L

            for (item in dailyItems) {
                val day = item.optString("date").take(10)
                val rev = item.optFlexibleDouble("revenue", "earning", "earnings")
                val imp = item.optFlexibleLong("impression", "impressions")
                val clicks = item.optFlexibleLong("clicks", "click")

                if (!useYearly) {
                    revAll += rev
                    if (day.startsWith(thisYearPrefix)) revThisYear += rev
                }
                if (day == todayKey) revToday += rev
                if (day == yestKey) revYest += rev
                if (day >= sevenDaysKey) rev7d += rev
                if (day >= thirtyDaysKey) rev30d += rev
                if (day.startsWith(thisMonthPrefix)) revThisMonth += rev
                if (day.startsWith(lastMonthPrefix)) revLastMonth += rev

                if (day in periodStartKey..periodEndKey) {
                    revCustomSum += rev
                    periodImp += imp
                    periodClicks += clicks
                    if (day.isNotBlank()) {
                        dailyRev[day] = (dailyRev[day] ?: 0.0) + rev
                    }
                }
            }

            // Selected range for breakdown queries (bounded cleanly to ISO YYYY-MM-DD)
            val breakStart = if (selectedRange == DateRangeFilter.ALL_TIME) dateKeyUtc(365) else periodStartKey

            val domainStats = runCatching {
                extractItems(
                    getJson("$BASE_URL/stats.json?start_date=$breakStart&finish_date=$periodEndKey&group_by%5B%5D=domain", apiKey),
                ).map { item ->
                    val id = item.opt("domain")?.toString().orEmpty()
                    val imp = item.optFlexibleLong("impression", "impressions")
                    val clicks = item.optFlexibleLong("clicks", "click")
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings")
                    val ctr = if (imp > 0) (clicks.toDouble() / imp.toDouble()) * 100.0 else item.optFlexibleDouble("ctr").takeIf { it > 0 }
                    val cpm = if (imp > 0) (rev / imp.toDouble()) * 1000.0 else item.optFlexibleDouble("cpm").takeIf { it > 0 }
                    AdsterraDomainStat(
                        id = id.ifBlank { "default" },
                        title = domainNames[id] ?: id.ifBlank { "NeliPlay Web" },
                        revenueUsd = rev,
                        impressions = imp,
                        clicks = clicks,
                        ctrPct = ctr,
                        cpmUsd = cpm,
                    )
                }.sortedByDescending { it.revenueUsd }
            }.getOrDefault(
                domainNames.entries.map { (id, title) -> AdsterraDomainStat(id = id, title = title) },
            )

            val placementStats = runCatching {
                extractItems(
                    getJson("$BASE_URL/stats.json?start_date=$breakStart&finish_date=$periodEndKey&group_by%5B%5D=placement", apiKey),
                ).map { item ->
                    val id = item.opt("placement")?.toString().orEmpty()
                    val imp = item.optFlexibleLong("impression", "impressions")
                    val clicks = item.optFlexibleLong("clicks", "click")
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings")
                    val cpm = if (imp > 0) (rev / imp.toDouble()) * 1000.0 else item.optFlexibleDouble("cpm").takeIf { it > 0 }
                    val meta = placementMeta[id]
                    AdsterraPlacementStat(
                        id = id.ifBlank { "default" },
                        title = meta?.first ?: "Placement $id",
                        domainId = meta?.second,
                        revenueUsd = rev,
                        impressions = imp,
                        clicks = clicks,
                        cpmUsd = cpm,
                    )
                }.sortedByDescending { it.revenueUsd }
            }.getOrDefault(emptyList())

            val countryStats = runCatching {
                extractItems(
                    getJson("$BASE_URL/stats.json?start_date=$breakStart&finish_date=$periodEndKey&group_by%5B%5D=country", apiKey),
                ).map { item ->
                    val code = item.optString("country", "INTL").uppercase(Locale.US).ifBlank { "INTL" }
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings")
                    val name = Locale("", code).displayCountry.ifBlank { code }
                    val region = when (code) {
                        "TZ", "KE", "UG" -> "East Africa"
                        "RW", "BI", "CD", "ET", "NG", "ZA", "GH", "ZM", "MW" -> "Other Africa"
                        else -> "International"
                    }
                    CountryMetric(
                        countryCode = code,
                        countryName = name,
                        regionGroup = region,
                        revenueUsd = rev,
                    )
                }.sortedByDescending { it.revenueUsd ?: 0.0 }.take(15)
            }.getOrDefault(emptyList())

            val selectedTotal = when (selectedRange) {
                DateRangeFilter.TODAY -> revToday
                DateRangeFilter.YESTERDAY -> revYest
                DateRangeFilter.LAST_7D -> rev7d
                DateRangeFilter.LAST_30D -> rev30d
                DateRangeFilter.LAST_90D,
                DateRangeFilter.LAST_180D,
                DateRangeFilter.CUSTOM,
                -> revCustomSum
                DateRangeFilter.THIS_MONTH -> revThisMonth
                DateRangeFilter.LAST_MONTH -> revLastMonth
                DateRangeFilter.THIS_YEAR -> revThisYear
                DateRangeFilter.ALL_TIME -> revAll
            }

            val avgCpm = if (periodImp > 0) (selectedTotal / periodImp.toDouble()) * 1000.0 else null
            val avgCtr = if (periodImp > 0) (periodClicks.toDouble() / periodImp.toDouble()) * 100.0 else null

            AdsterraMonetizationSummary(
                apiConfigured = true,
                selectedPeriodRevenueUsd = selectedTotal,
                revenueTodayUsd = revToday,
                revenueYesterdayUsd = revYest,
                revenueLast7dUsd = rev7d,
                revenueLast30dUsd = rev30d,
                revenueThisMonthUsd = revThisMonth,
                revenueLastMonthUsd = revLastMonth,
                revenueThisYearUsd = revThisYear,
                revenueAllTimeUsd = revAll,
                totalImpressions = periodImp,
                totalClicks = periodClicks,
                avgCpmUsd = avgCpm,
                avgCtrPct = avgCtr,
                dailyRevenueSeries = dailyRev.entries.map { (d, r) ->
                    TimeSeriesPoint(label = d.takeLast(5), value = r)
                },
                domains = domainStats,
                placements = placementStats,
                byCountry = countryStats,
            )
        }
    }
}
