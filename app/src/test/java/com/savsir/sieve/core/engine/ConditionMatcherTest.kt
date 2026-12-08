package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.core.model.TimeWindow
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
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
        anyText: TextCondition? = null,
        exclude: TextCondition? = null,
        sender: TextCondition? = null,
        requiresAmount: Boolean = false,
        minAmount: Long? = null,
        requiresRedacted: Boolean = false,
        timeWindow: TimeWindow? = null,
    ) = Rule(
        name = "r",
        packages = packages,
        title = title,
        text = text,
        sender = sender,
        requiresAmount = requiresAmount,
        minAmount = minAmount,
        requiresRedacted = requiresRedacted,
        timeWindow = timeWindow,
        action = RuleAction.BLOCK,
        anyText = anyText,
        exclude = exclude,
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
    fun firstAmountParsesNumberFormats() {
        mapOf(
            "80 TL" to 80.0,
            "15000 TL" to 15_000.0,
            "15.000 TL" to 15_000.0,
            "1.250,50 TL" to 1_250.5,
            "\$1,250.50" to 1_250.5,
            "1.250.000 TL" to 1_250_000.0,
            "\$12.99" to 12.99,
            "TRY 50,00" to 50.0,
            "1234 ile biten kart ₺80" to 80.0,
            "Kart 1234 ₺80,00" to 80.0,
            "15.000 TL 3 taksit" to 15_000.0,
        ).forEach { (text, expected) ->
            assertEquals(text, expected, ConditionMatcher.firstAmount(text)!!, 0.001)
        }
        assertNull(ConditionMatcher.firstAmount("Kod: 482913"))
    }

    @Test
    fun minAmountComparesTheFirstAmount() {
        val r = rule(requiresAmount = true, minAmount = 1_000L)
        assertTrue(matcher.matches(r, snap(text = "15.000,00 TL harcama yapıldı"), now))
        assertTrue(matcher.matches(r, snap(text = "1.000 TL harcama yapıldı"), now))
        assertFalse(matcher.matches(r, snap(text = "999,99 TL harcama yapıldı"), now))
        assertFalse(matcher.matches(r, snap(text = "80 TL harcama yapıldı. Kalan limit: 45.000 TL"), now))
        assertFalse(matcher.matches(r, snap(text = "Harcama yapıldı"), now))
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

    @Test
    fun anyTextMatchesTitleOrText() {
        val r = rule(anyText = TextCondition(MatchMode.CONTAINS, "acil"))
        assertTrue(matcher.matches(r, snap(title = "Acil durum", text = "detay"), now))
        assertTrue(matcher.matches(r, snap(title = "Bilgi", text = "ACİL işlem"), now))
        assertFalse(matcher.matches(r, snap(title = "Bilgi", text = "normal"), now))
        assertTrue(matcher.matches(rule(anyText = TextCondition(MatchMode.CONTAINS, "  ")), snap(), now))
    }

    @Test
    fun anyTextSearchesOnlySelectedFields() {
        val senderOnly = rule(anyText = TextCondition(MatchMode.CONTAINS, "anne", setOf(TextField.SENDER)))
        assertTrue(matcher.matches(senderOnly, snap(title = "Aile", text = "selam", sender = "Anne"), now))
        assertFalse(matcher.matches(senderOnly, snap(title = "Aile", text = "anne aradı", sender = "Baba"), now))
        // Without a sender the title stands in for it.
        assertTrue(matcher.matches(senderOnly, snap(title = "Anne", text = "selam"), now))

        val textOrSender = rule(
            anyText = TextCondition(MatchMode.CONTAINS, "acil", setOf(TextField.TEXT, TextField.SENDER)),
        )
        assertTrue(matcher.matches(textOrSender, snap(title = "Grup", text = "acil gel", sender = "Ali"), now))
        assertTrue(matcher.matches(textOrSender, snap(title = "Grup", text = "selam", sender = "Acil Servis"), now))
        assertFalse(matcher.matches(textOrSender, snap(title = "Acil", text = "selam", sender = "Ali"), now))

        // An empty set falls back to title or text.
        val empty = rule(anyText = TextCondition(MatchMode.CONTAINS, "acil", emptySet()))
        assertTrue(matcher.matches(empty, snap(title = "Acil", text = "x"), now))
    }

    @Test
    fun excludePreventsMatchOnTitleOrText() {
        val r = rule(
            anyText = TextCondition(MatchMode.CONTAINS, "harcama"),
            exclude = TextCondition(MatchMode.REGEX, "iade|iptal"),
        )
        assertTrue(matcher.matches(r, snap(title = "Harcama", text = "100 TL"), now))
        assertFalse(matcher.matches(r, snap(title = "Harcama İptal", text = "100 TL"), now))
        assertFalse(matcher.matches(r, snap(title = "Harcama", text = "tutar iade edildi"), now))
        assertTrue(matcher.matches(rule(exclude = TextCondition(MatchMode.CONTAINS, "  ")), snap(text = "anything"), now))
    }

    @Test
    fun catastrophicRegexIsStoppedByStepBudget() {
        val r = rule(text = TextCondition(MatchMode.REGEX, "(a+)+$"))
        val evil = "a".repeat(30) + "!"
        assertFalse(matcher.matches(r, snap(text = evil), now))
        assertNotNull(matcher.regexError("(a+)+$"))
        assertNotNull(matcher.regexError("([a-z]+)+"))
        assertNotNull(matcher.regexError("(a*)*"))
        assertNull(matcher.regexError("(foo|bar)+"))
        assertNull(matcher.regexError("(\\d{2})+"))
    }

    @Test
    fun regexMatchesNormal5KbTextAndCapsOverlongInput() {
        val longNormal = "x".repeat(4_000) + " harcama"
        val r = rule(text = TextCondition(MatchMode.REGEX, ".*harcama"))
        // Capped at 2048 chars for regex, so trailing token past 2048 is not matched, while within 2048 works.
        assertFalse(matcher.matches(r, snap(text = longNormal), now))
        val withinCap = "x".repeat(1_500) + " harcama"
        assertTrue(matcher.matches(r, snap(text = withinCap), now))
    }

    @Test
    fun regexCacheEvictsOldEntriesPastCapacity() {
        for (i in 0 until 300) {
            assertNull(matcher.regexError("token_$i"))
            assertNotNull(matcher.regexError("(unclosed_$i"))
        }
        assertNull(matcher.regexError("token_299"))
    }

    @Test
    fun expandedCurrencyFormatsAndExclusions() {
        mapOf(
            "£49.99" to 49.99,
            "¥1000" to 1000.0,
            "₹250" to 250.0,
            "CHF 12.50" to 12.5,
            "100 GBP" to 100.0,
            "100 JPY" to 100.0,
            "100 PLN" to 100.0,
            "100 zł" to 100.0,
            "100 Kč" to 100.0,
            "100 лв" to 100.0,
            "US$25.00" to 25.0,
            "CA$30" to 30.0,
            "R$100" to 100.0,
            "99,50 kr" to 99.5,
            "50kr" to 50.0,
            "100 tl" to 100.0,
            "1234 ARS$80" to 80.0,
        ).forEach { (text, expected) ->
            assertTrue(text, ConditionMatcher.hasAmount(text))
            assertEquals(text, expected, ConditionMatcher.firstAmount(text)!!, 0.001)
        }
        listOf("kr 50", "100 usd", "100 all", "100 pen", "100 KR").forEach {
            assertFalse(it, ConditionMatcher.hasAmount(it))
        }
    }
}
