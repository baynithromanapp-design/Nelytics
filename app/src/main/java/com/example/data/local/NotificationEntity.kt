package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "nelytics_notifications",
    indices = [Index(value = ["eventKey"], unique = true)],
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventKey: String,
    val category: String, // "harakapay", "revenue", "audience"
    val title: String,
    val body: String,
    val amountLabel: String = "",
    val isImportant: Boolean = false,
    val isRead: Boolean = false,
    val targetRoute: String = "overview",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Dao
interface NotificationDao {
    @Query("SELECT * FROM nelytics_notifications ORDER BY createdAtEpochMs DESC LIMIT 200")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM nelytics_notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: NotificationEntity): Long

    @Query("UPDATE nelytics_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE nelytics_notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM nelytics_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM nelytics_notifications")
    suspend fun clearAll()

    @Query("DELETE FROM nelytics_notifications WHERE eventKey LIKE 'users_%'")
    suspend fun deleteLegacyFakeGrowthAlerts()

    @Query("SELECT * FROM nelytics_notifications WHERE isRead = 0 AND isImportant = 1 ORDER BY createdAtEpochMs DESC LIMIT 10")
    suspend fun getUnreadImportant(): List<NotificationEntity>

    @Query("SELECT * FROM nelytics_notifications WHERE isRead = 0 ORDER BY createdAtEpochMs DESC LIMIT 15")
    suspend fun getAllUnread(): List<NotificationEntity>
}
