package com.example.data.remote

import com.example.data.model.AppVersionMetric
import com.example.data.model.ContentPerformanceItem
import com.example.data.model.CountryMetric
import com.example.data.model.DeviceMetric
import com.example.data.model.DownloadAnalytics
import com.example.data.model.HealthPingResponse
import com.example.data.model.LiveActivityEvent
import com.example.data.model.OverviewMetrics
import com.example.data.model.RetentionMetrics
import com.example.data.model.SearchQueryMetric
import com.example.data.model.SyncResponse
import com.example.data.model.TechnicalHealthMetrics
import com.example.data.model.UnityMonetizationSummary
import com.example.data.model.UserAnalytics
import com.example.data.model.UserDetailRecord
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class DevicesPayload(
    val devices: List<DeviceMetric> = emptyList(),
    val appVersions: List<AppVersionMetric> = emptyList(),
)

interface NelyticsApiService {
    @GET("api/v1/health")
    suspend fun pingHealth(): HealthPingResponse

    @GET("api/v1/overview")
    suspend fun getOverview(@Query("range") range: String): OverviewMetrics

    @GET("api/v1/users")
    suspend fun getUsers(@Query("range") range: String): UserAnalytics

    @GET("api/v1/users/lookup")
    suspend fun lookupUser(@Query("userId") userId: String): UserDetailRecord

    @GET("api/v1/countries")
    suspend fun getCountries(@Query("range") range: String): List<CountryMetric>

    @GET("api/v1/devices")
    suspend fun getDevices(@Query("range") range: String): DevicesPayload

    @GET("api/v1/live")
    suspend fun getLiveActivity(@Query("limit") limit: Int = 50): List<LiveActivityEvent>

    @GET("api/v1/content")
    suspend fun getContent(
        @Query("range") range: String,
        @Query("country") country: String? = null,
    ): List<ContentPerformanceItem>

    @GET("api/v1/search")
    suspend fun getSearches(@Query("range") range: String): List<SearchQueryMetric>

    @GET("api/v1/downloads")
    suspend fun getDownloads(@Query("range") range: String): DownloadAnalytics

    @GET("api/v1/retention")
    suspend fun getRetention(@Query("range") range: String): RetentionMetrics

    @GET("api/v1/monetization/unity")
    suspend fun getUnityMonetization(@Query("range") range: String): UnityMonetizationSummary

    @GET("api/v1/health/technical")
    suspend fun getTechnicalHealth(@Query("range") range: String): TechnicalHealthMetrics

    @POST("api/v1/sync")
    suspend fun triggerSync(): SyncResponse
}
