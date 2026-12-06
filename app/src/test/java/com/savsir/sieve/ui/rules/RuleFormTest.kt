package com.savsir.sieve.ui.rules

import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TimeWindow
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleFormTest {
    private val matcher = ConditionMatcher()

    private fun valid() = RuleForm.from(
        Rule(
            name = "Bank",
            packages = setOf("com.bank"),
            action = RuleAction.PRIORITIZE,
            level = Level.HIGH,
        )
    )

    @Test
    fun emptyNameRejected() {
        val errors = valid().copy(name = "   ").validate(matcher)
        assertTrue(RuleFormError.NAME_EMPTY in errors)
    }

    @Test
    fun prioritizeNeedsLevel() {
        val errors = valid().copy(level = null).validate(matcher)
        assertTrue(RuleFormError.LEVEL_REQUIRED in errors)
        assertFalse(RuleFormError.LEVEL_REQUIRED in valid().copy(action = RuleAction.BLOCK, level = null).validate(matcher))
    }

    @Test
    fun throttleNeedsWindow() {
        val base = valid().copy(action = RuleAction.THROTTLE, level = null)
        assertTrue(RuleFormError.THROTTLE_WINDOW_REQUIRED in base.copy(throttleMinutes = "").validate(matcher))
        assertTrue(RuleFormError.THROTTLE_WINDOW_REQUIRED in base.copy(throttleMinutes = "0").validate(matcher))
        assertTrue(base.copy(throttleMinutes = "15").validate(matcher).isEmpty())
        assertEquals(15 * 60_000L, base.copy(throttleMinutes = "15").toRule().throttleWindowMs)
    }

    @Test
    fun invalidRegexReported() {
        val errors = valid().copy(
            anyTextMode = MatchMode.REGEX, anyTextPattern = "[",
            titleMode = MatchMode.REGEX, titlePattern = "([",
            textMode = MatchMode.REGEX, textPattern = "(",
            senderMode = MatchMode.REGEX, senderPattern = "*a",
            excludeMode = MatchMode.REGEX, excludePattern = "(?",
        ).validate(matcher)
        assertTrue(RuleFormError.INVALID_ANY_TEXT_REGEX in errors)
        assertTrue(RuleFormError.INVALID_TITLE_REGEX in errors)
        assertTrue(RuleFormError.INVALID_TEXT_REGEX in errors)
        assertTrue(RuleFormError.INVALID_SENDER_REGEX in errors)
        assertTrue(RuleFormError.INVALID_EXCLUDE_REGEX in errors)
        // The same pattern in CONTAINS mode is plain text.
        assertTrue(valid().copy(titleMode = MatchMode.CONTAINS, titlePattern = "([").validate(matcher).isEmpty())
        assertTrue(valid().copy(anyTextMode = MatchMode.CONTAINS, anyTextPattern = "[").validate(matcher).isEmpty())
        assertTrue(valid().copy(excludeMode = MatchMode.CONTAINS, excludePattern = "(?").validate(matcher).isEmpty())
    }

    @Test
    fun noConditionRejected() {
        val none = valid().copy(packages = emptySet())
        assertEquals(listOf(RuleFormError.NO_CONDITION), none.validate(matcher))
        assertEquals(listOf(RuleFormError.NO_CONDITION), none.copy(excludePattern = "promo").validate(matcher))
        assertTrue(none.copy(anyTextPattern = "urgent").validate(matcher).isEmpty())
        assertTrue(none.copy(requiresAmount = true).validate(matcher).isEmpty())
        assertTrue(none.copy(timeEnabled = true).validate(matcher).isEmpty())
        assertTrue(none.copy(senderPattern = "x").validate(matcher).isEmpty())
    }

    @Test
    fun roundTripFromRule() {
        val rule = Rule(
            id = 42,
            name = "Night",
            enabled = false,
            packages = setOf("com.bank", SMS_PACKAGE_TOKEN),
            title = TextCondition(MatchMode.CONTAINS, "otp"),
            text = TextCondition(MatchMode.REGEX, "\\d{6}"),
            sender = TextCondition(MatchMode.CONTAINS, "bank"),
            anyText = TextCondition(MatchMode.CONTAINS, "transfer"),
            exclude = TextCondition(MatchMode.REGEX, "promo|ads"),
            requiresAmount = true,
            minAmount = 1_000L,
            requiresRedacted = true,
            timeWindow = TimeWindow(22 * 60, 7 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            action = RuleAction.PRIORITIZE,
            level = Level.CRITICAL,
            source = RuleSource.PRESET,
            presetId = "fin.test",
            hitCount = 7,
            lastHitAt = 1234L,
        )
        assertEquals(rule, RuleForm.from(rule).toRule())

        val throttle = Rule(
            id = 3,
            name = "Chatty",
            packages = setOf("com.chat"),
            action = RuleAction.THROTTLE,
            throttleWindowMs = 10 * 60_000L,
            throttlePerApp = true,
        )
        assertEquals(throttle, RuleForm.from(throttle).toRule())

        val digest = Rule(
            id = 4,
            name = "News",
            packages = setOf("com.news"),
            action = RuleAction.DIGEST,
        )
        assertEquals(digest, RuleForm.from(digest).toRule())
        assertTrue(RuleForm.from(digest).validate(matcher).isEmpty())
    }

    @Test
    fun minAmountIsOptionalAndNeedsTheAmountSwitch() {
        val form = valid().copy(requiresAmount = true, minAmount = "1000")
        assertEquals(1_000L, form.toRule().minAmount)
        assertEquals(null, form.copy(minAmount = "").toRule().minAmount)
        assertEquals(null, form.copy(minAmount = "0").toRule().minAmount)
        assertEquals(null, form.copy(requiresAmount = false).toRule().minAmount)
    }

    @Test
    fun toRuleClearsFieldsOfOtherActions() {
        val form = valid().copy(
            level = Level.CRITICAL, throttleMinutes = "10", throttlePerApp = true,
        )
        val block = form.copy(action = RuleAction.BLOCK).toRule()
        assertEquals(null, block.level)
        assertEquals(null, block.throttleWindowMs)
        assertFalse(block.throttlePerApp)

        val prioritize = form.toRule()
        assertEquals(Level.CRITICAL, prioritize.level)
        assertEquals(null, prioritize.throttleWindowMs)
        assertFalse(prioritize.throttlePerApp)

        val digest = form.copy(action = RuleAction.DIGEST).toRule()
        assertEquals(null, digest.level)
        assertEquals(null, digest.throttleWindowMs)
        assertFalse(digest.throttlePerApp)

        val throttle = form.copy(action = RuleAction.THROTTLE).toRule()
        assertEquals(10 * 60_000L, throttle.throttleWindowMs)
        assertEquals(null, throttle.level)
        assertTrue(throttle.throttlePerApp)
    }
}
