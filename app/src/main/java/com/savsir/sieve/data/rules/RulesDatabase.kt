package com.savsir.sieve.data.rules

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [RuleEntity::class], version = 4, exportSchema = false)
abstract class RulesDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao

    companion object {
        const val FILE_NAME = "sieve_rules.db"

        /** Adds the optional minimum amount of a rule. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rules ADD COLUMN minAmount INTEGER")
            }
        }

        /**
         * Drops the score columns `weight` and `pinnedCritical`. The table is rebuilt because SQLite
         * on older Android versions has no DROP COLUMN.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE rules_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                        "enabled INTEGER NOT NULL, `action` TEXT NOT NULL, level TEXT, throttleWindowMs INTEGER, " +
                        "source TEXT NOT NULL, presetId TEXT, hitCount INTEGER NOT NULL, lastHitAt INTEGER, " +
                        "requiresAmount INTEGER NOT NULL, minAmount INTEGER, requiresRedacted INTEGER NOT NULL, " +
                        "packages TEXT NOT NULL, title TEXT, text TEXT, sender TEXT, timeWindow TEXT)"
                )
                // Keeps ids of deleted rules from being reused: history rows still refer to them.
                db.execSQL(
                    "INSERT INTO sqlite_sequence (name, seq) " +
                        "SELECT 'rules_new', seq FROM sqlite_sequence WHERE name = 'rules'"
                )
                val columns = "id, name, enabled, `action`, level, throttleWindowMs, source, presetId, hitCount, " +
                    "lastHitAt, requiresAmount, minAmount, requiresRedacted, packages, title, text, sender, timeWindow"
                db.execSQL("INSERT INTO rules_new ($columns) SELECT $columns FROM rules")
                db.execSQL("DROP TABLE rules")
                db.execSQL("ALTER TABLE rules_new RENAME TO rules")
            }
        }

        /** Adds [RuleEntity.anyText], [RuleEntity.exclude], and [RuleEntity.throttlePerApp]. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rules ADD COLUMN anyText TEXT")
                db.execSQL("ALTER TABLE rules ADD COLUMN exclude TEXT")
                db.execSQL("ALTER TABLE rules ADD COLUMN throttlePerApp INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
