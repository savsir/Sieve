package com.savsir.sieve.data.history

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.savsir.sieve.core.model.DecisionKind
import kotlinx.coroutines.flow.Flow

data class DecisionCount(
    val decision: DecisionKind,
    @ColumnInfo(name = "c") val c: Int,
)

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entity: HistoryEntity): Long

    /** [decision] is a DecisionKind name or null for all; [packageName] null for all; negative [limit] for no limit. */
    @Query(
        "SELECT * FROM history WHERE (:decision IS NULL OR decision = :decision) " +
            "AND (:packageName IS NULL OR packageName = :packageName) ORDER BY postedAt DESC, id DESC LIMIT :limit"
    )
    fun observe(decision: String?, packageName: String?, limit: Int): Flow<List<HistoryEntity>>

    @Query("SELECT decision, COUNT(*) AS c FROM history WHERE postedAt >= :since GROUP BY decision")
    fun countsSince(since: Long): Flow<List<DecisionCount>>

    @Query("SELECT DISTINCT packageName FROM history ORDER BY packageName")
    fun observePackages(): Flow<List<String>>

    @Query("UPDATE history SET feedback = :important WHERE id = :id")
    suspend fun setFeedback(id: Long, important: Boolean)

    /** Marks the row(s) for one posting of a notification; used when the row id is not known yet. */
    @Query("UPDATE history SET feedback = :important WHERE `key` = :key AND postedAt = :postedAt")
    suspend fun setFeedbackFor(key: String, postedAt: Long, important: Boolean)

    @Query("DELETE FROM history WHERE postedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}
