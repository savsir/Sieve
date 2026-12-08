package com.savsir.sieve.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.launchLogged
import com.savsir.sieve.ui.rules.AppEntry
import com.savsir.sieve.ui.rules.loadInstalledApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UnmonitoredUiState(
    val loaded: Boolean = false,
    val items: List<AppEntry> = emptyList(),
    val unmonitored: Set<String> = emptySet(),
    val query: String = "",
)

class UnmonitoredAppsViewModel(
    private val container: AppContainer,
    private val app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    private val apps = MutableStateFlow<List<AppEntry>?>(null)
    private val query = MutableStateFlow("")

    val state: StateFlow<UnmonitoredUiState> = combine(apps, query, container.settings.settings) { list, q, s ->
        val needle = q.trim()
        UnmonitoredUiState(
            loaded = list != null,
            items = list.orEmpty().filter {
                needle.isEmpty() || it.label.contains(needle, ignoreCase = true) || it.pkg.contains(needle, ignoreCase = true)
            },
            unmonitored = s.unmonitoredPackages,
            query = q,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UnmonitoredUiState())

    init {
        viewModelScope.launch {
            apps.value = withContext(Dispatchers.IO) { loadInstalledApps(app.packageManager, excludePackage = app.packageName) }
        }
    }

    fun setQuery(q: String) {
        query.value = q
    }

    fun setUnmonitored(pkg: String, unmonitored: Boolean) {
        launchLogged(TAG, "Toggling app") {
            container.settings.update {
                it.copy(
                    unmonitoredPackages =
                        if (unmonitored) it.unmonitoredPackages + pkg else it.unmonitoredPackages - pkg,
                )
            }
        }
    }

    private companion object {
        const val TAG = "SieveUnmonitored"
    }
}
