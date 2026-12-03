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

    /** Returns whether the stacked copy was posted; if not, the original must be left in place. */
    fun stack(n: NotificationSnapshot): Boolean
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

    /**
     * Keys left visible by their last decision, oldest first. Messaging apps add new messages to the
     * same notification, so throttling such an update would also take away the one already allowed.
     */
    private val shown = LinkedHashSet<String>()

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
        var decision = container.engine.evaluate(n, rules, ZonedDateTime.now())
        if (decision is Decision.Throttle && isShown(n.key)) decision = Decision.Pass(decision.matchedRuleIds)
        PendingIntentCache.put(n.key, contentIntent)

        // Dispatch before any database write: OEM freezers (e.g. Honor PowerGenie) thaw the process
        // only briefly for the incoming callback, and a write that outlasts that window would hold
        // the alert back until the app is next opened.
        when (val d = decision) {
            is Decision.Prioritize -> {
                markShown(n.key)
                actions.prioritize(n, d)
            }
            is Decision.Block, is Decision.Throttle -> {
                rememberCancel(n.key, d.kind)
                actions.cancel(n.key)
            }
            is Decision.Stack -> {
                // Cancel only once the copy is up, so a failed post never loses the notification.
                if (actions.stack(n)) {
                    rememberCancel(n.key, d.kind)
                    actions.cancel(n.key)
                } else {
                    markShown(n.key)
                    decision = Decision.Pass(d.matchedRuleIds)
                }
            }
            is Decision.Pass -> markShown(n.key)
        }

        // Bookkeeping; failures are logged and never affect the decision.
        guarded("history insert", Unit) { container.history.insert(n, decision) }
        if (decision.matchedRuleIds.isNotEmpty()) {
            guarded("record hits", Unit) { container.rules.recordHits(decision.matchedRuleIds, clock()) }
        }
        return decision
    }

    /** Call when a notification leaves the shade, whoever removed it. */
    fun onRemoved(key: String) {
        synchronized(shown) { shown.remove(key) }
    }

    private fun isShown(key: String): Boolean = synchronized(shown) { key in shown }

    private fun markShown(key: String) {
        forgetCancel(key)
        synchronized(shown) {
            shown.remove(key)
            shown.add(key)
            if (shown.size > MAX_SHOWN) shown.remove(shown.first())
        }
    }

    private fun rememberCancel(key: String, kind: DecisionKind) {
        synchronized(shown) { shown.remove(key) }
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
        const val MAX_SHOWN = 500
        const val RECANCEL_WINDOW_MS = 5_000L
    }
}
