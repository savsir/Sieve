package com.savsir.sieve.ui.history

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.history.HistoryRecord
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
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
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val container: AppContainer,
    app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    private val filter = MutableStateFlow<DecisionKind?>(null)
    private val pkg = MutableStateFlow<String?>(null)

    val state: StateFlow<HistoryUiState> = combine(filter, pkg) { f, p -> f to p }
        .flatMapLatest { (f, p) ->
            combine(
                container.history.observe(f, p),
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
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    private val _suggestRule = Channel<HistoryRecord>(Channel.BUFFERED)

    /** Emits the record when a PASSED item was marked important (spec 5.5 snackbar). */
    val suggestRule: Flow<HistoryRecord> = _suggestRule.receiveAsFlow()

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
