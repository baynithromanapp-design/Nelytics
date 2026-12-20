package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PayoutRecordEntity::class,
        HarakaPayTransactionEntity::class,
        VisitorHistoryEntity::class,
        NotificationEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class NelyticsDatabase : RoomDatabase() {
    abstract fun payoutDao(): PayoutDao
    abstract fun harakaPayDao(): HarakaPayDao
    abstract fun visitorHistoryDao(): VisitorHistoryDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `visitor_history` (
                        `dateKey` TEXT NOT NULL,
                        `todayUsers` INTEGER,
                        `yesterdayUsers` INTEGER,
                        `last7dUsers` INTEGER,
                        `last30dUsers` INTEGER,
                        `thisYearUsers` INTEGER,
                        `liveAppPeak` INTEGER NOT NULL DEFAULT 0,
                        `liveWebPeak` INTEGER NOT NULL DEFAULT 0,
                        `syncedAtEpochMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`dateKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nelytics_notifications` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventKey` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `amountLabel` TEXT NOT NULL DEFAULT '',
                        `isImportant` INTEGER NOT NULL DEFAULT 0,
                        `isRead` INTEGER NOT NULL DEFAULT 0,
                        `targetRoute` TEXT NOT NULL DEFAULT 'overview',
                        `createdAtEpochMs` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_nelytics_notifications_eventKey` ON `nelytics_notifications` (`eventKey`)",
                )
            }
        }

        @Volatile
        private var instance: NelyticsDatabase? = null

        fun getInstance(context: Context): NelyticsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NelyticsDatabase::class.java,
                    "nelytics_local.db",
                ).addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { instance = it }
            }
    }
}
