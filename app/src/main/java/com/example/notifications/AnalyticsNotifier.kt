package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationEntity
import com.example.data.local.SettingsStore
import com.example.data.model.DashboardSnapshot
import com.example.data.model.DateRangeFilter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FloatingBannerEvent(
    val id: Long = System.currentTimeMillis(),
    val category: String, // "harakapay", "revenue", "audience"
    val title: String,
    val body: String,
    val amountLabel: String = "",
    val targetRoute: String = "notifications",
    val durationSeconds: Int = 3,
)

object AnalyticsNotifier {

    const val CHANNEL_HARAKAPAY = "nelytics_harakapay_alerts"
    const val CHANNEL_EARNINGS = "nelytics_earnings_alerts"
    const val CHANNEL_ANALYTICS = "nelytics_growth_alerts"
    const val CHANNEL_SILENT = "nelytics_silent_alerts"

    private const val GROUP_KEY_NELYTICS = "com.neliplay.nelytics.ALERTS"
    private const val NOTIF_SUMMARY_ID = 4100
    private const val NOTIF_EARNINGS_ID = 4101
    private const val NOTIF_USERS_ID = 4102
    private const val NOTIF_REGISTERED_ID = 4103
    private const val NOTIF_HARAKAPAY_BAL_ID = 4104
    private const val NOTIF_HARAKAPAY_TX_ID = 4105
    private const val NOTIF_ADSTERRA_ID = 4106
    private const val NOTIF_ACTIVE_SPIKE_ID = 4107
    private const val NOTIF_PREVIEW_ID = 4199

    private val _floatingBanner = MutableSharedFlow<FloatingBannerEvent>(extraBufferCapacity = 8)
    val floatingBanner: SharedFlow<FloatingBannerEvent> = _floatingBanner.asSharedFlow()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val harakaPayChannel = NotificationChannel(
            CHANNEL_HARAKAPAY,
            "HarakaPay Payments (TZ)",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Instant alerts for completed HarakaPay mobile money payments & balance increases"
            enableLights(true)
            lightColor = 0xFF1ED760.toInt()
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val earningsChannel = NotificationChannel(
            CHANNEL_EARNINGS,
            "Revenue & Ad Earnings",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts when Unity Ads or Adsterra earnings increase or hit milestones"
            enableLights(true)
            lightColor = 0xFF1ED760.toInt()
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val growthChannel = NotificationChannel(
            CHANNEL_ANALYTICS,
            "Audience & Growth",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when new users register or active audience grows"
            enableLights(true)
            lightColor = 0xFF22C1FF.toInt()
        }

        val silentChannel = NotificationChannel(
            CHANNEL_SILENT,
            "Silent Analytics Updates",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Quiet notifications without sound"
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannel(harakaPayChannel)
        manager.createNotificationChannel(earningsChannel)
        manager.createNotificationChannel(growthChannel)
        manager.createNotificationChannel(silentChannel)
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    suspend fun evaluateAndNotify(
        context: Context,
        settingsStore: SettingsStore,
        snapshot: DashboardSnapshot,
        notificationDao: NotificationDao? = null,
        usdToTzsRate: Double = 2620.0,
    ) {
        ensureChannels(context)
        val prefs = settingsStore.getNotificationPrefs()
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val prev = settingsStore.getAlertBaseline()
        val isNewDay = prev.dateKey != todayKey
        val nowMs = System.currentTimeMillis()
        val rate = usdToTzsRate.coerceAtLeast(1.0)

        var updated = if (isNewDay) {
            // Silently reset daily counters on a new day so stale yesterday values never fire fake spikes
            prev.copy(
                dateKey = todayKey,
                earningsTodayUsd = -1.0,
                adsterraTodayUsd = -1.0,
                todayVisitors = -1L,
                todayViews = -1L,
            )
        } else {
            prev.copy(dateKey = todayKey)
        }

        // Helper to persist + dispatch each alert consistently
        suspend fun emitAlert(
            eventKey: String,
            category: String,
            notifId: Int,
            title: String,
            body: String,
            amountLabel: String = "",
            isImportant: Boolean = false,
            targetRoute: String = "overview",
        ) {
            if (!prefs.enabled) return
            val categoryAllowed = when (category) {
                "harakapay" -> prefs.harakaPayEnabled
                "revenue" -> prefs.revenueEnabled
                "audience" -> prefs.audienceEnabled
                else -> true
            }
            if (!categoryAllowed) return

            // Persist in Room In-App Notification Center with deduplication by eventKey
            val insertedRowId = if (prefs.inAppCenterEnabled && notificationDao != null) {
                notificationDao.insertIgnore(
                    NotificationEntity(
                        eventKey = eventKey,
                        category = category,
                        title = title,
                        body = body,
                        amountLabel = amountLabel,
                        isImportant = isImportant,
                        isRead = false,
                        targetRoute = targetRoute,
                        createdAtEpochMs = nowMs,
                    ),
                )
            } else {
                1L
            }
            // If row already existed in DB (-1L), skip duplicate push/banner!
            if (insertedRowId == -1L) return

            if (prefs.floatingBannerEnabled) {
                _floatingBanner.tryEmit(
                    FloatingBannerEvent(
                        id = nowMs + notifId,
                        category = category,
                        title = title,
                        body = body,
                        amountLabel = amountLabel,
                        targetRoute = targetRoute,
                        durationSeconds = prefs.bannerDurationSeconds,
                    ),
                )
            }

            if (prefs.panelEnabled || prefs.lockScreenEnabled) {
                val channelId = when {
                    prefs.soundMode == "silent" -> CHANNEL_SILENT
                    prefs.soundMode == "smart" && !isImportant -> CHANNEL_SILENT
                    category == "harakapay" -> CHANNEL_HARAKAPAY
                    category == "revenue" -> CHANNEL_EARNINGS
                    else -> CHANNEL_ANALYTICS
                }
                showSystemNotification(
                    context = context,
                    channelId = channelId,
                    notifId = notifId,
                    title = title,
                    body = body,
                    isImportant = isImportant,
                    lockScreenVisible = prefs.lockScreenEnabled,
                    groupingMode = prefs.groupingMode,
                    silent = channelId == CHANNEL_SILENT,
                )
            }
        }

        // 1) HARAKAPAY — Combined Wallet + Float balance increase (TZ)
        val hp = snapshot.harakaPay
        val combinedHpBal = if (hp.walletBalanceTzs != null || hp.floatBalanceTzs != null) {
            (hp.walletBalanceTzs ?: 0.0) + (hp.floatBalanceTzs ?: 0.0)
        } else null

        if (combinedHpBal != null) {
            if (prev.harakaPayTotalBalanceTzs >= 0.0 && combinedHpBal > prev.harakaPayTotalBalanceTzs + 1.0) {
                val deltaTzs = combinedHpBal - prev.harakaPayTotalBalanceTzs
                val deltaUsd = deltaTzs / rate
                val totalUsd = combinedHpBal / rate
                emitAlert(
                    eventKey = "hp_bal_${todayKey}_${combinedHpBal.toLong()}",
                    category = "harakapay",
                    notifId = NOTIF_HARAKAPAY_BAL_ID,
                    title = "HarakaPay Payment Received",
                    body = "+TZS %,.0f (~$%.2f USD) • Total Wallet+Float: TZS %,.0f (~$%.2f)".format(
                        Locale.US, deltaTzs, deltaUsd, combinedHpBal, totalUsd,
                    ),
                    amountLabel = "+TZS %,.0f".format(Locale.US, deltaTzs),
                    isImportant = true,
                    targetRoute = "harakapay",
                )
            }
            updated = updated.copy(harakaPayTotalBalanceTzs = combinedHpBal)
        }

        // 2) HARAKAPAY — Newly completed transactions (strictly completed only)
        if (hp.completedTransactions.isNotEmpty()) {
            val latestCompleted = hp.completedTransactions.take(3)
            if (prev.harakaPayCompletedCount >= 0 && hp.completedCount > prev.harakaPayCompletedCount) {
                latestCompleted.forEachIndexed { idx, tx ->
                    val usdEst = tx.amountTzs / rate
                    emitAlert(
                        eventKey = "hp_tx_${tx.orderId}",
                        category = "harakapay",
                        notifId = NOTIF_HARAKAPAY_TX_ID + idx,
                        title = "HarakaPay Completed • TZS %,.0f".format(Locale.US, tx.amountTzs),
                        body = "Order ${tx.orderId} completed (~$%.2f USD) • Net: TZS %,.0f".format(
                            Locale.US, usdEst, tx.netAmountTzs,
                        ),
                        amountLabel = "TZS %,.0f".format(Locale.US, tx.amountTzs),
                        isImportant = true,
                        targetRoute = "harakapay",
                    )
                }
            }
            updated = updated.copy(harakaPayCompletedCount = hp.completedCount)
        }

        // 3) Unity Ads Earnings increase (same-day fresh delta only — never fake rollover)
        val earningsToday = snapshot.unity.revenueTodayUsd
        if (earningsToday != null) {
            val prevEarnings = if (isNewDay) -1.0 else prev.earningsTodayUsd
            if (prevEarnings >= 0.0 && earningsToday > prevEarnings + 0.004) {
                val delta = earningsToday - prevEarnings
                emitAlert(
                    eventKey = "unity_${todayKey}_${String.format(Locale.US, "%.2f", earningsToday)}",
                    category = "revenue",
                    notifId = NOTIF_EARNINGS_ID,
                    title = "Unity Revenue Up +$${String.format(Locale.US, "%.2f", delta)}",
                    body = "Today's NeliPlay Unity earnings reached $${String.format(Locale.US, "%.2f", earningsToday)} USD.",
                    amountLabel = "+$${String.format(Locale.US, "%.2f", delta)}",
                    isImportant = true,
                    targetRoute = "revenue",
                )
            }
            updated = updated.copy(earningsTodayUsd = earningsToday)
        }

        // 4) Adsterra Earnings increase (same-day fresh delta only — never fake rollover)
        val adsterraToday = snapshot.adsterra.revenueTodayUsd
        if (adsterraToday != null) {
            val prevAdsterra = if (isNewDay) -1.0 else prev.adsterraTodayUsd
            if (prevAdsterra >= 0.0 && adsterraToday > prevAdsterra + 0.004) {
                val delta = adsterraToday - prevAdsterra
                emitAlert(
                    eventKey = "adsterra_${todayKey}_${String.format(Locale.US, "%.2f", adsterraToday)}",
                    category = "revenue",
                    notifId = NOTIF_ADSTERRA_ID,
                    title = "Adsterra Revenue Up +$${String.format(Locale.US, "%.2f", delta)}",
                    body = "Today's NeliPlay Web Adsterra earnings reached $${String.format(Locale.US, "%.2f", adsterraToday)} USD.",
                    amountLabel = "+$${String.format(Locale.US, "%.2f", delta)}",
                    isImportant = true,
                    targetRoute = "revenue",
                )
            }
            updated = updated.copy(adsterraTodayUsd = adsterraToday)
        }

        // 5) Real Registered Accounts increase (Firebase Auth — independent of date range filter)
        val registeredUsers = snapshot.overview.totalRegisteredUsers
        if (registeredUsers != null) {
            if (prev.registeredUsers >= 0L && registeredUsers > prev.registeredUsers) {
                val delta = registeredUsers - prev.registeredUsers
                emitAlert(
                    eventKey = "reg_${todayKey}_$registeredUsers",
                    category = "audience",
                    notifId = NOTIF_REGISTERED_ID,
                    title = "+$delta New Account Registered",
                    body = "Firebase Auth total: %,d registered NeliPlay accounts.".format(Locale.US, registeredUsers),
                    amountLabel = "+$delta",
                    isImportant = delta >= 1L,
                    targetRoute = "users",
                )
            }
            updated = updated.copy(registeredUsers = registeredUsers)
        }

        // 6) Real GA4 Unique Visitors TODAY (independent of selected date range — eliminates fake filter-switch spikes!)
        val todayVisitors = snapshot.visitorPeriods.todayUsers
        val activeNow = snapshot.overview.currentlyActiveUsers
        if (todayVisitors != null && todayVisitors >= 0L) {
            val prevVisitors = if (isNewDay) -1L else prev.todayVisitors
            if (prevVisitors >= 0L && todayVisitors > prevVisitors) {
                val delta = todayVisitors - prevVisitors
                val activeNote = if (activeNow != null && activeNow > 0L) " • $activeNow online now" else ""
                emitAlert(
                    eventKey = "today_visitors_${todayKey}_$todayVisitors",
                    category = "audience",
                    notifId = NOTIF_USERS_ID,
                    title = "+$delta Real Visitor${if (delta == 1L) "" else "s"} Today",
                    body = "GA4 today: %,d unique visitor${if (todayVisitors == 1L) "" else "s"}$activeNote".format(Locale.US, todayVisitors),
                    amountLabel = "+$delta",
                    isImportant = delta >= 5L,
                    targetRoute = "live",
                )
            }
            updated = updated.copy(todayVisitors = todayVisitors)
        }

        // 7) Real Content Engagement / Views TODAY (only checked on DateRangeFilter.TODAY so ranges never cross-compare)
        if (snapshot.range == DateRangeFilter.TODAY &&
            (snapshot.overview.totalContentViews != null || snapshot.website.pageViews != null)
        ) {
            val todayViews = (snapshot.overview.totalContentViews ?: 0L) + (snapshot.website.pageViews ?: 0L)
            val prevViews = if (isNewDay) -1L else prev.todayViews
            if (prevViews >= 0L && todayViews >= prevViews + 5L) {
                val delta = todayViews - prevViews
                val topTitle = snapshot.website.topPages.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    ?: snapshot.content.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                val topNote = topTitle?.let { " • Top: ${it.take(36)}" }.orEmpty()
                emitAlert(
                    eventKey = "today_views_${todayKey}_${todayViews / 5L}",
                    category = "audience",
                    notifId = NOTIF_USERS_ID + 10,
                    title = "+$delta Real Views Today",
                    body = "App & Web engagement hit %,d views today$topNote".format(Locale.US, todayViews),
                    amountLabel = "+$delta views",
                    isImportant = delta >= 20L,
                    targetRoute = "live",
                )
            }
            updated = updated.copy(todayViews = todayViews)
        }

        // 8) Real Live Online Users Spike (GA4 Realtime — shows actual active screen/title)
        if (activeNow != null) {
            if (prev.activeNow >= 0L && activeNow > 0L && activeNow >= prev.activeNow + 2L) {
                val topLive = snapshot.liveEvents.firstOrNull { it.activeUsersCount > 0L }
                val liveDetail = topLive?.let { " • Watching: ${it.title.take(32)}" }.orEmpty()
                emitAlert(
                    eventKey = "live_${todayKey}_${nowMs / 600_000L}_$activeNow",
                    category = "audience",
                    notifId = NOTIF_ACTIVE_SPIKE_ID,
                    title = "$activeNow Active Users Online Now",
                    body = "GA4 live rose from ${prev.activeNow} to $activeNow$liveDetail.",
                    amountLabel = "$activeNow live",
                    isImportant = activeNow >= 5L,
                    targetRoute = "live",
                )
            }
            updated = updated.copy(activeNow = activeNow)
        }

        settingsStore.saveAlertBaseline(updated)
    }

    /**
     * Triggers a clearly labeled preview notification so owner can verify sound,
     * floating banner duration, lock screen visibility & HarakaPay style without
     * polluting real earnings or HarakaPay transaction records.
     */
    fun triggerPreviewNotification(
        context: Context,
        prefs: SettingsStore.NotificationPrefs,
        isHarakaPay: Boolean = true,
    ) {
        ensureChannels(context)
        val title = if (isHarakaPay) "Preview • HarakaPay Alert" else "Preview • Nelytics Revenue"
        val body = if (isHarakaPay) {
            "Sample banner: completed TZ payments & balance changes will appear here."
        } else {
            "Sample banner: Unity Ads, Adsterra & audience updates are active."
        }
        if (prefs.floatingBannerEnabled) {
            _floatingBanner.tryEmit(
                FloatingBannerEvent(
                    category = if (isHarakaPay) "harakapay" else "revenue",
                    title = title,
                    body = body,
                    amountLabel = "Preview",
                    targetRoute = if (isHarakaPay) "harakapay" else "revenue",
                    durationSeconds = prefs.bannerDurationSeconds,
                ),
            )
        }
        if (prefs.panelEnabled || prefs.lockScreenEnabled) {
            val ch = when {
                prefs.soundMode == "silent" -> CHANNEL_SILENT
                isHarakaPay -> CHANNEL_HARAKAPAY
                else -> CHANNEL_EARNINGS
            }
            showSystemNotification(
                context = context,
                channelId = ch,
                notifId = NOTIF_PREVIEW_ID,
                title = title,
                body = body,
                isImportant = true,
                lockScreenVisible = prefs.lockScreenEnabled,
                groupingMode = prefs.groupingMode,
                silent = ch == CHANNEL_SILENT,
            )
        }
    }

    suspend fun restoreAfterReboot(
        context: Context,
        settingsStore: SettingsStore,
        notificationDao: NotificationDao,
    ) {
        ensureChannels(context)
        val prefs = settingsStore.getNotificationPrefs()
        if (!prefs.enabled || prefs.rebootMode == "none") return

        val items = when (prefs.rebootMode) {
            "all_unread" -> notificationDao.getAllUnread()
            else -> notificationDao.getUnreadImportant()
        }
        items.forEachIndexed { idx, item ->
            val ch = when {
                prefs.soundMode == "silent" -> CHANNEL_SILENT
                item.category == "harakapay" -> CHANNEL_HARAKAPAY
                item.category == "revenue" -> CHANNEL_EARNINGS
                else -> CHANNEL_ANALYTICS
            }
            showSystemNotification(
                context = context,
                channelId = ch,
                notifId = 4300 + idx,
                title = item.title,
                body = item.body,
                isImportant = item.isImportant,
                lockScreenVisible = prefs.lockScreenEnabled,
                groupingMode = "grouped",
                silent = true, // Always quiet on reboot restore
            )
        }
    }

    private fun showSystemNotification(
        context: Context,
        channelId: String,
        notifId: Int,
        title: String,
        body: String,
        isImportant: Boolean,
        lockScreenVisible: Boolean,
        groupingMode: String,
        silent: Boolean,
    ) {
        if (!hasPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, notifId, intent, piFlags)

        val priority = when {
            silent -> NotificationCompat.PRIORITY_LOW
            isImportant -> NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }
        val visibility = if (lockScreenVisible) {
            NotificationCompat.VISIBILITY_PUBLIC
        } else {
            NotificationCompat.VISIBILITY_SECRET
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(0xFF1ED760.toInt())
            .setPriority(priority)
            .setVisibility(visibility)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (silent) builder.setSilent(true)
        if (groupingMode == "grouped" || groupingMode == "summary") {
            builder.setGroup(GROUP_KEY_NELYTICS)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(
                if (groupingMode == "summary") NOTIF_SUMMARY_ID else notifId,
                if (groupingMode == "summary") {
                    builder
                        .setGroupSummary(true)
                        .setContentTitle("Nelytics Updates")
                        .setContentText(title)
                        .build()
                } else {
                    builder.build()
                },
            )
            if (groupingMode == "grouped") {
                val summary = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Nelytics")
                    .setContentText("New revenue, HarakaPay & audience alerts")
                    .setColor(0xFF1ED760.toInt())
                    .setGroup(GROUP_KEY_NELYTICS)
                    .setGroupSummary(true)
                    .setSilent(true)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()
                NotificationManagerCompat.from(context).notify(NOTIF_SUMMARY_ID, summary)
            }
        }
    }
}
