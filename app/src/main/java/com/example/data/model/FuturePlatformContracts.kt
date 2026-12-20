package com.example.data.model

/**
 * Modular contracts prepared for future expansion.
 * Phase 1 implements only NeliPlay Android App Analytics and Unity Ads.
 * Website Analytics and Adsterra are deliberately NOT implemented yet.
 */
enum class AnalyticsPlatformType(val label: String, val implemented: Boolean) {
    ANDROID_APP("NeliPlay Android App", implemented = true),
    WEBSITE("NeliPlay Website (Planned)", implemented = false),
}

enum class AdProviderType(val label: String, val implemented: Boolean) {
    UNITY_ADS("Unity Ads", implemented = true),
    ADSTERRA("Adsterra (Planned)", implemented = false),
}

interface AnalyticsPlatformSource {
    val platformType: AnalyticsPlatformType
    val isEnabled: Boolean
}

interface AdProviderSource {
    val providerType: AdProviderType
    val isEnabled: Boolean
}

data class FutureIntegrationRoadmapItem(
    val title: String,
    val subtitle: String,
    val phaseLabel: String,
    val active: Boolean,
)

object FutureRoadmap {
    val items = listOf(
        FutureIntegrationRoadmapItem(
            title = "NeliPlay Android App",
            subtitle = "com.nelitv.app • Users, Content, Search, Downloads, Live Monitor",
            phaseLabel = "ACTIVE PHASE",
            active = true,
        ),
        FutureIntegrationRoadmapItem(
            title = "Unity Ads Monetization",
            subtitle = "Game ${UnityConfig.GAME_ID} • Rewarded, Interstitial, Banner",
            phaseLabel = "ACTIVE PHASE",
            active = true,
        ),
        FutureIntegrationRoadmapItem(
            title = "NeliPlay Website Analytics",
            subtitle = "Modular source contract ready — not implemented in this phase",
            phaseLabel = "FUTURE",
            active = false,
        ),
        FutureIntegrationRoadmapItem(
            title = "Adsterra Monetization API",
            subtitle = "Additional ad provider interface stubbed — not implemented",
            phaseLabel = "FUTURE",
            active = false,
        ),
        FutureIntegrationRoadmapItem(
            title = "Unified Web + Android Dashboard",
            subtitle = "Cross-platform rollup reserved for post-launch expansion",
            phaseLabel = "FUTURE",
            active = false,
        ),
    )
}
