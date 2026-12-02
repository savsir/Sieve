package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TimeWindow
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionMatcherTest {
    private val matcher = ConditionMatcher()
    private val zone = ZoneId.of("Europe/Istanbul")

    // 2026-11-30 is a Monday, 2026-12-01 is a Tuesday.
    private val now = ZonedDateTime.of(2026, 12, 1, 12, 0, 0, 0, zone)

    private fun snap(
        pkg: String = "com.example.app",
        title: String = "",
        text: String = "",
        sender: String? = null,
        isSms: Boolean = false,
        isRedacted: Boolean = false,
    ) = NotificationSnapshot(
        key = "k",
        packageName = pkg,
        appLabel = "App",
        title = title,
        text = text,
        sender = sender,
        postedAt = 0L,
        isSms = isSms,
        isRedacted = isRedacted,
    )

    private fun rule(
        packages: Set<String> = emptySet(),
        title: TextCondition? = null,
        text: TextCondition? = null,
        sender: TextCondition? = null,
        requiresAmount: Boolean = false,
        requiresRedacted: Boolean = false,
        timeWindow: TimeWindow? = null,
    ) = Rule(
        name = "r",
        packages = packages,
        title = title,
        text = text,
        sender = sender,
        requiresAmount = requiresAmount,
        requiresRedacted = requiresRedacted,
        timeWindow = timeWindow,
        action = RuleAction.BLOCK,
    )

    @Test
    fun containsIsCaseAndTurkishInsensitive() {
        val r = rule(text = TextCondition(MatchMode.CONTAINS, "harcama"))
        assertTrue(matcher.matches(r, snap(text = "HARCAMA YAPILDI"), now))
        assertFalse(matcher.matches(r, snap(text = "Merhaba"), now))
    }

    @Test
    fun regexMatchesFoldedText() {
        val r = rule(text = TextCondition(MatchMode.REGEX, "harcama|islem"))
        assertTrue(matcher.matches(r, snap(text = "KARTINIZLA İŞLEM YAPILDI"), now))
    }

    @Test
    fun regexMatchesRawText() {
        val r = rule(text = TextCondition(MatchMode.REGEX, "şifre\\s+değişti"))
        assertTrue(matcher.matches(r, snap(text = "Şifre değişti"), now))
    }

    @Test
    fun invalidRegexIsNonMatch() {
        val r = rule(text = TextCondition(MatchMode.REGEX, "(unclosed"))
        assertFalse(matcher.matches(r, snap(text = "(unclosed"), now))
        assertNotNull(matcher.regexError("(unclosed"))
        assertNull(matcher.regexError("abc|def"))
    }

    @Test
    fun emptyPackagesMatchesAll() {
        assertTrue(matcher.matches(rule(), snap(pkg = "any.pkg"), now))
    }

    @Test
    fun packageFilter() {
        val r = rule(packages = setOf("com.bank"))
        assertTrue(matcher.matches(r, snap(pkg = "com.bank"), now))
        assertFalse(matcher.matches(r, snap(pkg = "com.other"), now))
    }

    @Test
    fun smsTokenMatchesSmsSnapshot() {
        val r = rule(packages = setOf(SMS_PACKAGE_TOKEN))
        assertTrue(matcher.matches(r, snap(pkg = "com.google.android.apps.messaging", isSms = true), now))
        assertFalse(matcher.matches(r, snap(pkg = "com.google.android.apps.messaging", isSms = false), now))
    }

    @Test
    fun senderFallsBackToTitle() {
        val r = rule(sender = TextCondition(MatchMode.CONTAINS, "ahmet"))
        assertTrue(matcher.matches(r, snap(title = "Ahmet", sender = null), now))
        assertTrue(matcher.matches(r, snap(title = "Other", sender = "AHMET Y."), now))
        assertFalse(matcher.matches(r, snap(title = "Ahmet", sender = "Mehmet"), now))
    }

    @Test
    fun amountFormats() {
        listOf("1.250,00 TL", "₺1.250", "TRY 50,00", "\$12.99", "12,50 EUR", "100TL").forEach {
            assertTrue(it, ConditionMatcher.hasAmount(it))
        }
        listOf("Saat 12:30", "Kod: 482913", "TLC").forEach {
            assertFalse(it, ConditionMatcher.hasAmount(it))
        }
        val r = rule(requiresAmount = true)
        assertTrue(matcher.matches(r, snap(title = "Harcama", text = "150 TL"), now))
        assertFalse(matcher.matches(r, snap(title = "Kod", text = "482913"), now))
    }

    @Test
    fun requiresRedacted() {
        val r = rule(requiresRedacted = true)
        assertTrue(matcher.matches(r, snap(isRedacted = true), now))
        assertFalse(matcher.matches(r, snap(isRedacted = false), now))
    }

    @Test
    fun blankPatternCountsAsNoCondition() {
        val r = rule(text = TextCondition(MatchMode.CONTAINS, "  "))
        assertTrue(matcher.matches(r, snap(text = "anything"), now))
    }

    @Test
    fun timeWindowSameDay() {
        val r = rule(timeWindow = TimeWindow(9 * 60, 17 * 60, emptySet()))
        assertTrue(matcher.matches(r, snap(), ZonedDateTime.of(2026, 12, 1, 12, 0, 0, 0, zone)))
        assertFalse(matcher.matches(r, snap(), ZonedDateTime.of(2026, 12, 1, 18, 0, 0, 0, zone)))
    }

    @Test
    fun timeWindowOvernightUsesStartDay() {
        val r = rule(timeWindow = TimeWindow(22 * 60, 6 * 60, setOf(DayOfWeek.MONDAY)))
        // Tuesday 03:00 belongs to Monday's window.
        assertTrue(matcher.matches(r, snap(), ZonedDateTime.of(2026, 12, 1, 3, 0, 0, 0, zone)))
        // Monday 03:00 belongs to Sunday's window.
        assertFalse(matcher.matches(r, snap(), ZonedDateTime.of(2026, 11, 30, 3, 0, 0, 0, zone)))
        // Monday 23:00 is in Monday's window.
        assertTrue(matcher.matches(r, snap(), ZonedDateTime.of(2026, 11, 30, 23, 0, 0, 0, zone)))
    }
}
