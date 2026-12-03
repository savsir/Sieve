package com.savsir.sieve.data.rules

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [RuleEntity::class], version = 2, exportSchema = false)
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
    }
}
