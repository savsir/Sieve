package com.savsir.sieve.data.rules

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [RuleEntity::class], version = 1, exportSchema = false)
abstract class RulesDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao

    companion object {
        const val FILE_NAME = "sieve_rules.db"
    }
}
