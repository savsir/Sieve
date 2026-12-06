package com.savsir.sieve.data.history

import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepository(private val dao: HistoryDao) {
    /** Newest first; a negative [limit] returns every row. */
    fun observe(
        filter: DecisionKind?,
        packageName: String?,
        limit: Int = DEFAULT_LIMIT,
    ): Flow<List<HistoryRecord>> =
        dao.observe(filter?.name, packageName, limit).map { list -> list.map { it.toRecord() } }

    fun countsSince(since: Long): Flow<Map<DecisionKind, Int>> =
        dao.countsSince(since).map { rows -> rows.associate { it.decision to it.c } }

    fun appCountsSince(since: Long): Flow<List<AppDecisionCount>> = dao.appCountsSince(since)

    fun packages(): Flow<List<String>> = dao.observePackages()

    suspend fun insert(snapshot: NotificationSnapshot, d: Decision): Long {
        val level: Level? = (d as? Decision.Prioritize)?.level
        return dao.insert(
            HistoryEntity(
                key = snapshot.key,
                packageName = snapshot.packageName,
                appLabel = snapshot.appLabel,
                title = snapshot.title,
                text = snapshot.text,
                sender = snapshot.sender,
                postedAt = snapshot.postedAt,
                isSms = snapshot.isSms,
                isRedacted = snapshot.isRedacted,
                decision = d.kind,
                level = level,
                matchedRuleIds = d.matchedRuleIds.joinToString(","),
                feedback = null,
            )
        )
    }

    suspend fun setFeedback(id: Long, important: Boolean) = dao.setFeedback(id, important)

    suspend fun setFeedbackFor(key: String, postedAt: Long, important: Boolean) =
        dao.setFeedbackFor(key, postedAt, important)

    suspend fun deleteOlderThan(cutoff: Long) = dao.deleteOlderThan(cutoff)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()

    fun observeNegativeFeedbackCounts(): Flow<Map<Long, Int>> =
        dao.observeNegativeFeedbackRuleIds().map { rows ->
            val counts = HashMap<Long, Int>()
            for (row in rows) {
                for (part in row.split(',')) {
                    val ruleId = part.trim().toLongOrNull() ?: continue
                    counts[ruleId] = (counts[ruleId] ?: 0) + 1
                }
            }
            counts
        }

    companion object {
        const val DEFAULT_LIMIT = 500
        const val NO_LIMIT = -1
    }
}
