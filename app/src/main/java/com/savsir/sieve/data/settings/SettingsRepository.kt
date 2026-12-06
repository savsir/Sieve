package com.savsir.sieve.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.RuleSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

data class Settings(
    val historyRetentionDays: Int = 7,
    val levelColors: Map<Level, Int> = LevelColors.DEFAULT,
    val unmonitoredPackages: Set<String> = emptySet(),
    /** Left out of the noisiest apps on the home screen; their notifications are handled as usual. */
    val ignoredNoisyPackages: Set<String> = emptySet(),
    val onboardingDone: Boolean = false,
    val criticalChannelVersion: Int = 1,
    /** Whether DND access was granted when the current critical channel was created (R9). */
    val criticalChannelCreatedWithDnd: Boolean = false,
    val presetsInstalled: Boolean = false,
    /** Grant ourselves sensitive notification access through Shizuku whenever it is available. */
    val shizukuAutoGrant: Boolean = false,
    val ruleSort: RuleSort = RuleSort.ADDED,
    val hideOriginalOnPrioritize: Boolean = false,
    val criticalRepeatMinutes: Int = 0,
    val digestTimesMinutes: List<Int> = DEFAULT_DIGEST_TIMES,
)

data class ListenerStatus(val connected: Boolean, val lastConnectedAt: Long?)

private const val MAX_DIGEST_TIMES = 4
private val DEFAULT_DIGEST_TIMES = listOf(20 * 60)

/** Backed by one process-wide Preferences DataStore (file `sieve_settings`), created by [AppContainer]. */
class SettingsRepository(private val store: DataStore<Preferences>) {

    private val json = Json { ignoreUnknownKeys = true }
    private val throttleSerializer = MapSerializer(String.serializer(), Long.serializer())

    private object Keys {
        val retentionDays = intPreferencesKey("history_retention_days")
        val unmonitored = stringSetPreferencesKey("unmonitored_packages")
        val ignoredNoisy = stringSetPreferencesKey("ignored_noisy_packages")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val criticalChannelVersion = intPreferencesKey("critical_channel_version")
        val criticalChannelCreatedWithDnd = booleanPreferencesKey("critical_channel_created_with_dnd")
        val presetsInstalled = booleanPreferencesKey("presets_installed")
        val shizukuAutoGrant = booleanPreferencesKey("shizuku_auto_grant")
        val ruleSort = stringPreferencesKey("rule_sort")
        val listenerLastConnectedAt = longPreferencesKey("listener_last_connected_at")
        val hideOriginal = booleanPreferencesKey("hide_original")
        val criticalRepeatMinutes = intPreferencesKey("critical_repeat_minutes")
        val digestTimes = stringPreferencesKey("digest_times")
        val throttleTimestamps = stringPreferencesKey("throttle_timestamps")
        fun color(level: Level) = intPreferencesKey("level_color_${level.name}")
    }

    private fun parseDigestTimes(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return DEFAULT_DIGEST_TIMES
        val parsed = raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..1439 }
            .distinct()
            .sorted()
            .take(MAX_DIGEST_TIMES)
        return parsed.ifEmpty { DEFAULT_DIGEST_TIMES }
    }

    private fun normalizeDigestTimes(times: List<Int>): List<Int> =
        times.filter { it in 0..1439 }
            .distinct()
            .sorted()
            .take(MAX_DIGEST_TIMES)
            .ifEmpty { DEFAULT_DIGEST_TIMES }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            historyRetentionDays = this[Keys.retentionDays] ?: d.historyRetentionDays,
            levelColors = Level.values().associateWith { this[Keys.color(it)] ?: d.levelColors.getValue(it) },
            unmonitoredPackages = this[Keys.unmonitored] ?: d.unmonitoredPackages,
            ignoredNoisyPackages = this[Keys.ignoredNoisy] ?: d.ignoredNoisyPackages,
            onboardingDone = this[Keys.onboardingDone] ?: d.onboardingDone,
            criticalChannelVersion = this[Keys.criticalChannelVersion] ?: d.criticalChannelVersion,
            criticalChannelCreatedWithDnd = this[Keys.criticalChannelCreatedWithDnd] ?: d.criticalChannelCreatedWithDnd,
            presetsInstalled = this[Keys.presetsInstalled] ?: d.presetsInstalled,
            shizukuAutoGrant = this[Keys.shizukuAutoGrant] ?: d.shizukuAutoGrant,
            ruleSort = RuleSort.values().firstOrNull { it.name == this[Keys.ruleSort] } ?: d.ruleSort,
            hideOriginalOnPrioritize = this[Keys.hideOriginal] ?: d.hideOriginalOnPrioritize,
            criticalRepeatMinutes = this[Keys.criticalRepeatMinutes] ?: d.criticalRepeatMinutes,
            digestTimesMinutes = parseDigestTimes(this[Keys.digestTimes]),
        )
    }

    val settings: Flow<Settings> = store.data.map { it.toSettings() }.distinctUntilChanged()

    /** Only the time is stored; whether the listener is connected now is known by ListenerConnection. */
    val listenerLastConnectedAt: Flow<Long?> = store.data.map { it[Keys.listenerLastConnectedAt] }.distinctUntilChanged()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val current = p.toSettings()
            val next = transform(current)
            p[Keys.retentionDays] = next.historyRetentionDays
            Level.values().forEach { level ->
                val c = next.levelColors[level] ?: LevelColors.DEFAULT.getValue(level)
                p[Keys.color(level)] = c
            }
            p[Keys.unmonitored] = next.unmonitoredPackages
            p[Keys.ignoredNoisy] = next.ignoredNoisyPackages
            p[Keys.onboardingDone] = next.onboardingDone
            p[Keys.criticalChannelVersion] = next.criticalChannelVersion
            p[Keys.criticalChannelCreatedWithDnd] = next.criticalChannelCreatedWithDnd
            p[Keys.presetsInstalled] = next.presetsInstalled
            p[Keys.shizukuAutoGrant] = next.shizukuAutoGrant
            p[Keys.ruleSort] = next.ruleSort.name
            p[Keys.hideOriginal] = next.hideOriginalOnPrioritize
            p[Keys.criticalRepeatMinutes] = next.criticalRepeatMinutes
            p[Keys.digestTimes] = normalizeDigestTimes(next.digestTimesMinutes).joinToString(",")
        }
    }

    suspend fun setListenerLastConnectedAt(at: Long) {
        store.edit { it[Keys.listenerLastConnectedAt] = at }
    }

    suspend fun loadThrottleState(): Map<String, Long> = try {
        val raw = store.data.first()[Keys.throttleTimestamps] ?: return emptyMap()
        json.decodeFromString(throttleSerializer, raw)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    suspend fun saveThrottleState(state: Map<String, Long>) {
        try {
            val encoded = json.encodeToString(throttleSerializer, state)
            store.edit { it[Keys.throttleTimestamps] = encoded }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
