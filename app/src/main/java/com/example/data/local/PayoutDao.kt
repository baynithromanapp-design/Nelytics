package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PayoutDao {
    @Query("SELECT * FROM payout_records ORDER BY paymentDateIso DESC, id DESC")
    fun observeAll(): Flow<List<PayoutRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PayoutRecordEntity): Long

    @Update
    suspend fun update(record: PayoutRecordEntity)

    @Delete
    suspend fun delete(record: PayoutRecordEntity)
}
