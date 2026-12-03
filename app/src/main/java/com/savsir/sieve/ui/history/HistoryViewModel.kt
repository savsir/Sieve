package com.savsir.sieve.ui.history

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.text.matchesSearch
import com.savsir.sieve.core.text.searchWords
import com.savsir.sieve.core.text.searchableText
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.data.history.HistoryRepository
import com.savsir.sieve.service.AppInfoCache
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val loaded: Boolean = false,
    val items: List<HistoryRecord> = emptyList(),
    val filter: DecisionKind? = null,
    val pkg: String? = null,
    /** (package, label) pairs for every package in history, plus the selected package. */
    val packages: List<Pair<String, String>> = emptyList(),
    val rules: Map<Long, Rule> = emptyMap(),
    val levelColors: Map<Level, Int> = LevelColors.DEFAULT,
    /** Whether [items] are search results. */
    val searching: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val container: AppContainer,
    app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    private val filter = MutableStateFlow<DecisionKind?>(null)
    private val pkg = MutableStateFlow<String?>(null)

    /** Compose state rather than part of [state], so the text field never lags behind typing. */
    var query by mutableStateOf("")
        private set

    private val words: Flow<List<String>> = snapshotFlow { query }.map(::searchWords).distinctUntilChanged()

    val state: StateFlow<HistoryUiState> = combine(
        filter,
        pkg,
        words.map { it.isNotEmpty() }.distinctUntilChanged(),
    ) { f, p, searching -> Triple(f, p, searching) }
        .flatMapLatest { (f, p, searching) ->
            combine(
                if (searching) searchResults(f, p) else container.history.observe(f, p),
                container.history.packages(),
                container.rules.rules,
                container.settings.settings,
            ) { items, allPackages, rules, settings ->
                val pkgs = (allPackages + listOfNotNull(p))
                    .distinct()
                    .map { it to appInfo.label(it) }
                    .sortedBy { it.second.lowercase() }
                HistoryUiState(
                    loaded = true,
                    items = items,
                    filter = f,
                    pkg = p,
                    packages = pkgs,
                    rules = rules.associateBy { it.id },
                    levelColors = settings.levelColors,
                    searching = searching,
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    private val _suggestRule = Channel<HistoryRecord>(Channel.BUFFERED)

    /** Emits the record when a PASSED item was marked important (spec 5.5 snackbar). */
    val suggestRule: Flow<HistoryRecord> = _suggestRule.receiveAsFlow()

    /**
     * Searches all of history, not just the newest rows the list shows. Done here instead of in SQL because SQLite's
     * LIKE does not ignore case for Turkish letters.
     */
    private fun searchResults(filter: DecisionKind?, packageName: String?): Flow<List<HistoryRecord>> = combine(
        container.history.observe(filter, packageName, HistoryRepository.NO_LIMIT).map { records ->
            records.map { r ->
                val s = r.snapshot
                r to searchableText(listOf(s.appLabel, s.title, s.text, s.sender))
            }
        },
        words,
    ) { records, words ->
        records.asSequence()
            .filter { (_, text) -> matchesSearch(text, words) }
            .map { (record, _) -> record }
            .take(HistoryRepository.DEFAULT_LIMIT)
            .toList()
    }

    fun search(text: String) {
        query = text
    }

    fun setFilter(kind: DecisionKind?) {
        filter.value = kind
    }

    fun setPackage(packageName: String?) {
        pkg.value = packageName
    }

    fun markFeedback(record: HistoryRecord, important: Boolean) {
        if (record.feedback == important) return
        viewModelScope.launch {
            try {
                container.history.setFeedback(record.id, important)
                if (important && record.decision == DecisionKind.PASSED) _suggestRule.send(record)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Recording feedback failed: ${e.javaClass.simpleName}")
            }
        }
    }

    private companion object {
        const val TAG = "SieveHistory"
    }
}
