package com.savsir.sieve.data.rules

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.savsir.sieve.core.io.RuleJsonCodec
import com.savsir.sieve.core.model.Rule
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RuleDao {
    @Query("SELECT * FROM rules ORDER BY id")
    abstract fun observeAll(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules ORDER BY id")
    abstract suspend fun getAll(): List<RuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(entity: RuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(entities: List<RuleEntity>)

    @Query("DELETE FROM rules WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("UPDATE rules SET enabled = :enabled WHERE id = :id")
    abstract suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE rules SET hitCount = hitCount + 1, lastHitAt = :at WHERE id IN (:ids)")
    abstract suspend fun recordHits(ids: List<Long>, at: Long)

    /** Reads the current rules, dedupes [incoming] against them and inserts the rest atomically. */
    @Transaction
    open suspend fun importDeduped(incoming: List<Rule>): Int {
        val existing = getAll().map { it.toModel() }
        val fresh = RuleJsonCodec.dedupe(existing, incoming)
        if (fresh.isNotEmpty()) insertAll(fresh.map { it.copy(id = 0).toEntity() })
        return fresh.size
    }
}
