package com.example.data.remote

import com.example.data.model.CountryMetric
import com.example.data.model.DateRangeFilter
import com.example.data.model.TimeSeriesPoint
import com.example.data.model.UnityConfig
import com.example.data.model.UnityMonetizationSummary
import com.example.data.model.UnityPlacementStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DirectUnityResult(
    val summary: UnityMonetizationSummary,
    val selectedPeriodRevenueUsd: Double?,
    val dailySeries: List<TimeSeriesPoint>,
)

object DirectUnityAdsClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun isoUtc(daysAgo: Int, endOfDay: Boolean = false): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            if (endOfDay) {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
            } else {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
            }
        }
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)
    }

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

    private fun fetchCsv(
        orgId: String,
        apiKey: String,
        startIso: String,
        endIso: String,
        scale: String,
        groupBy: String,
    ): String {
        val url = "https://monetization.api.unity.com/stats/v1/operate/organizations/$orgId" +
            "?start=$startIso&end=$endIso" +
            "&scale=$scale" +
            "&fields=adrequest_count,start_count,view_count,available_sum,revenue_sum" +
            "&groupBy=$groupBy" +
            "&gameIds=${UnityConfig.GAME_ID}"

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Token ${apiKey.trim()}")
            .header("Accept", "text/csv")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Unity Ads API HTTP ${resp.code}: ${body.take(180)}")
            }
            return body
        }
    }

    private fun parseCsvRows(csv: String): List<Map<String, String>> {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 2) return emptyList()
        val headers = splitCsvLine(lines.first()).map { it.trim().lowercase(Locale.US) }
        return lines.drop(1).map { line ->
            val cols = splitCsvLine(line)
            headers.mapIndexed { idx, h -> h to cols.getOrElse(idx) { "" }.trim() }.toMap()
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out += sb.toString()
        return out
    }

    suspend fun fetchMonetization(
        apiKey: String,
        selectedRange: DateRangeFilter,
        orgId: String = UnityConfig.ORGANIZATION_CORE_ID,
        customStartIso: String? = null,
        customEndIso: String? = null,
    ): Result<DirectUnityResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Enter your Unity Monetization Stats API key first." }

            // Unity Monetization Stats API v1 treats `end` as exclusive, so use tomorrow 00:00:00Z
            // to ensure today's full UTC bucket is never clipped.
            val endIso = isoUtc(-1, endOfDay = false)

            // 1) Authoritative game-level 180-day daily rollup (includes any unmapped/legacy/null placements).
            val dailyLookback = if (selectedRange == DateRangeFilter.LAST_180D) 179 else 89
            val gameDailyRows = runCatching {
                parseCsvRows(fetchCsv(orgId, apiKey, isoUtc(dailyLookback), endIso, "day", "game"))
            }.getOrDefault(emptyList())

            // 2) Placement-level daily breakdown for Placements tab, fill rate, and delivery metrics.
            val placementCsv = fetchCsv(orgId, apiKey, isoUtc(dailyLookback), endIso, "day", "placement")
            val placementRows = parseCsvRows(placementCsv)

            // 3) Monthly rollup for 1Y / All-Time totals using game grouping (fallback to 365d if wide range fails).
            val yearlyRows = runCatching {
                parseCsvRows(fetchCsv(orgId, apiKey, "2020-01-01T00:00:00Z", endIso, "month", "game"))
            }.recoverCatching {
                parseCsvRows(fetchCsv(orgId, apiKey, isoUtc(365), endIso, "month", "game"))
            }.getOrDefault(emptyList())

            val todayKey = dateKeyUtc(0)
            val yestKey = dateKeyUtc(1)
            val sevenDaysKey = dateKeyUtc(6)
            val thirtyDaysKey = dateKeyUtc(29)
            val thisMonthPrefix = monthPrefixUtc(0)
            val lastMonthPrefix = monthPrefixUtc(1)
            val thisYearPrefix = yearPrefixUtc()

            var revToday = 0.0
            var revYest = 0.0
            var rev7d = 0.0
            var rev30d = 0.0
            var revThisMonth = 0.0
            var revLastMonth = 0.0
            var revThisYear = 0.0
            var revAll = 0.0

            val useGameDaily = gameDailyRows.isNotEmpty()
            val useYearly = yearlyRows.isNotEmpty()

            if (useYearly) {
                for (row in yearlyRows) {
                    val ym = (row["timestamp"] ?: row["date"] ?: "").take(7)
                    val rev = row["revenue_sum"]?.toDoubleOrNull() ?: 0.0
                    revAll += rev
                    if (ym.startsWith(thisYearPrefix)) revThisYear += rev
                }
            }

            var totalReq = 0L
            var totalStart = 0L
            var totalImp = 0L
            var totalAvail = 0L

            data class Agg(var req: Long = 0, var start: Long = 0, var imp: Long = 0, var avail: Long = 0, var rev: Double = 0.0)
            val byPlacement = linkedMapOf(
                UnityConfig.PLACEMENT_REWARDED to Agg(),
                UnityConfig.PLACEMENT_INTERSTITIAL to Agg(),
                UnityConfig.PLACEMENT_BANNER to Agg(),
            )
            val dailyRev = sortedMapOf<String, Double>()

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
                DateRangeFilter.ALL_TIME -> "2000-01-01"
                DateRangeFilter.CUSTOM -> customStartIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: thirtyDaysKey
            }
            val periodEndKey = when (selectedRange) {
                DateRangeFilter.YESTERDAY -> yestKey
                DateRangeFilter.CUSTOM -> customEndIso?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: todayKey
                else -> todayKey
            }

            if (useGameDaily) {
                for (row in gameDailyRows) {
                    val day = (row["timestamp"] ?: row["date"] ?: "").take(10)
                    val rev = row["revenue_sum"]?.toDoubleOrNull() ?: 0.0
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
                    if (day in periodStartKey..periodEndKey && day.isNotBlank()) {
                        revCustomSum += rev
                        dailyRev[day] = (dailyRev[day] ?: 0.0) + rev
                    }
                }
            }

            for (row in placementRows) {
                val ts = row["timestamp"] ?: row["date"] ?: ""
                val day = ts.take(10)
                val placementId = (row["placement"] ?: row["placement id"] ?: row["ad unit"] ?: "")
                    .ifBlank { "unknown" }
                val req = row["adrequest_count"]?.toDoubleOrNull()?.toLong() ?: 0L
                val starts = row["start_count"]?.toDoubleOrNull()?.toLong() ?: 0L
                val views = row["view_count"]?.toDoubleOrNull()?.toLong() ?: 0L
                val avail = row["available_sum"]?.toDoubleOrNull()?.toLong() ?: 0L
                val rev = row["revenue_sum"]?.toDoubleOrNull() ?: 0.0

                if (!useGameDaily) {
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
                }

                if (day in periodStartKey..periodEndKey) {
                    totalReq += req
                    totalStart += starts
                    totalImp += views
                    totalAvail += avail
                    val agg = byPlacement.getOrPut(placementId) { Agg() }
                    agg.req += req
                    agg.start += starts
                    agg.imp += views
                    agg.avail += avail
                    agg.rev += rev
                    if (!useGameDaily && day.isNotBlank()) {
                        revCustomSum += rev
                        dailyRev[day] = (dailyRev[day] ?: 0.0) + rev
                    }
                }
            }

            val placements = byPlacement.entries.map { (id, agg) ->
                val format = when {
                    id.contains("Reward", ignoreCase = true) -> "Rewarded"
                    id.contains("Interstitial", ignoreCase = true) -> "Interstitial"
                    id.contains("Banner", ignoreCase = true) -> "Banner"
                    else -> "Other"
                }
                val ecpm = if (agg.imp > 0) (agg.rev / agg.imp) * 1000.0 else null
                val fill = if (agg.req > 0) (agg.avail.toDouble() / agg.req.toDouble()) * 100.0 else null
                UnityPlacementStat(
                    placementId = id,
                    format = format,
                    requests = agg.req,
                    starts = agg.start,
                    impressions = agg.imp,
                    revenueUsd = agg.rev,
                    ecpmUsd = ecpm,
                    fillRatePct = fill?.coerceIn(0.0, 100.0),
                )
            }

            // Optional country breakdown call (non-fatal if Unity rate limits)
            val countryStats = runCatching {
                val cCsv = fetchCsv(orgId, apiKey, isoUtc(29), endIso, "day", "country")
                val cMap = mutableMapOf<String, Pair<Double, Long>>()
                for (row in parseCsvRows(cCsv)) {
                    val code = (row["country"] ?: "INTL").uppercase(Locale.US)
                    val rev = row["revenue_sum"]?.toDoubleOrNull() ?: 0.0
                    val views = row["view_count"]?.toDoubleOrNull()?.toLong() ?: 0L
                    val prev = cMap[code] ?: (0.0 to 0L)
                    cMap[code] = (prev.first + rev) to (prev.second + views)
                }
                cMap.entries.sortedByDescending { it.value.first }.take(15).map { (code, pair) ->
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
                        revenueUsd = pair.first,
                        movieViews = null,
                    )
                }
            }.getOrDefault(emptyList())

            val series = dailyRev.entries.map { (day, rev) ->
                TimeSeriesPoint(label = day.takeLast(5), value = rev)
            }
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

            val dayOfMonth = Calendar.getInstance(TimeZone.getTimeZone("UTC")).get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            val daysInMonth = Calendar.getInstance(TimeZone.getTimeZone("UTC")).getActualMaximum(Calendar.DAY_OF_MONTH)
            val forecast = (revThisMonth / dayOfMonth) * daysInMonth

            val observedEcpm = if (totalImp > 0) (selectedTotal / totalImp) * 1000.0 else null
            val fillRate = if (totalReq > 0) ((totalAvail.toDouble() / totalReq.toDouble()) * 100.0).coerceIn(0.0, 100.0) else null

            DirectUnityResult(
                summary = UnityMonetizationSummary(
                    gameId = UnityConfig.GAME_ID,
                    organizationCoreId = orgId,
                    revenueTodayUsd = revToday,
                    revenueYesterdayUsd = revYest,
                    revenueLast7dUsd = rev7d,
                    revenueLast30dUsd = rev30d,
                    revenueThisMonthUsd = revThisMonth,
                    revenueLastMonthUsd = revLastMonth,
                    revenueThisYearUsd = revThisYear,
                    revenueAllTimeUsd = revAll,
                    totalRequests = totalReq,
                    totalStarts = totalStart,
                    totalImpressions = totalImp,
                    observedEcpmUsd = observedEcpm,
                    fillRatePct = fillRate,
                    forecastMonthUsd = forecast,
                    placements = placements,
                    dailyRevenueSeries = series,
                    byCountry = countryStats,
                    apiConfigured = true,
                ),
                selectedPeriodRevenueUsd = selectedTotal,
                dailySeries = series,
            )
        }
    }
}
