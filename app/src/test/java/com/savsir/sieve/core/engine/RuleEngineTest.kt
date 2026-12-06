package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.TextCondition
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private var clockMs = 0L
    private val engine = RuleEngine(ConditionMatcher(), ThrottleTracker { clockMs })
    private val now = ZonedDateTime.of(2026, 12, 1, 12, 0, 0, 0, ZoneId.of("Europe/Istanbul"))

    private fun snap(
        title: String = "hello",
        text: String = "",
        pkg: String = "com.example.app",
    ) = NotificationSnapshot(
        key = "k",
        packageName = pkg,
        appLabel = "App",
        title = title,
        text = text,
        sender = null,
        postedAt = 0L,
        isSms = false,
        isRedacted = false,
    )

    private fun rule(
        id: Long,
        action: RuleAction,
        level: Level? = null,
        enabled: Boolean = true,
        throttleMs: Long? = null,
        throttlePerApp: Boolean = false,
        name: String = "r$id",
    ) = Rule(
        id = id,
        name = name,
        enabled = enabled,
        action = action,
        level = level,
        throttleWindowMs = throttleMs,
        throttlePerApp = throttlePerApp,
    )

    private fun eval(rules: List<Rule>, n: NotificationSnapshot = snap()) = engine.evaluate(n, rules, now)

    @Test
    fun prioritizeBeatsBlock() {
        val d = eval(listOf(rule(1, RuleAction.BLOCK), rule(2, RuleAction.PRIORITIZE, Level.HIGH)))
        assertTrue(d is Decision.Prioritize)
        assertEquals(Level.HIGH, (d as Decision.Prioritize).level)
        assertEquals(listOf(1L, 2L), d.matchedRuleIds)
    }

    @Test
    fun eachLevelIsPostedAsIs() {
        Level.entries.forEach { level ->
            val d = eval(listOf(rule(1, RuleAction.PRIORITIZE, level)))
            assertEquals(level, (d as Decision.Prioritize).level)
        }
    }

    @Test
    fun normalRuleBeatsBlock() {
        val d = eval(listOf(rule(1, RuleAction.BLOCK), rule(2, RuleAction.PRIORITIZE, Level.NORMAL)))
        assertEquals(Level.NORMAL, (d as Decision.Prioritize).level)
    }

    @Test
    fun twoNormalRulesStayNormal() {
        val d = eval(listOf(rule(1, RuleAction.PRIORITIZE, Level.NORMAL), rule(2, RuleAction.PRIORITIZE, Level.NORMAL)))
        assertEquals(Level.NORMAL, (d as Decision.Prioritize).level)
    }

    @Test
    fun highestMatchedLevelWins() {
        val d = eval(
            listOf(
                rule(1, RuleAction.PRIORITIZE, Level.HIGH),
                rule(2, RuleAction.PRIORITIZE, Level.CRITICAL),
                rule(3, RuleAction.PRIORITIZE, Level.NORMAL),
            ),
        )
        assertEquals(Level.CRITICAL, (d as Decision.Prioritize).level)
    }

    @Test
    fun prioritizeWithoutLevelFallsBackToNormal() {
        val d = eval(listOf(rule(1, RuleAction.BLOCK), rule(2, RuleAction.PRIORITIZE, level = null)))
        assertEquals(Level.NORMAL, (d as Decision.Prioritize).level)
    }

    @Test
    fun reasonIsHighestLevelRule() {
        val d = eval(
            listOf(
                rule(1, RuleAction.PRIORITIZE, Level.NORMAL, name = "low"),
                rule(2, RuleAction.PRIORITIZE, Level.HIGH, name = "high"),
            ),
        )
        assertEquals("high", (d as Decision.Prioritize).reasonRuleName)
    }

    @Test
    fun disabledRuleIgnored() {
        val d = eval(listOf(rule(1, RuleAction.BLOCK, enabled = false)))
        assertTrue(d is Decision.Pass)
        assertEquals(emptyList<Long>(), d.matchedRuleIds)
    }

    @Test
    fun blockBeforeStack() {
        val d = eval(listOf(rule(1, RuleAction.STACK), rule(2, RuleAction.BLOCK)))
        assertTrue(d is Decision.Block)
    }

    @Test
    fun throttleFirstPassesThenThrottles() {
        val rules = listOf(rule(1, RuleAction.THROTTLE, throttleMs = 1000))
        clockMs = 10_000
        assertTrue(eval(rules) is Decision.Pass)
        clockMs = 10_500
        assertTrue(eval(rules) is Decision.Throttle)
        clockMs = 11_000
        assertTrue(eval(rules) is Decision.Pass)
    }

    @Test
    fun evaluatesFiftyRulesQuickly() {
        val rules = (1..50).map {
            Rule(
                id = it.toLong(),
                name = "r$it",
                text = TextCondition(MatchMode.REGEX, "token$it\\d+|other(word)?$it"),
                action = RuleAction.STACK,
            )
        }
        val start = System.nanoTime()
        repeat(1000) { i -> eval(rules, n = snap(title = "title $i", text = "some body text $i token7$i")) }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertTrue("took $elapsedMs ms", elapsedMs < 2000)
    }
    private fun allowlist(id: Long, pkg: String = "com.example.app", titleRegex: String = "siparis") =
        rule(id, RuleAction.ALLOWLIST).copy(
            packages = setOf(pkg),
            title = TextCondition(MatchMode.REGEX, titleRegex),
        )

    @Test
    fun allowlistBlocksNonMatchingFromItsApp() {
        val d = eval(listOf(allowlist(1)), snap(title = "Kampanya"))
        assertTrue(d is Decision.Block)
        assertEquals(listOf(1L), d.matchedRuleIds)
    }

    @Test
    fun allowlistPassesMatching() {
        val d = eval(listOf(allowlist(1)), snap(title = "Siparişini kargoya verdik"))
        assertTrue(d is Decision.Pass)
    }

    @Test
    fun allowlistIgnoresOtherApps() {
        val d = eval(listOf(allowlist(1, pkg = "com.other")), snap(title = "Kampanya"))
        assertTrue(d is Decision.Pass)
    }

    @Test
    fun allowlistWithoutAppsIsIgnored() {
        val d = eval(listOf(allowlist(1).copy(packages = emptySet())), snap(title = "Kampanya"))
        assertTrue(d is Decision.Pass)
    }

    @Test
    fun anyMatchingAllowlistOpensTheGate() {
        val d = eval(listOf(allowlist(1), allowlist(2, titleRegex = "kampanya")), snap(title = "Kampanya"))
        assertTrue(d is Decision.Pass)
    }

    @Test
    fun prioritizeBeatsAllowlist() {
        val rules = listOf(allowlist(1), rule(2, RuleAction.PRIORITIZE, Level.HIGH))
        assertTrue(eval(rules, snap(title = "Kampanya")) is Decision.Prioritize)
    }

    @Test
    fun allowedNotificationStillHitsBlockRules() {
        val rules = listOf(allowlist(1), rule(2, RuleAction.BLOCK))
        assertTrue(eval(rules, snap(title = "Siparis")) is Decision.Block)
    }

    @Test
    fun digestActionAndPrecedence() {
        val digestOnly = eval(listOf(rule(1, RuleAction.DIGEST)))
        assertTrue(digestOnly is Decision.Digest)
        assertEquals(listOf(1L), digestOnly.matchedRuleIds)

        assertTrue(eval(listOf(rule(1, RuleAction.STACK), rule(2, RuleAction.DIGEST))) is Decision.Digest)
        assertTrue(eval(listOf(rule(1, RuleAction.DIGEST), rule(2, RuleAction.BLOCK))) is Decision.Block)
        assertTrue(eval(listOf(rule(1, RuleAction.DIGEST), rule(2, RuleAction.PRIORITIZE, Level.NORMAL))) is Decision.Prioritize)
        clockMs = 1_000L
        assertTrue(eval(listOf(rule(1, RuleAction.DIGEST), rule(2, RuleAction.THROTTLE, throttleMs = 1000))) is Decision.Pass)
    }

    @Test
    fun perAppThrottleIsolatesPackagesAndInvokesCallback() {
        var latestSnapshot: Map<String, Long>? = null
        val trackedEngine = RuleEngine(ConditionMatcher(), ThrottleTracker { clockMs }) { latestSnapshot = it }
        val rules = listOf(rule(1, RuleAction.THROTTLE, throttleMs = 1000, throttlePerApp = true))

        clockMs = 5_000L
        assertTrue(trackedEngine.evaluate(snap(pkg = "com.a"), rules, now) is Decision.Pass)
        assertEquals(mapOf("1:com.a" to 5_000L), latestSnapshot)

        clockMs = 5_500L
        assertTrue(trackedEngine.evaluate(snap(pkg = "com.a"), rules, now) is Decision.Throttle)
        assertTrue(trackedEngine.evaluate(snap(pkg = "com.b"), rules, now) is Decision.Pass)
        assertEquals(mapOf("1:com.a" to 5_000L, "1:com.b" to 5_500L), latestSnapshot)
    }

    @Test
    fun multipleThrottleRulesEvaluatedTogether() {
        val rules = listOf(
            rule(1, RuleAction.THROTTLE, throttleMs = 1000),
            rule(2, RuleAction.THROTTLE, throttleMs = 5000),
        )
        clockMs = 10_000L
        assertTrue(eval(rules) is Decision.Pass)
        clockMs = 12_000L
        assertTrue(eval(rules) is Decision.Throttle)
        clockMs = 15_000L
        assertTrue(eval(rules) is Decision.Pass)
    }
}
