# Nelytics Setup & NeliPlay Integration Guide

## 1. Separate App Identity
- **Nelytics (Admin App):** `com.neliplay.nelytics`
- **NeliPlay (Monitored App — Do Not Modify Design/UX):** `com.nelitv.app`
- Keep Nelytics' Firebase project separate from NeliPlay's existing `google-services.json`. Never overwrite NeliPlay's production Firebase configuration.

## 2. Backend Security Architecture
Never place these secrets inside the Android APK:
- Unity Monetization Stats API key
- Firebase Admin SDK service account JSON
- GA4 Data API service account JSON

Deploy `/backend` behind HTTPS (Cloud Run, Fly.io, Railway, or VPS + TLS), configure the variables in `/backend/.env.example`, and enter only your **HTTPS Base URL** and **Admin Bearer Token** inside **Nelytics → Settings → Secure Backend API**.

## 3. Unity Ads Configuration (Active Provider)
- Game ID: `800534255`
- Organization Core ID: `11270749429576`
- Rewarded Placement: `BP_Rewarded_Android`
- Interstitial Placement: `BP_Interstitial_Android`
- Banner Placement: `BP_Banner_Android`
- **Currency:** USD is source of truth. Converted TZS values are clearly labeled **ESTIMATES** using the owner-stored FX rate, date, and source.
- **Payout Ledger:** Use **Unity Ads → Payouts** inside Nelytics to record real bank transfers.

## 4. Minimal NeliPlay (`com.nelitv.app`) Analytics Instrumentation
Only add lightweight event logging without changing NeliPlay's navigation, player, search, downloads, TMDB, APIs, auth, or Unity Ads integration:
- `session_heartbeat` (every 60–120s while foregrounded; 5-min inactivity threshold defines online users)
- `auth_login_success` (records `internal_user_id` + server timestamp to compute deduplicated unique login users vs total login events)
- `content_open`, `playback_start`, `playback_pause`, `playback_resume`, `playback_milestone` (`25|50|75|100`), `playback_complete`, `playback_abandon`, `playback_error` (params: `content_id`, `tmdb_id`, `content_type`, `title`, `language`, `watch_duration_sec`)
- `search_query`, `search_zero_results`, `search_result_click`
- `download_attempt`, `download_success`, `download_failed`, `download_cancelled`, `download_rewarded_unlock`

## 5. Future Expansion (Not Implemented in Phase 1)
Modular contracts are stubbed in `FuturePlatformContracts.kt` for:
- NeliPlay Website Analytics
- Adsterra Monetization API
- Unified Android + Website Dashboard
