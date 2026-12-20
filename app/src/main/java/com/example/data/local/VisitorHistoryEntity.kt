package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local phone storage (Room SQLite) for real GA4 daily & period visitor snapshots.
 * Keeps real synced history permanently on-device even if GA4 hits HTTP 429 or offline.
 */
@Entity(tableName = "visitor_history")
data class VisitorHistoryEntity(
    @PrimaryKey val dateKey: String, // e.g. "2026-12-20"
    val todayUsers: Long? = null,
    val yesterdayUsers: Long? = null,
    val last7dUsers: Long? = null,
    val last30dUsers: Long? = null,
    val thisYearUsers: Long? = null,
    val liveAppPeak: Long = 0L,
    val liveWebPeak: Long = 0L,
    val syncedAtEpochMs: Long = 0L,
)

@Dao
interface VisitorHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: VisitorHistoryEntity)

    @Query("SELECT * FROM visitor_history ORDER BY syncedAtEpochMs DESC LIMIT 1")
    suspend fun getLatest(): VisitorHistoryEntity?

    @Query("SELECT * FROM visitor_history ORDER BY dateKey DESC LIMIT 90")
    fun observeRecent(): Flow<List<VisitorHistoryEntity>>
}
