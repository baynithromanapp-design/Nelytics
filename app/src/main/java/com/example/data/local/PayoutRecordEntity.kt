package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PayoutStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid"),
    PARTIAL("Partial"),
    HOLD("On Hold"),
}

@Entity(tableName = "payout_records")
data class PayoutRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val provider: String = "Unity Ads",
    val periodLabel: String,
    val reportedRevenueUsd: Double,
    val receivedAmountUsd: Double,
    val receivedAmountTzs: Double? = null,
    val paymentDateIso: String,
    val status: String = PayoutStatus.PENDING.name,
    val referenceCode: String = "",
    val notes: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    val differenceUsd: Double get() = reportedRevenueUsd - receivedAmountUsd
    val payoutStatus: PayoutStatus get() = PayoutStatus.entries.firstOrNull { it.name == status } ?: PayoutStatus.PENDING
}
