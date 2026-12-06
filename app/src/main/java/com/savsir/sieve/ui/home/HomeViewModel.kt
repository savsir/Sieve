package com.savsir.sieve.ui.home

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.settings.ListenerStatus
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.onboarding.PermissionSnapshot
import com.savsir.sieve.ui.onboarding.readPermissions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeWarning {
    LISTENER_DISCONNECTED,
    LISTENER_PERMISSION_MISSING,
    POST_PERMISSION_MISSING,
    PRIORITY_CHANNEL_BLOCKED,
    DND_MISSING,
}

data class HomeState(
    val listenerOk: Boolean,
    val warnings: List<HomeWarning>,
    val today: Map<DecisionKind, Int>,
    val lastConnectedAt: Long? = null,
    /** Null when there is nothing to sum up yet. */
    val weekly: WeeklySummary? = null,
)

/** Pure state assembly, so it is JVM-testable. */
fun buildHomeState(
    status: ListenerStatus,
    p: PermissionSnapshot,
    today: Map<DecisionKind, Int>,
    weekly: WeeklySummary? = null,
): HomeState {
    val warnings = buildList {
        if (!p.listenerGranted) {
            add(HomeWarning.LISTENER_PERMISSION_MISSING)
        } else if (!status.connected) {
            add(HomeWarning.LISTENER_DISCONNECTED)
        }
        if (!p.postGranted) add(HomeWarning.POST_PERMISSION_MISSING)
        if (p.postGranted && p.priorityChannelBlocked) add(HomeWarning.PRIORITY_CHANNEL_BLOCKED)
        if (!p.dndGranted) add(HomeWarning.DND_MISSING)
    }
    return HomeState(
        listenerOk = p.listenerGranted && status.connected,
        warnings = warnings,
        today = today,
        lastConnectedAt = status.lastConnectedAt,
        weekly = weekly,
    )
}

private fun startOfTodayMillis(): Long =
    LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Start of the [days]-day window that ends with the day starting at [dayStart]. */
private fun windowStartMillis(dayStart: Long, days: Int): Long {
    val zone = ZoneId.systemDefault()
    return Instant.ofEpochMilli(dayStart).atZone(zone).toLocalDate()
        .minusDays(days - 1L)
        .atStartOfDay(zone).toInstant().toEpochMilli()
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val container: AppContainer,
    private val app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    private val permissions = MutableStateFlow(readPermissions(app))
    private val dayStart = MutableStateFlow(startOfTodayMillis())

    private val _ignored = Channel<String>(Channel.BUFFERED)

    /** Emits the package after [ignoreApp], to offer undo. */
    val ignored: Flow<String> = _ignored.receiveAsFlow()

    private val weekly: Flow<WeeklySummary?> = combine(
        dayStart,
        // History may be kept for less than a week; the card then names the shorter period.
        container.settings.settings.map { it.historyRetentionDays.coerceIn(1, SUMMARY_DAYS) }.distinctUntilChanged(),
    ) { start, days -> start to days }
        .flatMapLatest { (start, days) ->
            combine(
                container.history.appCountsSince(windowStartMillis(start, days)),
                container.rules.rules,
                container.settings.settings,
            ) { counts, rules, settings ->
                buildWeeklySummary(days, counts, rules, settings.unmonitoredPackages, settings.ignoredNoisyPackages)
            }
        }
        .distinctUntilChanged()

    /** Null until the first emission. */
    val state: StateFlow<HomeState?> = combine(
        container.listenerConnection.settledConnected,
        container.settings.listenerLastConnectedAt,
        permissions,
        dayStart.flatMapLatest { container.history.countsSince(it) },
        weekly,
    ) { connected, lastConnectedAt, p, today, week ->
        buildHomeState(ListenerStatus(connected, lastConnectedAt), p, today, week)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Re-reads permissions and the day boundary; call on every ON_RESUME. */
    fun refresh() {
        permissions.value = readPermissions(app)
        dayStart.value = startOfTodayMillis()
    }

    /** Takes the app off the noisiest apps for good; its notifications are handled as before. */
    fun ignoreApp(packageName: String) {
        viewModelScope.launch {
            if (updateIgnored { it + packageName }) _ignored.send(packageName)
        }
    }

    fun undoIgnore(packageName: String) {
        viewModelScope.launch { updateIgnored { it - packageName } }
    }

    /** Returns whether the change was saved. */
    private suspend fun updateIgnored(transform: (Set<String>) -> Set<String>): Boolean = try {
        container.settings.update { it.copy(ignoredNoisyPackages = transform(it.ignoredNoisyPackages)) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Updating ignored apps failed: ${e.javaClass.simpleName}")
        false
    }

    private companion object {
        const val TAG = "SieveHome"
        const val SUMMARY_DAYS = 7
    }
}
