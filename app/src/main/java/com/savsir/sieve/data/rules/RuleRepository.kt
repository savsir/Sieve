package com.savsir.sieve.data.rules

import com.savsir.sieve.core.model.Rule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RuleRepository(private val dao: RuleDao) {
    val rules: Flow<List<Rule>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    suspend fun upsert(rule: Rule): Long = dao.upsert(rule.toEntity())

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)

    suspend fun recordHits(ids: List<Long>, at: Long) {
        if (ids.isEmpty()) return
        dao.recordHits(ids, at)
    }

    /** See [com.savsir.sieve.core.presets.PresetUpgrades]. */
    suspend fun upgradePresets(): Int = dao.upgradePresets()

    /** Dedupes [incoming] against the current rules, inserts the rest (one transaction) and returns the count. */
    suspend fun importRules(incoming: List<Rule>): Int = dao.importDeduped(incoming)
}
