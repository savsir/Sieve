package com.savsir.sieve.data.rules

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
import org.junit.Test

class RuleEntityMapperTest {
    @Test
    fun roundTripsAllFields() {
        val rule = Rule(
            id = 42,
            name = "Bank OTP",
            enabled = false,
            packages = setOf(SMS_PACKAGE_TOKEN, "com.example.bank"),
            title = TextCondition(MatchMode.CONTAINS, "otp"),
            text = TextCondition(MatchMode.REGEX, "\\d{6}"),
            sender = TextCondition(MatchMode.CONTAINS, "BANK"),
            requiresAmount = true,
            minAmount = 1_000L,
            requiresRedacted = true,
            timeWindow = TimeWindow(22 * 60, 6 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)),
            action = RuleAction.PRIORITIZE,
            level = Level.CRITICAL,
            throttleWindowMs = 60_000L,
            source = RuleSource.PRESET,
            presetId = "preset.bank",
            hitCount = 7,
            lastHitAt = 123456789L,
            anyText = TextCondition(MatchMode.CONTAINS, "code"),
            exclude = TextCondition(MatchMode.REGEX, "promo|ads"),
            throttlePerApp = true,
        )
        assertEquals(rule, rule.toEntity().toModel())
    }

    @Test
    fun roundTripsNullsAndDefaults() {
        val rule = Rule(name = "Minimal", action = RuleAction.BLOCK)
        assertEquals(rule, rule.toEntity().toModel())
    }

    @Test
    fun roundTripsDigestAndThrottlePerApp() {
        val digest = Rule(
            name = "News Digest",
            packages = setOf("com.news.app"),
            anyText = TextCondition(MatchMode.CONTAINS, "breaking"),
            exclude = TextCondition(MatchMode.CONTAINS, "sponsored"),
            action = RuleAction.DIGEST,
        )
        val throttle = Rule(
            name = "Per-app Throttle",
            action = RuleAction.THROTTLE,
            throttleWindowMs = 30_000L,
            throttlePerApp = true,
        )
        assertEquals(digest, digest.toEntity().toModel())
        assertEquals(throttle, throttle.toEntity().toModel())
    }
}
