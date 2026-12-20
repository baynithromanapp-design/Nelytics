package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "harakapay_transactions")
data class HarakaPayTransactionEntity(
    @PrimaryKey val orderId: String,
    val status: String, // "completed", "pending", "failed"
    val amountTzs: Double,
    val netAmountTzs: Double,
    val feeAmountTzs: Double,
    val phoneMasked: String = "",
    val description: String = "",
    val countryCode: String = "TZ",
    val createdAtIso: String = "",
    val completedAtIso: String = "",
    val completedEpochMs: Long = 0L,
    val syncedAtEpochMs: Long = System.currentTimeMillis(),
)

@Dao
interface HarakaPayDao {
    @Query("SELECT * FROM harakapay_transactions WHERE LOWER(status) = 'completed' ORDER BY completedEpochMs DESC, syncedAtEpochMs DESC")
    fun observeCompleted(): Flow<List<HarakaPayTransactionEntity>>

    @Query("SELECT * FROM harakapay_transactions ORDER BY syncedAtEpochMs DESC")
    fun observeAll(): Flow<List<HarakaPayTransactionEntity>>

    @Query("SELECT * FROM harakapay_transactions WHERE LOWER(status) = 'completed' ORDER BY completedEpochMs DESC, syncedAtEpochMs DESC")
    suspend fun getCompleted(): List<HarakaPayTransactionEntity>

    @Query("SELECT * FROM harakapay_transactions WHERE LOWER(status) != 'completed' AND LOWER(status) != 'failed'")
    suspend fun getPending(): List<HarakaPayTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HarakaPayTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HarakaPayTransactionEntity>)

    @Query("DELETE FROM harakapay_transactions WHERE orderId = :orderId")
    suspend fun deleteByOrderId(orderId: String)
}
