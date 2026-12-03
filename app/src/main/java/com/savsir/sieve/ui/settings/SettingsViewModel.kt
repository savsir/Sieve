package com.savsir.sieve.ui.settings

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.io.RuleJsonCodec
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.notify.ChannelManager
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.service.GrantResult
import com.savsir.sieve.service.SensitiveAccessStatus
import com.savsir.sieve.ui.onboarding.readPermissions
import com.savsir.sieve.ui.rules.AppEntry
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SettingsEvent {
    data object Exported : SettingsEvent

    data object ExportFailed : SettingsEvent

    data object ImportFailed : SettingsEvent

    data object ImportTooLarge : SettingsEvent

    data class Imported(val inserted: Int, val skipped: Int) : SettingsEvent

    data class SensitiveGrant(val result: GrantResult) : SettingsEvent
}

/** Fixed color choices for the level colors (ARGB), readable on light and dark surfaces. */
val LEVEL_COLOR_PALETTE: List<Int> = listOf(
    0xFFC62828.toInt(),
    0xFFEF6C00.toInt(),
    0xFFF9A825.toInt(),
    0xFF2E7D32.toInt(),
    0xFF00838F.toInt(),
    0xFF1565C0.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF4E342E.toInt(),
)

val RETENTION_OPTIONS: List<Int> = listOf(1, 3, 7, 14, 30)

class SettingsViewModel(
    private val container: AppContainer,
    private val app: Application,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    /** Null until the first read. Read eagerly so the pages below the settings list open without a loading state. */
    val settings: StateFlow<Settings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events: Flow<SettingsEvent> = _events.receiveAsFlow()

    private val channelManager = ChannelManager(app, container.settings)

    val sensitiveAccess: StateFlow<SensitiveAccessStatus> = container.sensitiveAccess.status

    fun refreshSensitiveAccess() = container.sensitiveAccess.refresh()

    private val _batteryExempt = MutableStateFlow(readPermissions(app).batteryExempt)
    val batteryExempt: StateFlow<Boolean> = _batteryExempt.asStateFlow()

    fun refreshBatteryExempt() {
        _batteryExempt.value = readPermissions(app).batteryExempt
    }

    fun setShizukuAutoGrant(enabled: Boolean) {
        viewModelScope.launch {
            try {
                container.settings.update { it.copy(shizukuAutoGrant = enabled) }
                if (enabled) grantSensitiveAccessNow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Setting Shizuku auto grant failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun grantSensitiveAccess() {
        viewModelScope.launch { grantSensitiveAccessNow() }
    }

    private suspend fun grantSensitiveAccessNow() {
        val result = container.sensitiveAccess.grant()
        // Shizuku's own dialog is the feedback for a permission request; nothing to add.
        if (result != GrantResult.PERMISSION_REQUESTED) _events.send(SettingsEvent.SensitiveGrant(result))
    }

    private fun launchUpdate(what: String, transform: (Settings) -> Settings) {
        viewModelScope.launch {
            try {
                container.settings.update(transform)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "$what failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun setLevelColor(level: Level, color: Int) =
        launchUpdate("Setting color") { it.copy(levelColors = it.levelColors + (level to color)) }

    fun resetColors() = launchUpdate("Resetting colors") { it.copy(levelColors = LevelColors.DEFAULT) }

    fun restoreIgnoredApp(pkg: String) =
        launchUpdate("Restoring app") { it.copy(ignoredNoisyPackages = it.ignoredNoisyPackages - pkg) }

    fun setRetention(days: Int) = launchUpdate("Setting retention") { it.copy(historyRetentionDays = days) }

    /** Resolves the level's current channel id off the main thread, then calls [onId] on the main thread. */
    fun resolveChannelId(level: Level, onId: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val version = container.settings.settings.first().criticalChannelVersion
                var createdWithDnd: Boolean? = null
                val id = withContext(Dispatchers.IO) {
                    channelManager.channelIdFor(level, version) { createdWithDnd = it }
                }
                createdWithDnd?.let { dnd ->
                    container.settings.update { it.copy(criticalChannelCreatedWithDnd = dnd) }
                }
                onId(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Resolving channel failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = RuleJsonCodec.encode(container.rules.rules.first())
                withContext(Dispatchers.IO) {
                    val out = app.contentResolver.openOutputStream(uri) ?: throw IOException("No output stream")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                _events.send(SettingsEvent.Exported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Export failed: ${e.javaClass.simpleName}")
                _events.send(SettingsEvent.ExportFailed)
            }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    val input = app.contentResolver.openInputStream(uri) ?: throw IOException("No input stream")
                    input.bufferedReader(Charsets.UTF_8).use { reader ->
                        val sb = StringBuilder()
                        val buf = CharArray(8 * 1024)
                        while (true) {
                            val n = reader.read(buf)
                            if (n < 0) break
                            sb.append(buf, 0, n)
                            if (sb.length > MAX_IMPORT_CHARS) return@use null
                        }
                        sb.toString()
                    }
                }
                if (text == null) {
                    _events.send(SettingsEvent.ImportTooLarge)
                    return@launch
                }
                val list = RuleJsonCodec.decode(text).getOrThrow()
                val inserted = container.rules.importRules(list)
                _events.send(SettingsEvent.Imported(inserted, list.size - inserted))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Import failed: ${e.javaClass.simpleName}")
                _events.send(SettingsEvent.ImportFailed)
            }
        }
    }

    private companion object {
        const val TAG = "SieveSettings"
        const val MAX_IMPORT_CHARS = 2 * 1024 * 1024
    }
}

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
        viewModelScope.launch { apps.value = withContext(Dispatchers.IO) { loadApps() } }
    }

    fun setQuery(q: String) {
        query.value = q
    }

    fun setUnmonitored(pkg: String, unmonitored: Boolean) {
        viewModelScope.launch {
            try {
                container.settings.update {
                    it.copy(
                        unmonitoredPackages =
                            if (unmonitored) it.unmonitoredPackages + pkg else it.unmonitoredPackages - pkg,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Toggling app failed: ${e.javaClass.simpleName}")
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun loadApps(): List<AppEntry> = try {
        val pm = app.packageManager
        pm.getInstalledApplications(0)
            .filter { it.packageName != app.packageName }
            .map { AppEntry(it.packageName, pm.getApplicationLabel(it).toString().ifBlank { it.packageName }) }
            .sortedBy { it.label.lowercase() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Listing apps failed: ${e.javaClass.simpleName}")
        emptyList()
    }

    private companion object {
        const val TAG = "SieveUnmonitored"
    }
}
