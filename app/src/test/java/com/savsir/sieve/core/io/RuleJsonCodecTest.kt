package com.savsir.sieve.core.io

import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.core.model.TimeWindow
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleJsonCodecTest {
    private fun sample(text: String = "harcama") = Rule(
        id = 7,
        name = "Sample",
        packages = setOf("com.b", "com.a"),
        text = TextCondition(MatchMode.REGEX, text),
        requiresAmount = true,
        action = RuleAction.PRIORITIZE,
        level = Level.CRITICAL,
        source = RuleSource.USER,
        hitCount = 5,
        lastHitAt = 123L,
    )

    @Test
    fun roundTrip() {
        val json = RuleJsonCodec.encode(listOf(sample()))
        assertTrue(json.contains("\"version\""))
        assertFalse(json.contains("hitCount"))
        assertFalse(json.contains("lastHitAt"))
        assertFalse(json.contains("\"id\""))
        val back = RuleJsonCodec.decode(json).getOrThrow()
        assertEquals(1, back.size)
        assertEquals(sample().identityKey(), back[0].identityKey())
        assertEquals("Sample", back[0].name)
        assertEquals(Level.CRITICAL, back[0].level)
    }

    @Test
    fun decodeIgnoresUnknownKeys() {
        val json = """{"version":1,"future":true,"rules":[{"name":"X","action":"BLOCK","extra":1}]}"""
        val rules = RuleJsonCodec.decode(json).getOrThrow()
        assertEquals(1, rules.size)
        assertEquals("X", rules[0].name)
    }

    @Test
    fun decodeGarbageIsFailure() {
        assertTrue(RuleJsonCodec.decode("not json at all").isFailure)
    }

    @Test
    fun importSetsSourceImportAndZeroId() {
        val json = """{"version":1,"rules":[{"id":99,"name":"X","action":"BLOCK","source":"USER","hitCount":4,"lastHitAt":5}]}"""
        val r = RuleJsonCodec.decode(json).getOrThrow().single()
        assertEquals(RuleSource.IMPORT, r.source)
        assertEquals(0L, r.id)
        assertEquals(0L, r.hitCount)
        assertEquals(null, r.lastHitAt)
    }

    @Test
    fun dedupeDropsIdentical() {
        val existing = listOf(sample())
        val incoming = listOf(sample().copy(id = 0, name = "Renamed"), sample(text = "other"))
        val kept = RuleJsonCodec.dedupe(existing, incoming)
        assertEquals(1, kept.size)
        assertEquals("other", kept[0].text?.pattern)
    }

    @Test
    fun dedupeKeepsRulesWithDifferentTimeWindows() {
        val morning = sample().copy(timeWindow = TimeWindow(480, 720, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)))
        val evening = sample().copy(timeWindow = TimeWindow(1080, 1320, emptySet()))
        val sameAsMorning = sample().copy(timeWindow = TimeWindow(480, 720, setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)))
        assertEquals(
            listOf(morning, evening, sample()),
            RuleJsonCodec.dedupe(emptyList(), listOf(morning, evening, sameAsMorning, sample())),
        )
    }

    @Test
    fun minAmountSurvivesImportAndSeparatesRules() {
        val large = sample().copy(minAmount = 1_000L)
        assertEquals(1_000L, RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(large))).getOrThrow().single().minAmount)
        assertEquals(listOf(large), RuleJsonCodec.dedupe(listOf(sample()), listOf(large)))
    }

    @Test
    fun importNormalizesMinAmount() {
        fun import(rule: Rule) = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule))).getOrThrow().single()
        val noSwitch = import(sample().copy(requiresAmount = false, minAmount = 500L))
        assertTrue(noSwitch.requiresAmount)
        assertEquals(500L, noSwitch.minAmount)
        assertEquals(null, import(sample().copy(minAmount = -5L)).minAmount)
    }

    @Test
    fun invalidRegexImportedAsIs() {
        val bad = sample(text = "(unclosed")
        val back = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(bad))).getOrThrow()
        assertEquals(1, back.size)
        assertNotNull(ConditionMatcher().regexError(back[0].text!!.pattern))
    }

    @Test
    fun dedupeDropsDuplicatesWithinIncoming() {
        val kept = RuleJsonCodec.dedupe(emptyList(), listOf(sample(), sample().copy(name = "Copy"), sample(text = "other")))
        assertEquals(2, kept.size)
        assertEquals("Sample", kept[0].name)
    }

    @Test
    fun importIgnoresLegacyWeightAndPinned() {
        val legacy = RuleJsonCodec.encode(listOf(sample().copy(level = Level.HIGH)))
            .replace("\"level\"", "\"weight\": 40, \"pinnedCritical\": true, \"level\"")
        assertEquals(Level.HIGH, RuleJsonCodec.decode(legacy).getOrThrow()[0].level)
    }

    @Test
    fun importClearsFieldsOfOtherActions() {
        val block = sample().copy(
            action = RuleAction.BLOCK,
            throttleWindowMs = 120_000L,
        )
        val back = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(block))).getOrThrow()[0]
        assertEquals(null, back.level)
        assertEquals(null, back.throttleWindowMs)
        val thr = sample().copy(action = RuleAction.THROTTLE, throttleWindowMs = 5L)
        val t = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(thr))).getOrThrow()[0]
        assertEquals(60_000L, t.throttleWindowMs)
    }

    @Test
    fun importCapsAt500() {
        val many = (1..600).map { sample("t$it") }
        val back = RuleJsonCodec.decode(RuleJsonCodec.encode(many)).getOrThrow()
        assertEquals(500, back.size)
    }

    @Test
    fun newRuleFieldsRoundTripAndAffectDedupe() {
        val base = sample().copy(
            action = RuleAction.THROTTLE,
            level = null,
            throttleWindowMs = 60_000L,
            anyText = TextCondition(MatchMode.CONTAINS, "acil"),
            exclude = TextCondition(MatchMode.REGEX, "iptal"),
            throttlePerApp = true,
        )
        val back = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(base))).getOrThrow().single()
        assertEquals(base.anyText, back.anyText)
        assertEquals(base.exclude, back.exclude)
        assertTrue(back.throttlePerApp)
        assertEquals(base.identityKey(), back.identityKey())

        val diffAnyText = base.copy(anyText = TextCondition(MatchMode.CONTAINS, "diger"))
        val diffExclude = base.copy(exclude = TextCondition(MatchMode.REGEX, "iade"))
        val diffPerApp = base.copy(throttlePerApp = false)
        assertEquals(
            listOf(diffAnyText, diffExclude, diffPerApp),
            RuleJsonCodec.dedupe(listOf(base), listOf(diffAnyText, diffExclude, diffPerApp)),
        )
    }

    @Test
    fun searchFieldsRoundTripAndAffectDedupe() {
        val base = sample().copy(anyText = TextCondition(MatchMode.CONTAINS, "anne"))
        val sender = base.copy(anyText = TextCondition(MatchMode.CONTAINS, "anne", setOf(TextField.SENDER)))
        val back = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(sender))).getOrThrow().single()
        assertEquals(sender.anyText, back.anyText)
        assertFalse(RuleJsonCodec.encode(listOf(base)).contains("fields"))
        // The default fields are the same rule as no fields.
        val explicitDefault = base.copy(anyText = base.anyText!!.copy(fields = TextCondition.DEFAULT_FIELDS))
        assertEquals(base.identityKey(), explicitDefault.identityKey())
        assertEquals(listOf(sender), RuleJsonCodec.dedupe(listOf(base), listOf(sender, explicitDefault)))
    }

    @Test
    fun throttlePerAppClearedForNonThrottleActionsAndDigestRoundTrips() {
        val block = sample().copy(action = RuleAction.BLOCK, throttlePerApp = true)
        val importedBlock = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(block))).getOrThrow().single()
        assertFalse(importedBlock.throttlePerApp)

        val digest = sample().copy(action = RuleAction.DIGEST, level = null)
        val importedDigest = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(digest))).getOrThrow().single()
        assertEquals(RuleAction.DIGEST, importedDigest.action)
    }

    @Test
    fun backupEncodeAndDecodeWithAndWithoutSettings() {
        val settings = BackupSettings(
            historyRetentionDays = 14,
            levelColors = mapOf(Level.CRITICAL to 0xFF0000),
            unmonitoredPackages = setOf("com.noise"),
            ignoredNoisyPackages = setOf("com.spam"),
            hideOriginalOnPrioritize = true,
            criticalRepeatMinutes = 5,
            digestTimesMinutes = listOf(480, 1200),
        )
        val v2Json = RuleJsonCodec.encodeBackup(listOf(sample()), settings)
        val v2Payload = RuleJsonCodec.decodeBackup(v2Json).getOrThrow()
        assertEquals(2, v2Payload.version)
        assertEquals(1, v2Payload.rules.size)
        assertEquals(settings, v2Payload.settings)

        val v1Json = RuleJsonCodec.encodeBackup(listOf(sample()), null)
        assertFalse(v1Json.contains("\"settings\""))
        val v1Payload = RuleJsonCodec.decodeBackup(v1Json).getOrThrow()
        assertEquals(1, v1Payload.version)
        assertEquals(null, v1Payload.settings)
    }

    @Test
    fun decodeBackupSanitizesInvalidSettings() {
        val raw = """
            {
              "version": 2,
              "rules": [],
              "settings": {
                "historyRetentionDays": 10,
                "unmonitoredPackages": ["com.ok", "  "],
                "ignoredNoisyPackages": ["", "com.spam"],
                "criticalRepeatMinutes": 3,
                "digestTimesMinutes": [-5, 1200, 480, 1200, 1500, 60, 120, 300]
              }
            }
        """.trimIndent()
        val settings = RuleJsonCodec.decodeBackup(raw).getOrThrow().settings!!
        assertEquals(null, settings.historyRetentionDays)
        assertEquals(setOf("com.ok"), settings.unmonitoredPackages)
        assertEquals(setOf("com.spam"), settings.ignoredNoisyPackages)
        assertEquals(null, settings.criticalRepeatMinutes)
        assertEquals(listOf(60, 120, 300, 480), settings.digestTimesMinutes)

        val allBadDigest = """{"version":2,"rules":[],"settings":{"digestTimesMinutes":[-1,1440]}}"""
        assertEquals(null, RuleJsonCodec.decodeBackup(allBadDigest).getOrThrow().settings!!.digestTimesMinutes)
    }

    @Test
    fun v2StampedForNewRuleFeaturesAndUnsupportedVersionRejected() {
        val digestRule = sample().copy(action = RuleAction.DIGEST, level = null)
        val encoded = RuleJsonCodec.encodeBackup(listOf(digestRule), null)
        assertEquals(2, RuleJsonCodec.decodeBackup(encoded).getOrThrow().version)

        val unsupported = """{"version":99,"rules":[]}"""
        assertTrue(RuleJsonCodec.decodeBackup(unsupported).isFailure)
    }

    @Test
    fun brokenThrottleAndPrioritizeSanitizedSafely() {
        val raw = """
            {
              "version": 2,
              "rules": [
                {"name": "BadThrottle", "action": "THROTTLE", "enabled": true},
                {"name": "MissingLevel", "action": "PRIORITIZE", "enabled": true}
              ]
            }
        """.trimIndent()
        val rules = RuleJsonCodec.decodeBackup(raw).getOrThrow().rules
        assertFalse(rules[0].enabled)
        assertEquals(Level.NORMAL, rules[1].level)
    }
}
