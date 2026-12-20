package com.example.data.repository

import com.example.data.local.HarakaPayTransactionEntity
import com.example.data.model.DateRangeFilter
import com.example.data.model.HarakaPaySummary
import com.example.data.model.HarakaPayTx
import com.example.data.model.TimeSeriesPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object HarakaPayAggregator {

    private fun utcFmt(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun startOfDayUtc(daysAgo: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }.timeInMillis

    private fun startOfMonthUtc(monthsAgo: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -monthsAgo)
        }.timeInMillis

    private fun startOfYearUtc(): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun parseCustomDayStart(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return runCatching { utcFmt("yyyy-MM-dd").parse(iso.trim())?.time }.getOrNull()
    }

    fun buildSummary(
        allRows: List<HarakaPayTransactionEntity>,
        range: DateRangeFilter,
        customStartIso: String?,
        customEndIso: String?,
        apiConfigured: Boolean,
        connected: Boolean,
        walletBalanceTzs: Double?,
        floatBalanceTzs: Double?,
        historyEndpointAvailable: Boolean,
        errorMessage: String?,
        syncedAtMs: Long?,
    ): HarakaPaySummary {
        // STRICT: Only COMPLETED transactions count toward earnings or appear in UI/PDF!
        val completed = allRows
            .filter { it.status.equals("completed", ignoreCase = true) }
            .sortedByDescending { it.completedEpochMs.takeIf { ts -> ts > 0L } ?: it.syncedAtEpochMs }
        val pendingCountInternal = allRows.count {
            !it.status.equals("completed", ignoreCase = true) &&
                !it.status.equals("failed", ignoreCase = true)
        }

        val todayStart = startOfDayUtc(0)
        val yesterdayStart = startOfDayUtc(1)
        val weekStart = startOfDayUtc(6) // Today + past 6 days = 7 days
        val d30Start = startOfDayUtc(29)
        val thisMonthStart = startOfMonthUtc(0)
        val lastMonthStart = startOfMonthUtc(1)
        val thisYearStart = startOfYearUtc()

        fun txTime(tx: HarakaPayTransactionEntity): Long =
            tx.completedEpochMs.takeIf { it > 0L } ?: tx.syncedAtEpochMs

        val todaySum = completed.filter { txTime(it) >= todayStart }.sumOf { it.amountTzs }
        val yesterdaySum = completed.filter { txTime(it) in yesterdayStart until todayStart }.sumOf { it.amountTzs }
        val weekSum = completed.filter { txTime(it) >= weekStart }.sumOf { it.amountTzs }
        val d30Sum = completed.filter { txTime(it) >= d30Start }.sumOf { it.amountTzs }
        val thisMonthSum = completed.filter { txTime(it) >= thisMonthStart }.sumOf { it.amountTzs }
        val lastMonthSum = completed.filter { txTime(it) in lastMonthStart until thisMonthStart }.sumOf { it.amountTzs }
        val thisYearSum = completed.filter { txTime(it) >= thisYearStart }.sumOf { it.amountTzs }
        val allTimeSum = completed.sumOf { it.amountTzs }
        val totalNet = completed.sumOf { it.netAmountTzs }
        val totalFees = completed.sumOf { it.feeAmountTzs }

        val customStart = parseCustomDayStart(customStartIso)
        val customEnd = parseCustomDayStart(customEndIso)?.let { it + 86_400_000L - 1L }

        val selectedRows = completed.filter { tx ->
            val t = txTime(tx)
            when (range) {
                DateRangeFilter.TODAY -> t >= todayStart
                DateRangeFilter.YESTERDAY -> t in yesterdayStart until todayStart
                DateRangeFilter.LAST_7D -> t >= weekStart
                DateRangeFilter.LAST_30D -> t >= d30Start
                DateRangeFilter.LAST_90D -> t >= startOfDayUtc(89)
                DateRangeFilter.LAST_180D -> t >= startOfDayUtc(179)
                DateRangeFilter.THIS_MONTH -> t >= thisMonthStart
                DateRangeFilter.LAST_MONTH -> t in lastMonthStart until thisMonthStart
                DateRangeFilter.THIS_YEAR -> t >= thisYearStart
                DateRangeFilter.ALL_TIME -> true
                DateRangeFilter.CUSTOM -> {
                    val afterStart = customStart == null || t >= customStart
                    val beforeEnd = customEnd == null || t <= customEnd
                    afterStart && beforeEnd
                }
            }
        }

        val dayFmt = utcFmt("MM-dd")
        val dailySeries = selectedRows
            .groupBy { dayFmt.format(Date(txTime(it))) }
            .entries
            .sortedBy { it.key }
            .map { (day, list) -> TimeSeriesPoint(label = day, value = list.sumOf { it.amountTzs }) }

        val uiList = completed.map {
            HarakaPayTx(
                orderId = it.orderId,
                status = "completed",
                amountTzs = it.amountTzs,
                netAmountTzs = it.netAmountTzs,
                feeAmountTzs = it.feeAmountTzs,
                phoneMasked = it.phoneMasked,
                description = it.description,
                countryCode = it.countryCode,
                createdAtIso = it.createdAtIso,
                completedAtIso = it.completedAtIso,
                completedEpochMs = txTime(it),
            )
        }

        val uniquePayersAll = completed
            .map { it.phoneMasked.trim() }
            .filter { it.isNotBlank() }
            .toSet()
            .size
        val uniquePayersSelected = selectedRows
            .map { it.phoneMasked.trim() }
            .filter { it.isNotBlank() }
            .toSet()
            .size

        return HarakaPaySummary(
            apiConfigured = apiConfigured,
            connected = connected,
            countryRestriction = "TZ",
            walletBalanceTzs = walletBalanceTzs,
            floatBalanceTzs = floatBalanceTzs,
            totalGrossCompletedTzs = allTimeSum,
            totalNetCompletedTzs = totalNet,
            totalFeesTzs = totalFees,
            completedCount = completed.size,
            uniqueCompletedPayers = uniquePayersAll,
            pendingCountInternal = pendingCountInternal,
            todayTzs = todaySum,
            yesterdayTzs = yesterdaySum,
            thisWeekTzs = weekSum,
            last30dTzs = d30Sum,
            thisMonthTzs = thisMonthSum,
            lastMonthTzs = lastMonthSum,
            thisYearTzs = thisYearSum,
            allTimeTzs = allTimeSum,
            selectedRangeGrossTzs = selectedRows.sumOf { it.amountTzs },
            selectedRangeNetTzs = selectedRows.sumOf { it.netAmountTzs },
            selectedRangeFeesTzs = selectedRows.sumOf { it.feeAmountTzs },
            selectedRangeCount = selectedRows.size,
            selectedRangeUniquePayers = uniquePayersSelected,
            completedTransactions = uiList,
            dailySeries = dailySeries,
            historyEndpointAvailable = historyEndpointAvailable,
            errorMessage = errorMessage,
            lastSyncedEpochMs = syncedAtMs,
        )
    }
}
