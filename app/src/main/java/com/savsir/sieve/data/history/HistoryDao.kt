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

data class AppDecisionCount(
    val packageName: String,
    val appLabel: String,
    val decision: DecisionKind,
    @ColumnInfo(name = "c") val c: Int,
    /** How many of [c] the user marked as important. */
    val important: Int = 0,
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

    @Query(
        "SELECT packageName, MAX(appLabel) AS appLabel, decision, COUNT(*) AS c, " +
            "SUM(CASE WHEN feedback = 1 THEN 1 ELSE 0 END) AS important FROM history " +
            "WHERE postedAt >= :since GROUP BY packageName, decision"
    )
    fun appCountsSince(since: Long): Flow<List<AppDecisionCount>>

    @Query("SELECT DISTINCT packageName FROM history ORDER BY packageName")
    fun observePackages(): Flow<List<String>>

    @Query("UPDATE history SET feedback = :important WHERE id = :id")
    suspend fun setFeedback(id: Long, important: Boolean)

    /** Marks the row(s) for one posting of a notification; used when the row id is not known yet. */
    @Query("UPDATE history SET feedback = :important WHERE `key` = :key AND postedAt = :postedAt")
    suspend fun setFeedbackFor(key: String, postedAt: Long, important: Boolean)

    @Query("DELETE FROM history WHERE postedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history")
    suspend fun deleteAll()

    @Query("SELECT matchedRuleIds FROM history WHERE feedback = 0 AND matchedRuleIds != ''")
    fun observeNegativeFeedbackRuleIds(): Flow<List<String>>
}
