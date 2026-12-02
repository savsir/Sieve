package com.savsir.sieve.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Unused since levels stopped being score-based; kept so the schema needs no migration. */
@Entity(tableName = "feedback_weights")
data class FeedbackWeightEntity(
    @PrimaryKey val key: String,
    val adjustment: Int,
)
