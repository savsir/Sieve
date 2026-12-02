package com.savsir.sieve.ui.rules

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleSort
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.data.AppContainer
import java.text.Collator
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RuleSection { FINANCE_SECURITY, NOISE, MINE }

fun sectionOf(rule: Rule): RuleSection {
    val id = rule.presetId
    if (rule.source == RuleSource.PRESET && id != null) {
        if (id.startsWith("fin.") || id.startsWith("sec.")) return RuleSection.FINANCE_SECURITY
        if (id.startsWith("noise.")) return RuleSection.NOISE
    }
    return RuleSection.MINE
}

/** Names compare by the current locale, so Turkish letters land where readers expect them. */
fun sortRules(rules: List<Rule>, sort: RuleSort, collator: Collator = Collator.getInstance()): List<Rule> {
    val byName = Comparator<Rule> { a, b -> collator.compare(a.name, b.name) }
    return when (sort) {
        RuleSort.ADDED -> rules
        RuleSort.NAME -> rules.sortedWith(byName)
        RuleSort.ACTION -> rules.sortedWith(
            compareBy<Rule> { it.action }
                .thenByDescending { it.level?.ordinal ?: -1 }
                .then(byName),
        )
    }
}

data class RulesUiState(
    val loaded: Boolean = false,
    val sections: Map<RuleSection, List<Rule>> = emptyMap(),
    val invalidRegexIds: Set<Long> = emptySet(),
    val levelColors: Map<Level, Int> = LevelColors.DEFAULT,
    val sort: RuleSort = RuleSort.ADDED,
)

class RulesViewModel(private val container: AppContainer) : ViewModel() {

    val state: StateFlow<RulesUiState> = combine(
        container.rules.rules,
        container.settings.settings,
    ) { rules, settings ->
        fun bad(c: TextCondition?) =
            c != null && c.mode == MatchMode.REGEX && c.pattern.isNotBlank() && container.matcher.regexError(c.pattern) != null
        RulesUiState(
            loaded = true,
            sections = sortRules(rules, settings.ruleSort).groupBy { sectionOf(it) },
            invalidRegexIds = rules.filter { bad(it.title) || bad(it.text) || bad(it.sender) }.map { it.id }.toSet(),
            levelColors = settings.levelColors,
            sort = settings.ruleSort,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    private val _deleted = Channel<Rule>(Channel.BUFFERED)

    /** Emits each deleted rule so the screen can offer undo. */
    val deleted: Flow<Rule> = _deleted.receiveAsFlow()

    fun setSort(sort: RuleSort) {
        viewModelScope.launch {
            try {
                container.settings.update { it.copy(ruleSort = sort) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Saving rule sort failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun setEnabled(rule: Rule, enabled: Boolean) {
        viewModelScope.launch {
            try {
                container.rules.setEnabled(rule.id, enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Toggling rule failed: ${e.javaClass.simpleName}")
            }
        }
    }

    /** [onFailed] runs on the main thread if the delete throws, so the UI can restore the row. */
    fun delete(rule: Rule, onFailed: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                container.rules.delete(rule.id)
                _deleted.send(rule)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Deleting rule failed: ${e.javaClass.simpleName}")
                onFailed()
            }
        }
    }

    /** Re-inserts a deleted rule with its original id. */
    fun restore(rule: Rule) {
        viewModelScope.launch {
            try {
                container.rules.upsert(rule)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Restoring rule failed: ${e.javaClass.simpleName}")
            }
        }
    }

    private companion object {
        const val TAG = "SieveRules"
    }
}
