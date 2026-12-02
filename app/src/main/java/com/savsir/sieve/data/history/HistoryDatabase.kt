package com.savsir.sieve.data.history

import androidx.room.Database
import androidx.room.RoomDatabase

/** [FeedbackWeightEntity] is no longer used but stays listed so the schema needs no migration. */
@Database(entities = [HistoryEntity::class, FeedbackWeightEntity::class], version = 1, exportSchema = false)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        const val FILE_NAME = "sieve_history.db"
    }
}
