package com.savsir.sieve.ui.rules

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.R
import com.savsir.sieve.core.io.identityKey
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleSort
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.presets.PresetCatalog
import com.savsir.sieve.core.presets.displayName
import com.savsir.sieve.core.text.matchesSearch
import com.savsir.sieve.core.text.searchWords
import com.savsir.sieve.core.text.searchableText
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.service.AppInfoCache
import java.text.Collator
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RuleSection { FINANCE_SECURITY, NOISE, MINE }

/** Sections shown on the starter rules page instead of the main rules list. */
val PRESET_SECTIONS = listOf(RuleSection.FINANCE_SECURITY, RuleSection.NOISE)

fun sectionOf(rule: Rule): RuleSection {
    val id = rule.presetId
    if (rule.source == RuleSource.PRESET && id != null) {
        if (id.startsWith("fin.") || id.startsWith("sec.")) return RuleSection.FINANCE_SECURITY
        if (id.startsWith("noise.")) return RuleSection.NOISE
    }
    return RuleSection.MINE
}

/** Names compare by the current locale, so Turkish letters land where readers expect them. */
fun sortRules(
    rules: List<Rule>,
    sort: RuleSort,
    collator: Collator = Collator.getInstance(),
    nameOf: (Rule) -> String = { it.name },
): List<Rule> {
    val byName = Comparator<Rule> { a, b -> collator.compare(nameOf(a), nameOf(b)) }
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

/** The [suggested] starter rules not yet among [rules]; an edited one still counts as added. */
fun addablePresets(suggested: List<Rule>, rules: List<Rule>): List<Rule> {
    val ids = rules.mapNotNull { it.presetId }.toSet()
    val keys = rules.map { it.identityKey() }.toSet()
    return suggested.filter { it.presetId !in ids && it.identityKey() !in keys }
}

/** The [rules] whose [textOf] contains every word of [words]. */
fun searchRules(rules: List<Rule>, words: List<String>, textOf: (Rule) -> Iterable<String?>): List<Rule> =
    rules.filter { matchesSearch(searchableText(textOf(it)), words) }

data class RulesUiState(
    val loaded: Boolean = false,
    val sections: Map<RuleSection, List<Rule>> = emptyMap(),
    val invalidRegexIds: Set<Long> = emptySet(),
    val levelColors: Map<Level, Int> = LevelColors.DEFAULT,
    val sort: RuleSort = RuleSort.ADDED,
    /** Matches from every section, starter rules included; null when not searching. */
    val results: Map<RuleSection, List<Rule>>? = null,
    val falseAlarmCounts: Map<Long, Int> = emptyMap(),
) {
    val mine: List<Rule> get() = sections[RuleSection.MINE].orEmpty()
    val presets: List<Rule> get() = PRESET_SECTIONS.flatMap { sections[it].orEmpty() }
}

class RulesViewModel(private val container: AppContainer, private val app: Application) : ViewModel() {

    private val appInfo = AppInfoCache(app.packageManager)

    /** Compose state rather than part of [state], so the text field never lags behind typing. */
    var query by mutableStateOf("")
        private set

    private val allRules: Flow<RulesUiState> = combine(
        container.rules.rules,
        container.settings.settings,
        container.history.observeNegativeFeedbackCounts(),
    ) { rules, settings, falseAlarms ->
        fun bad(c: TextCondition?) =
            c != null && c.mode == MatchMode.REGEX && c.pattern.isNotBlank() && container.matcher.regexError(c.pattern) != null
        RulesUiState(
            loaded = true,
            sections = sortRules(rules, settings.ruleSort) { it.displayName(app.resources) }.groupBy { sectionOf(it) },
            invalidRegexIds = rules.filter {
                bad(it.title) || bad(it.text) || bad(it.sender) || bad(it.anyText) || bad(it.exclude)
            }.map { it.id }.toSet(),
            levelColors = settings.levelColors,
            sort = settings.ruleSort,
            falseAlarmCounts = falseAlarms,
        )
    }

    val state: StateFlow<RulesUiState> = combine(
        allRules,
        snapshotFlow { query }.map(::searchWords).distinctUntilChanged(),
    ) { ui, words ->
        if (words.isEmpty()) {
            ui
        } else {
            ui.copy(results = ui.sections.mapValues { (_, rules) -> searchRules(rules, words, ::searchFields) })
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    /** Starter rules for this device that can still be added; null while loading. */
    val addable: StateFlow<List<Rule>?> = combine(
        flow { emit(PresetCatalog.suggestFor(installedPackages())) },
        container.rules.rules,
    ) { suggested, rules -> addablePresets(suggested, rules) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _deleted = Channel<Rule>(Channel.BUFFERED)

    /** Emits each deleted rule so the screen can offer undo. */
    val deleted: Flow<Rule> = _deleted.receiveAsFlow()

    fun search(text: String) {
        query = text
    }

    /** Name, conditions and app names of [rule]. */
    private fun searchFields(rule: Rule): List<String?> =
        listOf(
            rule.displayName(app.resources),
            rule.anyText?.pattern,
            rule.title?.pattern,
            rule.text?.pattern,
            rule.sender?.pattern,
            rule.exclude?.pattern,
        ) + rule.packages.map { if (it == SMS_PACKAGE_TOKEN) app.getString(R.string.rule_app_sms) else appInfo.label(it) }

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

    fun addPreset(rule: Rule) {
        viewModelScope.launch {
            try {
                container.rules.importRules(listOf(rule))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Adding preset failed: ${e.javaClass.simpleName}")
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
                container.removeRuleThrottle(rule.id)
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

    @Suppress("DEPRECATION")
    private fun installedPackages(): Set<String> = try {
        app.packageManager.getInstalledApplications(0).map { it.packageName }.toSet()
    } catch (e: Exception) {
        Log.w(TAG, "Listing apps failed: ${e.javaClass.simpleName}")
        emptySet()
    }

    private companion object {
        const val TAG = "SieveRules"
    }
}
