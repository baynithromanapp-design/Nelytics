package com.example.ui.components

import com.example.data.model.ExchangeRateConfig
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MetricFormat {
    private val intFormat = NumberFormat.getIntegerInstance(Locale.US)

    fun count(value: Long?): String = if (value == null) "—" else intFormat.format(value)

    fun compactCount(value: Long?): String {
        if (value == null) return "—"
        return when {
            value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 10_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> intFormat.format(value)
        }
    }

    fun percent(value: Double?, decimals: Int = 1): String =
        if (value == null) "—" else String.format(Locale.US, "%.${decimals}f%%", value)

    fun delta(value: Double?): String? {
        if (value == null) return null
        val sign = if (value >= 0) "+" else ""
        return String.format(Locale.US, "%s%.1f%%", sign, value)
    }

    fun usd(value: Double?, decimals: Int = 2): String =
        if (value == null) "—" else String.format(Locale.US, "$%,.${decimals}f", value)

    fun tzsEstimate(usdValue: Double?, rate: ExchangeRateConfig): String {
        if (usdValue == null) return "—"
        return String.format(Locale.US, "TZS %,.0f", usdValue * rate.usdToTzsRate)
    }

    fun currency(usdValue: Double?, showTzs: Boolean, rate: ExchangeRateConfig): String {
        if (showTzs) return tzsEstimate(usdValue, rate)
        val decimals = if (usdValue != null && kotlin.math.abs(usdValue) > 0.0 && kotlin.math.abs(usdValue) < 1.0) 4 else 2
        return usd(usdValue, decimals = decimals)
    }

    fun durationSec(seconds: Long?): String {
        if (seconds == null) return "—"
        val mins = seconds / 60
        val secs = seconds % 60
        return if (mins >= 60) {
            val hrs = mins / 60
            val remMins = mins % 60
            "${hrs}h ${remMins}m"
        } else {
            "${mins}m ${secs}s"
        }
    }

    fun decimal(value: Double?, decimals: Int = 2): String =
        if (value == null) "—" else String.format(Locale.US, "%.${decimals}f", value)

    fun timestamp(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Never synced"
        val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun countryFlag(code: String): String = when (code.uppercase(Locale.US)) {
        "TZ" -> "TZ"
        "KE" -> "KE"
        "UG" -> "UG"
        "RW" -> "RW"
        "NG" -> "NG"
        "ZA" -> "ZA"
        "AF" -> "AF"
        "INTL" -> "GL"
        else -> code.take(2).uppercase(Locale.US)
    }
}
