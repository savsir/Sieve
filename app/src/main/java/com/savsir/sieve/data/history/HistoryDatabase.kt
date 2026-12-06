package com.savsir.sieve.data.history

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HistoryEntity::class, DigestEntity::class, PendingNagEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun digestDao(): DigestDao
    abstract fun nagDao(): NagDao

    companion object {
        const val FILE_NAME = "sieve_history.db"

        /**
         * Removes what was left of score-based levels: the `feedback_weights` table, the `score` column
         * and the PASSED_LOW_SCORE decision. The table is rebuilt because SQLite on older Android
         * versions has no DROP COLUMN.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE feedback_weights")
                db.execSQL("UPDATE history SET decision = 'PASSED' WHERE decision = 'PASSED_LOW_SCORE'")
                db.execSQL(
                    "CREATE TABLE history_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `key` TEXT NOT NULL, " +
                        "packageName TEXT NOT NULL, appLabel TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, " +
                        "sender TEXT, postedAt INTEGER NOT NULL, isSms INTEGER NOT NULL, isRedacted INTEGER NOT NULL, " +
                        "decision TEXT NOT NULL, level TEXT, matchedRuleIds TEXT NOT NULL, feedback INTEGER)"
                )
                val columns = "id, `key`, packageName, appLabel, title, text, sender, postedAt, isSms, isRedacted, " +
                    "decision, level, matchedRuleIds, feedback"
                db.execSQL("INSERT INTO history_new ($columns) SELECT $columns FROM history")
                db.execSQL("DROP TABLE history")
                db.execSQL("ALTER TABLE history_new RENAME TO history")
                // Dropping the old table dropped its indices too.
                db.execSQL("CREATE INDEX index_history_postedAt ON history (postedAt)")
                db.execSQL("CREATE INDEX index_history_packageName ON history (packageName)")
            }
        }

        /** Adds the `digest_queue` and `pending_nags` tables. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `digest_queue` (`key` TEXT NOT NULL, `packageName` TEXT NOT NULL, " +
                        "`appLabel` TEXT NOT NULL, `title` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                        "`postedAt` INTEGER NOT NULL, `queuedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_nags` (`originalKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, " +
                        "`appLabel` TEXT NOT NULL, `title` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                        "`reasonRuleName` TEXT NOT NULL, `reasonPresetId` TEXT, `postedAt` INTEGER NOT NULL, " +
                        "`remainingRepeats` INTEGER NOT NULL, `nextFireAt` INTEGER NOT NULL, PRIMARY KEY(`originalKey`))"
                )
            }
        }
    }
}
