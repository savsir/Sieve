package com.savsir.sieve.ui.home

import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.data.history.AppDecisionCount

data class NoisyApp(
    val packageName: String,
    val label: String,
    /** Notifications neither prioritized nor marked as important, whether quieted or let through. */
    val total: Int,
    /** Blocked, stacked, throttled or digested. */
    val quieted: Int,
    /** Whether enough still gets through, with no rule for the whole app, to offer one. */
    val suggestRule: Boolean,
)

/** What Sieve did over the last [days] days, today included. */
data class WeeklySummary(
    val days: Int,
    val prioritized: Int,
    val blocked: Int,
    val stacked: Int,
    val throttled: Int,
    val digested: Int = 0,
    /** Noisiest first. */
    val topApps: List<NoisyApp>,
) {
    /** Everything a rule acted on, so all but the notifications that were let through. */
    val filtered: Int get() = prioritized + blocked + stacked + throttled + digested
}

/**
 * Null when there is nothing worth showing yet. Apps in [ignored] count towards the totals but are not listed as noisy.
 */
fun buildWeeklySummary(
    days: Int,
    counts: List<AppDecisionCount>,
    rules: List<Rule>,
    unmonitored: Set<String>,
    ignored: Set<String>,
): WeeklySummary? {
    fun List<AppDecisionCount>.sum(vararg kinds: DecisionKind) = filter { it.decision in kinds }.sumOf { it.c }

    // What the user marked as important was filtered too, but it is not noise.
    val topApps = counts.filter { it.packageName !in ignored }
        .map { it.copy(c = it.c - it.important) }
        .groupBy { it.packageName }
        .map { (pkg, rows) ->
            val quieted = rows.sum(DecisionKind.BLOCKED, DecisionKind.STACKED, DecisionKind.THROTTLED, DecisionKind.DIGESTED)
            val passed = rows.sum(DecisionKind.PASSED)
            NoisyApp(
                packageName = pkg,
                label = rows.firstOrNull { it.appLabel.isNotBlank() }?.appLabel ?: pkg,
                total = quieted + passed,
                quieted = quieted,
                suggestRule = passed >= MIN_NOISE && pkg !in unmonitored && rules.none { it.quietsWholeApp(pkg) },
            )
        }
        .filter { it.total >= MIN_NOISE }
        .sortedWith(compareByDescending<NoisyApp> { it.total }.thenBy { it.packageName })
        .take(TOP_APPS)

    val summary = WeeklySummary(
        days = days,
        prioritized = counts.sum(DecisionKind.PRIORITIZED),
        blocked = counts.sum(DecisionKind.BLOCKED),
        stacked = counts.sum(DecisionKind.STACKED),
        throttled = counts.sum(DecisionKind.THROTTLED),
        digested = counts.sum(DecisionKind.DIGESTED),
        topApps = topApps,
    )
    return summary.takeIf { it.filtered > 0 || it.topApps.isNotEmpty() }
}

/** Whether the rule already handles everything from [pkg], so suggesting another one would be pointless. */
private fun Rule.quietsWholeApp(pkg: String): Boolean {
    if (!enabled || pkg !in packages || timeWindow != null) return false
    return when (action) {
        RuleAction.PRIORITIZE -> false
        // Its other conditions say what may pass; the rest is blocked.
        RuleAction.ALLOWLIST -> true
        RuleAction.BLOCK, RuleAction.STACK, RuleAction.THROTTLE, RuleAction.DIGEST ->
            title == null && text == null && anyText == null && exclude == null && sender == null &&
                !requiresAmount && minAmount == null && !requiresRedacted
    }
}

private const val TOP_APPS = 3

/** Below this many notifications an app is neither listed nor worth a rule. */
private const val MIN_NOISE = 5
