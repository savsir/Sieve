package com.savsir.sieve.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.engine.RuleEngine
import com.savsir.sieve.core.engine.ThrottleTracker
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.data.history.DigestRepository
import com.savsir.sieve.data.history.HistoryDatabase
import com.savsir.sieve.data.history.HistoryRepository
import com.savsir.sieve.data.history.NagRepository
import com.savsir.sieve.data.rules.RuleRepository
import com.savsir.sieve.data.rules.RulesDatabase
import com.savsir.sieve.data.settings.SettingsRepository
import com.savsir.sieve.service.ListenerConnection
import com.savsir.sieve.service.SensitiveAccessManager
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Manual DI root. Create exactly once per process ([SieveApp] owns it); [inMemory] is for tests. */
class AppContainer(context: Context, inMemory: Boolean = false) {
    private val appContext = context.applicationContext

    private val rulesDb: RulesDatabase
    private val historyDb: HistoryDatabase

    init {
        if (inMemory) {
            rulesDb = Room.inMemoryDatabaseBuilder(appContext, RulesDatabase::class.java).build()
            historyDb = Room.inMemoryDatabaseBuilder(appContext, HistoryDatabase::class.java).build()
        } else {
            rulesDb = Room.databaseBuilder(appContext, RulesDatabase::class.java, RulesDatabase.FILE_NAME)
                .addMigrations(
                    RulesDatabase.MIGRATION_1_2,
                    RulesDatabase.MIGRATION_2_3,
                    RulesDatabase.MIGRATION_3_4,
                )
                .build()
            historyDb = Room.databaseBuilder(appContext, HistoryDatabase::class.java, HistoryDatabase.FILE_NAME)
                .addMigrations(
                    HistoryDatabase.MIGRATION_1_2,
                    HistoryDatabase.MIGRATION_2_3,
                )
                .build()
        }
    }

    private val dataStore = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        produceFile = {
            if (inMemory) {
                File(appContext.cacheDir, "sieve_settings_test_${UUID.randomUUID()}.preferences_pb")
            } else {
                File(appContext.filesDir, "datastore/sieve_settings.preferences_pb")
            }
        },
    )

    val rules: RuleRepository = RuleRepository(rulesDb.ruleDao())
    val history: HistoryRepository = HistoryRepository(historyDb.historyDao())
    val digest: DigestRepository = DigestRepository(historyDb.digestDao())
    val nag: NagRepository = NagRepository(historyDb.nagDao())
    val settings: SettingsRepository = SettingsRepository(dataStore)
    val matcher: ConditionMatcher = ConditionMatcher()
    val throttleTracker: ThrottleTracker = ThrottleTracker { System.currentTimeMillis() }
    val pendingHistoryFilter: MutableStateFlow<DecisionKind?> = MutableStateFlow(null)

    /** Process-lifetime scope for writes that must outlive a component (e.g. listener status on teardown). */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val throttleLoadMutex = Mutex()
    private val throttleSaveMutex = Mutex()
    @Volatile private var throttleLoaded = false

    suspend fun ensureThrottleLoaded() {
        if (throttleLoaded) return
        throttleLoadMutex.withLock {
            if (throttleLoaded) return
            try {
                throttleTracker.load(settings.loadThrottleState())
            } catch (_: Exception) {
            } finally {
                throttleLoaded = true
            }
        }
    }

    fun scheduleThrottleSave() {
        appScope.launch {
            throttleSaveMutex.withLock {
                settings.saveThrottleState(throttleTracker.snapshot())
            }
        }
    }

    suspend fun removeRuleThrottle(ruleId: Long) {
        ensureThrottleLoaded()
        throttleTracker.removeRule(ruleId)
        throttleSaveMutex.withLock {
            settings.saveThrottleState(throttleTracker.snapshot())
        }
    }

    val engine: RuleEngine = RuleEngine(
        matcher = matcher,
        throttle = throttleTracker,
        onThrottleChanged = { scheduleThrottleSave() },
    )

    val listenerConnection: ListenerConnection = ListenerConnection(appContext)

    /** Not started here; [SieveApp] calls [SensitiveAccessManager.start] so tests never touch Shizuku. */
    val sensitiveAccess: SensitiveAccessManager =
        SensitiveAccessManager(appContext, settings, appScope, listenerConnection)
}
