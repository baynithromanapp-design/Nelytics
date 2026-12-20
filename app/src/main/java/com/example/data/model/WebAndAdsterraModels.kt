package com.example.data.model

data class AdsterraDomainStat(
    val id: String,
    val title: String,
    val revenueUsd: Double = 0.0,
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val ctrPct: Double? = null,
    val cpmUsd: Double? = null,
)

data class AdsterraPlacementStat(
    val id: String,
    val title: String,
    val domainId: String? = null,
    val revenueUsd: Double = 0.0,
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val cpmUsd: Double? = null,
)

data class AdsterraMonetizationSummary(
    val apiConfigured: Boolean = false,
    val selectedPeriodRevenueUsd: Double? = null,
    val revenueTodayUsd: Double? = null,
    val revenueYesterdayUsd: Double? = null,
    val revenueLast7dUsd: Double? = null,
    val revenueLast30dUsd: Double? = null,
    val revenueThisMonthUsd: Double? = null,
    val revenueLastMonthUsd: Double? = null,
    val revenueThisYearUsd: Double? = null,
    val revenueAllTimeUsd: Double? = null,
    val totalImpressions: Long? = null,
    val totalClicks: Long? = null,
    val avgCpmUsd: Double? = null,
    val avgCtrPct: Double? = null,
    val dailyRevenueSeries: List<TimeSeriesPoint> = emptyList(),
    val domains: List<AdsterraDomainStat> = emptyList(),
    val placements: List<AdsterraPlacementStat> = emptyList(),
    val byCountry: List<CountryMetric> = emptyList(),
)

data class CityMetric(
    val city: String,
    val countryCode: String = "",
    val activeUsers: Long = 0L,
)

data class WebsiteAnalyticsSummary(
    val propertyId: String = "",
    val configured: Boolean = false,
    val activeUsersNow: Long? = null,
    val totalUsers: Long? = null,
    val activeUsers: Long? = null,
    val newUsers: Long? = null,
    val sessions: Long? = null,
    val pageViews: Long? = null,
    val eventCount: Long? = null,
    val dau: Long? = null,
    val wau: Long? = null,
    val mau: Long? = null,
    val avgSessionDurationSec: Long? = null,
    val activitySeries: List<TimeSeriesPoint> = emptyList(),
    val countries: List<CountryMetric> = emptyList(),
    val cities: List<CityMetric> = emptyList(),
    val topPages: List<ContentPerformanceItem> = emptyList(),
    val devices: List<DeviceMetric> = emptyList(),
)
