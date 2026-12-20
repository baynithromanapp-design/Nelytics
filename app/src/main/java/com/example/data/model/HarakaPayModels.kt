package com.example.data.model

data class HarakaPayTx(
    val orderId: String,
    val status: String, // "completed" (strictly filtered for UI & totals)
    val amountTzs: Double,
    val netAmountTzs: Double,
    val feeAmountTzs: Double,
    val phoneMasked: String = "",
    val description: String = "",
    val countryCode: String = "TZ",
    val createdAtIso: String = "",
    val completedAtIso: String = "",
    val completedEpochMs: Long = 0L,
)

data class HarakaPayCollectResult(
    val orderId: String,
    val message: String,
    val amountTzs: Double,
    val netAmountTzs: Double,
    val feeAmountTzs: Double,
)

data class HarakaPayBalanceResult(
    val walletBalanceTzs: Double,
    val floatBalanceTzs: Double,
)

data class HarakaPaySummary(
    val apiConfigured: Boolean = false,
    val connected: Boolean = false,
    val countryRestriction: String = "TZ",
    val walletBalanceTzs: Double? = null,
    val floatBalanceTzs: Double? = null,
    val totalGrossCompletedTzs: Double = 0.0,
    val totalNetCompletedTzs: Double = 0.0,
    val totalFeesTzs: Double = 0.0,
    val completedCount: Int = 0,
    val uniqueCompletedPayers: Int = 0,
    val pendingCountInternal: Int = 0,
    val todayTzs: Double = 0.0,
    val yesterdayTzs: Double = 0.0,
    val thisWeekTzs: Double = 0.0,
    val last30dTzs: Double = 0.0,
    val thisMonthTzs: Double = 0.0,
    val lastMonthTzs: Double = 0.0,
    val thisYearTzs: Double = 0.0,
    val allTimeTzs: Double = 0.0,
    val selectedRangeGrossTzs: Double = 0.0,
    val selectedRangeNetTzs: Double = 0.0,
    val selectedRangeFeesTzs: Double = 0.0,
    val selectedRangeCount: Int = 0,
    val selectedRangeUniquePayers: Int = 0,
    val completedTransactions: List<HarakaPayTx> = emptyList(),
    val dailySeries: List<TimeSeriesPoint> = emptyList(),
    val historyEndpointAvailable: Boolean = false,
    val errorMessage: String? = null,
    val lastSyncedEpochMs: Long? = null,
)
