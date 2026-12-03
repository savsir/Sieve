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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
)

data class ListenerStatus(val connected: Boolean, val lastConnectedAt: Long?)

/** Backed by one process-wide Preferences DataStore (file `sieve_settings`), created by [AppContainer]. */
class SettingsRepository(private val store: DataStore<Preferences>) {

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
        fun color(level: Level) = intPreferencesKey("level_color_${level.name}")
    }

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
        )
    }

    val settings: Flow<Settings> = store.data.map { it.toSettings() }

    /** Only the time is stored; whether the listener is connected now is known by ListenerConnection. */
    val listenerLastConnectedAt: Flow<Long?> = store.data.map { it[Keys.listenerLastConnectedAt] }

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
        }
    }

    suspend fun setListenerLastConnectedAt(at: Long) {
        store.edit { it[Keys.listenerLastConnectedAt] = at }
    }
}
