package com.savsir.sieve.service

import android.app.PendingIntent
import android.util.Log
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.notify.PendingIntentCache
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Side effects of a decision; implemented by the listener service, faked in tests. */
interface DecisionActions {
    fun cancel(key: String)
    fun prioritize(n: NotificationSnapshot, d: Decision.Prioritize)
    fun stack(n: NotificationSnapshot)
}

/** The decision path for one posted notification, independent of the Android service. */
class NotificationHandler(
    private val container: AppContainer,
    private val actions: DecisionActions,
    private val filter: IncomingFilter,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    @Volatile private var cachedRules: List<Rule>? = null

    @Volatile private var cachedSettings: Settings? = null

    private data class Cancelled(val kind: DecisionKind, val at: Long)

    /** R8: keys whose last decision cancelled the original, so duplicate re-posts are cancelled again. */
    private val recentCancels = HashMap<String, Cancelled>()

    /** Keeps rules and settings cached; without it, [handle] reads them from the flows each time. */
    fun start(scope: CoroutineScope) {
        scope.launch { container.rules.rules.collect { cachedRules = it } }
        scope.launch { container.settings.settings.collect { cachedSettings = it } }
    }

    /** Returns the decision taken, or null if the notification was filtered out. */
    suspend fun handle(meta: IncomingMeta, snapshot: NotificationSnapshot, contentIntent: PendingIntent?): Decision? =
        handle(meta, contentIntent) { snapshot }

    /**
     * Same as the eager overload, but [snapshot] is built only once the notification passes the
     * filter, so skipped notifications cost no extraction or label lookup.
     */
    suspend fun handle(
        meta: IncomingMeta,
        contentIntent: PendingIntent?,
        snapshot: () -> NotificationSnapshot,
    ): Decision? {
        val settings = cachedSettings ?: container.settings.settings.first()
        val skip = filter.skipReason(meta, settings.unmonitoredPackages)
        if (skip != null) {
            if (skip == SkipReason.DUPLICATE && wasRecentlyCancelled(meta.key)) actions.cancel(meta.key)
            return null
        }

        val n = snapshot()
        val rules = cachedRules ?: container.rules.rules.first()
        val decision = container.engine.evaluate(n, rules, ZonedDateTime.now())
        PendingIntentCache.put(n.key, contentIntent)

        // Dispatch before any database write: OEM freezers (e.g. Honor PowerGenie) thaw the process
        // only briefly for the incoming callback, and a write that outlasts that window would hold
        // the alert back until the app is next opened.
        when (decision) {
            is Decision.Prioritize -> {
                forgetCancel(n.key)
                actions.prioritize(n, decision)
            }
            is Decision.Block, is Decision.Throttle -> {
                rememberCancel(n.key, decision.kind)
                actions.cancel(n.key)
            }
            is Decision.Stack -> {
                rememberCancel(n.key, decision.kind)
                actions.cancel(n.key)
                actions.stack(n)
            }
            is Decision.Pass -> forgetCancel(n.key)
        }

        // Bookkeeping; failures are logged and never affect the decision.
        guarded("history insert", Unit) { container.history.insert(n, decision) }
        if (decision.matchedRuleIds.isNotEmpty()) {
            guarded("record hits", Unit) { container.rules.recordHits(decision.matchedRuleIds, clock()) }
        }
        return decision
    }

    private fun rememberCancel(key: String, kind: DecisionKind) {
        synchronized(recentCancels) { rememberCancelLocked(key, kind) }
    }

    private fun rememberCancelLocked(key: String, kind: DecisionKind) {
        val now = clock()
        recentCancels[key] = Cancelled(kind, now)
        if (recentCancels.size > MAX_RECENT_CANCELS) {
            recentCancels.entries.removeAll { now - it.value.at >= RECANCEL_WINDOW_MS }
            // Still over the bound (a burst within the window): drop arbitrary entries.
            val iter = recentCancels.entries.iterator()
            while (recentCancels.size > MAX_RECENT_CANCELS && iter.hasNext()) {
                iter.next()
                iter.remove()
            }
        }
    }

    private fun forgetCancel(key: String) {
        synchronized(recentCancels) { recentCancels.remove(key) }
    }

    private fun wasRecentlyCancelled(key: String): Boolean = synchronized(recentCancels) {
        val c = recentCancels[key]
        c != null && clock() - c.at < RECANCEL_WINDOW_MS
    }

    private suspend fun <T> guarded(what: String, fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Content-free log: only the step and exception class.
        Log.w(TAG, "$what failed: ${e.javaClass.simpleName}")
        fallback
    }

    private companion object {
        const val TAG = "SieveHandler"
        const val MAX_RECENT_CANCELS = 500
        const val RECANCEL_WINDOW_MS = 5_000L
    }
}
