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

    private fun lastMonthEndKeyUtc(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

    private fun getJson(url: String, apiKey: String): String {
        val req = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey.trim().trim('"'))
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
                val dataObj = obj.optJSONObject("data")
                val resultObj = obj.optJSONObject("result")
                obj.optJSONArray("items")
                    ?: obj.optJSONArray("data")
                    ?: obj.optJSONArray("results")
                    ?: dataObj?.optJSONArray("items")
                    ?: dataObj?.optJSONArray("results")
                    ?: dataObj?.optJSONArray("rows")
                    ?: resultObj?.optJSONArray("items")
                    ?: resultObj?.optJSONArray("results")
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

    private fun extractSummaryRevenue(rawJson: String): Double? = runCatching {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return@runCatching null
        val obj = JSONObject(trimmed)
        val totalObj = obj.optJSONObject("total")
            ?: obj.optJSONObject("data")?.optJSONObject("total")
            ?: obj.optJSONObject("totals")
            ?: obj.optJSONObject("summary")
        if (totalObj != null) {
            return@runCatching totalObj.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
        }
        val items = extractItems(rawJson)
        if (items.isNotEmpty()) {
            return@runCatching items.sumOf {
                it.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
            }
        }
        null
    }.getOrNull()

    private fun JSONObject.optFlexibleDouble(vararg keys: String): Double {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val v = opt(k)
            val parsed = when (v) {
                is Number -> v.toDouble()
                is String -> v.trim()
                    .replace("$", "")
                    .replace(",", "")
                    .replace(" ", "")
                    .toDoubleOrNull()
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
                is String -> v.trim()
                    .replace(",", "")
                    .replace(" ", "")
                    .toDoubleOrNull()
                    ?.toLong()
                else -> null
            }
            if (parsed != null) return parsed
        }
        return 0L
    }

    private fun fetchStatsItems(
        startDate: String,
        finishDate: String,
        groupBy: String,
        apiKey: String,
    ): List<JSONObject> {
        val bracketUrl = "$BASE_URL/stats.json?start_date=$startDate&finish_date=$finishDate&group_by%5B%5D=$groupBy"
        val plainUrl = "$BASE_URL/stats.json?start_date=$startDate&finish_date=$finishDate&group_by=$groupBy"
        val firstRes = runCatching { extractItems(getJson(bracketUrl, apiKey)) }
        val firstItems = firstRes.getOrNull()
        if (!firstItems.isNullOrEmpty()) return firstItems
        val secondRes = runCatching { extractItems(getJson(plainUrl, apiKey)) }
        val secondItems = secondRes.getOrNull()
        if (!secondItems.isNullOrEmpty()) return secondItems
        if (firstRes.isSuccess) return firstItems.orEmpty()
        if (secondRes.isSuccess) return secondItems.orEmpty()
        throw firstRes.exceptionOrNull() ?: secondRes.exceptionOrNull() ?: IllegalStateException("Adsterra stats unavailable.")
    }

    private fun fetchYearRangeRevenue(startDate: String, finishDate: String, apiKey: String): Double {
        val grouped = runCatching {
            fetchStatsItems(startDate, finishDate, "domain", apiKey)
                .sumOf { it.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum") }
        }.getOrNull() ?: 0.0
        if (grouped > 0.0) return grouped
        val ungrouped = runCatching {
            extractSummaryRevenue(getJson("$BASE_URL/stats.json?start_date=$startDate&finish_date=$finishDate", apiKey))
        }.getOrNull() ?: 0.0
        return maxOf(grouped, ungrouped)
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
            val lastMonthEndKey = lastMonthEndKeyUtc()
            val thisYearPrefix = yearPrefixUtc()
            val thisYearInt = thisYearPrefix.toIntOrNull() ?: 2026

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

            // Primary daily stats rollup (last 90d or 180d) + full 365d rollup
            val start90 = dateKeyUtc(89)
            val daily90Items = fetchStatsItems(start90, todayKey, "date", apiKey)
            val yearlyItems = runCatching {
                fetchStatsItems(dateKeyUtc(364), todayKey, "date", apiKey)
            }.getOrDefault(emptyList())

            // Merge deduplicated daily rows across 365d + 90d so charts & period sums never drop older days
            data class DayRow(val rev: Double, val imp: Long, val clicks: Long)
            val allDailyByDate = sortedMapOf<String, DayRow>()

            fun ingest(items: List<JSONObject>) {
                for (item in items) {
                    val day = item.optString("date").take(10)
                    if (day.length < 10) continue
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
                    val imp = item.optFlexibleLong("impression", "impressions")
                    val clicks = item.optFlexibleLong("clicks", "click")
                    val prev = allDailyByDate[day]
                    if (prev == null || rev >= prev.rev) {
                        allDailyByDate[day] = DayRow(
                            rev = maxOf(rev, prev?.rev ?: 0.0),
                            imp = maxOf(imp, prev?.imp ?: 0L),
                            clicks = maxOf(clicks, prev?.clicks ?: 0L),
                        )
                    }
                }
            }
            ingest(yearlyItems)
            ingest(daily90Items)

            val periodStartKey = when (selectedRange) {
                DateRangeFilter.TODAY -> todayKey
                DateRangeFilter.YESTERDAY -> yestKey
                DateRangeFilter.LAST_7D -> sevenDaysKey
                DateRangeFilter.LAST_30D -> thirtyDaysKey
                DateRangeFilter.LAST_90D -> start90
                DateRangeFilter.LAST_180D -> dateKeyUtc(179)
                DateRangeFilter.THIS_MONTH -> "$thisMonthPrefix-01"
                DateRangeFilter.LAST_MONTH -> "$lastMonthPrefix-01"
                DateRangeFilter.THIS_YEAR -> "$thisYearPrefix-01-01"
                DateRangeFilter.ALL_TIME -> "2020-01-01"
                DateRangeFilter.CUSTOM -> customStartIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: thirtyDaysKey
            }
            val periodEndKey = when (selectedRange) {
                DateRangeFilter.YESTERDAY -> yestKey
                DateRangeFilter.LAST_MONTH -> lastMonthEndKey
                DateRangeFilter.CUSTOM -> customEndIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: todayKey
                else -> todayKey
            }

            // If a custom range or older date window reaches before 365 days ago, fetch it directly too
            val oldestMergedDate = allDailyByDate.keys.firstOrNull()
            if (selectedRange == DateRangeFilter.CUSTOM && (oldestMergedDate == null || periodStartKey < dateKeyUtc(364))) {
                runCatching { ingest(fetchStatsItems(periodStartKey, periodEndKey, "date", apiKey)) }
            }

            var revToday = 0.0
            var revYest = 0.0
            var rev7d = 0.0
            var rev30d = 0.0
            var revThisMonth = 0.0
            var revLastMonth = 0.0
            var revThisYear = 0.0
            var revAllFromDaily = 0.0
            var revCustomSum = 0.0
            val dailyRev = sortedMapOf<String, Double>()
            var periodImp = 0L
            var periodClicks = 0L

            for ((day, row) in allDailyByDate) {
                revAllFromDaily += row.rev
                if (day.startsWith(thisYearPrefix)) revThisYear += row.rev
                if (day == todayKey) revToday += row.rev
                if (day == yestKey) revYest += row.rev
                if (day >= sevenDaysKey) rev7d += row.rev
                if (day >= thirtyDaysKey) rev30d += row.rev
                if (day.startsWith(thisMonthPrefix)) revThisMonth += row.rev
                if (day.startsWith(lastMonthPrefix)) revLastMonth += row.rev

                if (day in periodStartKey..periodEndKey) {
                    revCustomSum += row.rev
                    periodImp += row.imp
                    periodClicks += row.clicks
                    dailyRev[day] = row.rev
                }
            }

            // Cross-check true multi-year All-Time revenue (handles earnings older than 365d or date-group caps)
            val olderEndDate = "${thisYearInt - 1}-12-31"
            val currentYearTotal = runCatching {
                fetchYearRangeRevenue("$thisYearPrefix-01-01", todayKey, apiKey)
            }.getOrDefault(0.0)
            val prevYearTotal = runCatching {
                fetchYearRangeRevenue("${thisYearInt - 1}-01-01", olderEndDate, apiKey)
            }.getOrDefault(0.0)
            val earlierYearsTotal = runCatching {
                fetchYearRangeRevenue("2020-01-01", "${thisYearInt - 2}-12-31", apiKey)
            }.getOrDefault(0.0)
            val allTimeRangeTotal = maxOf(
                currentYearTotal + prevYearTotal + earlierYearsTotal,
                runCatching { fetchYearRangeRevenue("2020-01-01", todayKey, apiKey) }.getOrDefault(0.0),
            )
            revThisYear = maxOf(revThisYear, currentYearTotal)
            val revAll = maxOf(revAllFromDaily, allTimeRangeTotal)

            // Selected range for breakdown queries (bounded cleanly to ISO YYYY-MM-DD)
            val breakStart = if (selectedRange == DateRangeFilter.ALL_TIME) "2020-01-01" else periodStartKey

            val domainStats = runCatching {
                fetchStatsItems(breakStart, periodEndKey, "domain", apiKey).map { item ->
                    val id = item.opt("domain")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                        ?: item.opt("domain_id")?.toString().orEmpty()
                    val imp = item.optFlexibleLong("impression", "impressions")
                    val clicks = item.optFlexibleLong("clicks", "click")
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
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
                fetchStatsItems(breakStart, periodEndKey, "placement", apiKey).map { item ->
                    val id = item.opt("placement")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                        ?: item.opt("placement_id")?.toString().orEmpty()
                    val imp = item.optFlexibleLong("impression", "impressions")
                    val clicks = item.optFlexibleLong("clicks", "click")
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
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
                fetchStatsItems(breakStart, periodEndKey, "country", apiKey).map { item ->
                    val code = item.optString("country", "INTL").uppercase(Locale.US).ifBlank { "INTL" }
                    val rev = item.optFlexibleDouble("revenue", "earning", "earnings", "money", "profit", "amount", "sum")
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

            // Reconcile domain-grouped sum for selected range in case date-grouped returned fewer rows
            val domainSumSelected = domainStats.sumOf { it.revenueUsd }
            val domainImpSelected = domainStats.sumOf { it.impressions }
            val domainClicksSelected = domainStats.sumOf { it.clicks }

            val rawSelectedTotal = when (selectedRange) {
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
            val selectedTotal = maxOf(rawSelectedTotal, domainSumSelected)
            val finalImp = maxOf(periodImp, domainImpSelected)
            val finalClicks = maxOf(periodClicks, domainClicksSelected)

            val avgCpm = if (finalImp > 0) (selectedTotal / finalImp.toDouble()) * 1000.0 else null
            val avgCtr = if (finalImp > 0) (finalClicks.toDouble() / finalImp.toDouble()) * 100.0 else null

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
                revenueAllTimeUsd = maxOf(revAll, selectedTotal),
                totalImpressions = finalImp,
                totalClicks = finalClicks,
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
