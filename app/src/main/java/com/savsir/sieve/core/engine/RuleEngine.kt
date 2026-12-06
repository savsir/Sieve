package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import java.time.ZonedDateTime

/**
 * Safety guarantee: a notification matched by any PRIORITIZE rule is never blocked, stacked
 * or throttled; the PRIORITIZE branch always returns before the other actions are considered.
 *
 * ALLOWLIST rules then act as a gate: if any enabled allowlist rule covers the notification's
 * app (and time window) but none of them matches it, it is blocked. A notification that passes
 * the gate goes through the remaining rules as usual. Allowlist rules without apps are ignored,
 * since they would gate every app.
 */
class RuleEngine(
    private val matcher: ConditionMatcher,
    private val throttle: ThrottleTracker,
    private val onThrottleChanged: ((Map<String, Long>) -> Unit)? = null,
) {
    fun evaluate(n: NotificationSnapshot, rules: List<Rule>, now: ZonedDateTime): Decision {
        val matched = rules.filter { it.enabled && matcher.matches(it, n, now) }
        val ids = matched.map { it.id }

        // The level is exactly the highest level among the matched PRIORITIZE rules.
        val top = matched
            .filter { it.action == RuleAction.PRIORITIZE }
            .maxByOrNull { it.levelOrNormal().ordinal }
        if (top != null) return Decision.Prioritize(top.levelOrNormal(), ids, top.name, top.presetId)

        val gates = rules.filter {
            it.enabled && it.action == RuleAction.ALLOWLIST && it.packages.isNotEmpty() && matcher.inScope(it, n, now)
        }
        if (gates.isNotEmpty() && gates.none { it in matched }) return Decision.Block(ids + gates.map { it.id })

        if (matched.any { it.action == RuleAction.BLOCK }) return Decision.Block(ids)

        val throttleRequests = matched
            .filter { it.action == RuleAction.THROTTLE && it.throttleWindowMs != null }
            .map {
                ThrottleRequest(
                    key = ThrottleTracker.throttleKey(it.id, if (it.throttlePerApp) n.packageName else null),
                    windowMs = it.throttleWindowMs!!,
                )
            }
        if (throttleRequests.isNotEmpty()) {
            return if (throttle.allowAll(throttleRequests, onThrottleChanged)) {
                Decision.Pass(ids)
            } else {
                Decision.Throttle(ids)
            }
        }

        if (matched.any { it.action == RuleAction.DIGEST }) return Decision.Digest(ids)

        if (matched.any { it.action == RuleAction.STACK }) return Decision.Stack(ids)

        return Decision.Pass(ids)
    }

    /** A PRIORITIZE rule always has a level (validated on save and import); NORMAL is a safe fallback. */
    private fun Rule.levelOrNormal(): Level = level ?: Level.NORMAL
}
