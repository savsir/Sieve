package com.savsir.sieve.ui.home

import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.data.history.AppDecisionCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklySummaryTest {
    private fun count(pkg: String, kind: DecisionKind, c: Int) = AppDecisionCount(pkg, "App $pkg", kind, c)

    private fun build(
        counts: List<AppDecisionCount>,
        rules: List<Rule> = emptyList(),
        unmonitored: Set<String> = emptySet(),
        ignored: Set<String> = emptySet(),
    ) = buildWeeklySummary(7, counts, rules, unmonitored, ignored)

    private fun suggests(rule: Rule): Boolean =
        build(listOf(count("a", DecisionKind.PASSED, 20)), listOf(rule))!!.topApps.single().suggestRule

    private val stackA = Rule(name = "r", packages = setOf("a"), action = RuleAction.STACK)

    @Test
    fun nothingToShow() {
        assertNull(build(emptyList()))
        assertNull(build(listOf(count("b", DecisionKind.PASSED, 2))))
    }

    @Test
    fun filteredCountsEverythingButPassed() {
        val s = build(
            listOf(
                count("a", DecisionKind.PRIORITIZED, 5),
                count("a", DecisionKind.BLOCKED, 3),
                count("b", DecisionKind.BLOCKED, 1),
                count("b", DecisionKind.STACKED, 2),
                count("b", DecisionKind.THROTTLED, 4),
                count("b", DecisionKind.DIGESTED, 6),
                count("b", DecisionKind.PASSED, 9),
            ),
        )!!
        assertEquals(
            listOf(5, 4, 2, 4, 6, 21),
            listOf(s.prioritized, s.blocked, s.stacked, s.throttled, s.digested, s.filtered),
        )
    }

    @Test
    fun digestedCountsAsQuietedInTopApps() {
        val s = build(listOf(count("a", DecisionKind.DIGESTED, 6)))!!
        assertEquals(6, s.digested)
        assertEquals(6, s.filtered)
        assertEquals(6, s.topApps.single().quieted)
        assertEquals(6, s.topApps.single().total)
    }

    @Test
    fun prioritizedAloneIsShownWithoutNoisyApps() {
        val s = build(listOf(count("a", DecisionKind.PRIORITIZED, 8), count("b", DecisionKind.PRIORITIZED, 2)))!!
        assertEquals(10, s.prioritized)
        assertEquals(10, s.filtered)
        assertTrue(s.topApps.isEmpty())
    }

    @Test
    fun importantIsFilteredButNotNoise() {
        val s = build(listOf(AppDecisionCount("a", "A", DecisionKind.BLOCKED, c = 10, important = 4)))!!
        assertEquals(10, s.filtered)
        assertEquals(6, s.topApps.single().quieted)
    }

    @Test
    fun ignoredAppMakesRoomButStaysInTotals() {
        val counts = listOf("a", "b", "c", "d").mapIndexed { i, pkg -> count(pkg, DecisionKind.BLOCKED, 40 - i) }
        val s = build(counts, ignored = setOf("a"))!!
        assertEquals(listOf("b", "c", "d"), s.topApps.map { it.packageName })
        assertEquals(40 + 39 + 38 + 37, s.filtered)
    }

    @Test
    fun ranksThreeNoisiestAppsIgnoringPrioritized() {
        val s = build(
            listOf(
                count("a", DecisionKind.PASSED, 10),
                count("b", DecisionKind.BLOCKED, 20),
                count("b", DecisionKind.PASSED, 5),
                count("c", DecisionKind.PRIORITIZED, 90),
                count("c", DecisionKind.PASSED, 6),
                count("d", DecisionKind.PASSED, 7),
            ),
        )!!
        assertEquals(listOf("b", "a", "d"), s.topApps.map { it.packageName })
        assertEquals(25, s.topApps.first().total)
        assertEquals(20, s.topApps.first().quieted)
    }

    @Test
    fun suggestsOnlyWhenEnoughGetsThrough() {
        val s = build(listOf(count("a", DecisionKind.BLOCKED, 20), count("b", DecisionKind.PASSED, 10)))!!
        assertEquals(listOf(false, true), s.topApps.map { it.suggestRule })
    }

    @Test
    fun noSuggestionOnceAppIsHandled() {
        assertFalse(suggests(stackA))
        assertFalse(suggests(stackA.copy(action = RuleAction.DIGEST)))
        assertFalse(suggests(stackA.copy(action = RuleAction.ALLOWLIST, title = TextCondition(MatchMode.CONTAINS, "x"))))
        val s = build(listOf(count("a", DecisionKind.PASSED, 20)), unmonitored = setOf("a"))!!
        assertFalse(s.topApps.single().suggestRule)
    }

    @Test
    fun partialOrUnrelatedRulesDoNotHideSuggestion() {
        assertTrue(suggests(stackA.copy(enabled = false)))
        assertTrue(suggests(stackA.copy(packages = setOf("b"))))
        assertTrue(suggests(stackA.copy(title = TextCondition(MatchMode.CONTAINS, "x"))))
        assertTrue(suggests(stackA.copy(anyText = TextCondition(MatchMode.CONTAINS, "x"))))
        assertTrue(suggests(stackA.copy(exclude = TextCondition(MatchMode.CONTAINS, "x"))))
        assertTrue(suggests(stackA.copy(action = RuleAction.DIGEST, exclude = TextCondition(MatchMode.CONTAINS, "x"))))
        assertTrue(suggests(stackA.copy(action = RuleAction.PRIORITIZE)))
    }
}
