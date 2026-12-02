package com.savsir.sieve.ui.home

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.data.settings.ListenerStatus
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.onboarding.PermissionSnapshot
import com.savsir.sieve.ui.onboarding.readPermissions
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class HomeWarning { LISTENER_DISCONNECTED, LISTENER_PERMISSION_MISSING, POST_PERMISSION_MISSING, DND_MISSING }

data class HomeState(
    val listenerOk: Boolean,
    val warnings: List<HomeWarning>,
    val today: Map<DecisionKind, Int>,
    val recent: List<HistoryRecord>,
    val lastConnectedAt: Long? = null,
)

/** Pure state assembly, so it is JVM-testable. */
fun buildHomeState(
    status: ListenerStatus,
    p: PermissionSnapshot,
    today: Map<DecisionKind, Int>,
    recent: List<HistoryRecord>,
): HomeState {
    val warnings = buildList {
        if (!p.listenerGranted) {
            add(HomeWarning.LISTENER_PERMISSION_MISSING)
        } else if (!status.connected) {
            add(HomeWarning.LISTENER_DISCONNECTED)
        }
        if (!p.postGranted) add(HomeWarning.POST_PERMISSION_MISSING)
        if (!p.dndGranted) add(HomeWarning.DND_MISSING)
    }
    return HomeState(
        listenerOk = p.listenerGranted && status.connected,
        warnings = warnings,
        today = today,
        recent = recent,
        lastConnectedAt = status.lastConnectedAt,
    )
}

private fun startOfTodayMillis(): Long =
    LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    container: AppContainer,
    private val app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    private val permissions = MutableStateFlow(readPermissions(app))
    private val dayStart = MutableStateFlow(startOfTodayMillis())

    val levelColors: StateFlow<Map<Level, Int>> = container.settings.settings
        .map { it.levelColors }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelColors.DEFAULT)

    /** Null until the first emission. */
    val state: StateFlow<HomeState?> = combine(
        container.listenerConnection.settledConnected,
        container.settings.listenerLastConnectedAt,
        permissions,
        dayStart.flatMapLatest { container.history.countsSince(it) },
        container.history.observe(null, null).map { it.take(RECENT_COUNT) },
    ) { connected, lastConnectedAt, p, counts, recent ->
        buildHomeState(ListenerStatus(connected, lastConnectedAt), p, counts, recent)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Re-reads permissions and the day boundary; call on every ON_RESUME. */
    fun refresh() {
        permissions.value = readPermissions(app)
        dayStart.value = startOfTodayMillis()
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}
