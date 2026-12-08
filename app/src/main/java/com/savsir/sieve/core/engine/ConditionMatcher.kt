package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.core.model.TimeWindow
import com.savsir.sieve.core.text.TextNormalizer
import java.time.ZonedDateTime
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/** Evaluates the AND of all conditions of a [Rule]. Thread-safe. */
class ConditionMatcher {

    /** Cache holder; [regex] is null for an invalid pattern. */
    private class Compiled(val regex: Regex?, val error: String?)

    private class RegexBudgetExceededException : RuntimeException(null, null, false, false)

    private class StepBudget(var remaining: Int)

    private class CountedCharSequence(
        private val inner: CharSequence,
        private val budget: StepBudget,
    ) : CharSequence {
        override val length: Int get() = inner.length

        override fun get(index: Int): Char {
            if (--budget.remaining < 0) throw RegexBudgetExceededException()
            return inner[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            CountedCharSequence(inner.subSequence(startIndex, endIndex), budget)

        override fun toString(): String = inner.toString()
    }

    private val cache = object : LinkedHashMap<String, Compiled>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Compiled>?): Boolean =
            size > MAX_REGEX_CACHE
    }

    private fun compiled(pattern: String): Compiled = synchronized(cache) {
        cache[pattern] ?: run {
            if (hasNestedQuantifier(pattern)) {
                Compiled(null, "nested quantifier")
            } else {
                try {
                    Compiled(Pattern.compile(pattern, CI_FLAGS).toRegex(), null)
                } catch (e: PatternSyntaxException) {
                    Compiled(null, e.description ?: e.message ?: "invalid regex")
                }
            }
        }.also { cache[pattern] = it }
    }

    fun matches(rule: Rule, n: NotificationSnapshot, now: ZonedDateTime): Boolean {
        if (!inScope(rule, n, now)) return false
        if (!textMatches(rule.title, n.title)) return false
        if (!textMatches(rule.text, n.text)) return false
        val anyText = rule.anyText
        if (anyText != null && anyText.pattern.isNotBlank()) {
            val fields = anyText.fields?.takeIf { it.isNotEmpty() } ?: TextCondition.DEFAULT_FIELDS
            if (fields.none { textMatches(anyText, fieldValue(it, n)) }) return false
        }
        if (!textMatches(rule.sender, n.sender ?: n.title)) return false
        val exclude = rule.exclude
        if (exclude != null && exclude.pattern.isNotBlank()) {
            if (textMatches(exclude, n.title) || textMatches(exclude, n.text)) return false
        }
        if (rule.requiresAmount || rule.minAmount != null) {
            val content = n.title + " " + n.text
            if (!hasAmount(content)) return false
            if (rule.minAmount != null && (firstAmount(content) ?: return false) < rule.minAmount) return false
        }
        if (rule.requiresRedacted && !n.isRedacted) return false
        return true
    }

    /** The app and time-window part of [matches]: whether [rule] applies to [n] at all. */
    fun inScope(rule: Rule, n: NotificationSnapshot, now: ZonedDateTime): Boolean {
        if (rule.packages.isNotEmpty() &&
            n.packageName !in rule.packages &&
            !(SMS_PACKAGE_TOKEN in rule.packages && n.isSms)
        ) return false
        val tw = rule.timeWindow
        return tw == null || inWindow(tw, now)
    }

    /** The sender falls back to the title, as for [Rule.sender]: many apps put the sender there. */
    private fun fieldValue(field: TextField, n: NotificationSnapshot): String = when (field) {
        TextField.TITLE -> n.title
        TextField.TEXT -> n.text
        TextField.SENDER -> n.sender ?: n.title
    }

    /** Null if [pattern] is a valid regex, otherwise a human-readable error. */
    fun regexError(pattern: String): String? = compiled(pattern).error

    private fun textMatches(cond: TextCondition?, field: String): Boolean {
        if (cond == null || cond.pattern.isBlank()) return true
        return when (cond.mode) {
            MatchMode.CONTAINS -> TextNormalizer.fold(field).contains(TextNormalizer.fold(cond.pattern))
            MatchMode.REGEX -> {
                val re = compiled(cond.pattern).regex ?: return false
                val raw = capForRegex(field)
                val folded = capForRegex(TextNormalizer.fold(raw))
                try {
                    re.containsMatchIn(counted(raw)) || re.containsMatchIn(counted(folded))
                } catch (_: RegexBudgetExceededException) {
                    false
                }
            }
        }
    }

    private fun capForRegex(target: String): String =
        if (target.length > MAX_REGEX_INPUT) target.substring(0, MAX_REGEX_INPUT) else target

    private fun counted(target: String): CountedCharSequence {
        val scaled = (target.length.toLong() * 500L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return CountedCharSequence(target, StepBudget(maxOf(200_000, scaled)))
    }

    private fun inWindow(tw: TimeWindow, now: ZonedDateTime): Boolean {
        val minute = now.hour * 60 + now.minute
        val today = now.dayOfWeek
        fun dayOk(d: java.time.DayOfWeek) = tw.days.isEmpty() || d in tw.days
        return if (tw.startMinute <= tw.endMinute) {
            minute >= tw.startMinute && minute < tw.endMinute && dayOk(today)
        } else if (minute >= tw.startMinute) {
            dayOk(today)
        } else if (minute < tw.endMinute) {
            dayOk(today.minus(1))
        } else {
            false
        }
    }

    companion object {
        private const val MAX_REGEX_CACHE = 256
        private const val MAX_REGEX_INPUT = 2_048

        private class GroupFrame(val isLookaround: Boolean, var hasQuantifier: Boolean = false)

        /**
         * Rejects catastrophic nested unbounded quantifiers (e.g. `(a+)+`, `(.*)*`, `(a{1,})+`)
         * before passing patterns to Android's native ICU regex engine.
         */
        internal fun hasNestedQuantifier(pattern: String): Boolean {
            val stack = ArrayDeque<GroupFrame>()
            var i = 0
            var inCharClass = false
            while (i < pattern.length) {
                val c = pattern[i]
                if (c == '\\') {
                    i += 2
                    continue
                }
                if (inCharClass) {
                    if (c == ']') inCharClass = false
                    i++
                    continue
                }
                when (c) {
                    '[' -> {
                        inCharClass = true
                        // Leading ']' right after '[' or '[^' is a literal character, not closing the class.
                        if (i + 1 < pattern.length && pattern[i + 1] == '^') i++
                        if (i + 1 < pattern.length && pattern[i + 1] == ']') i++
                        i++
                    }
                    '(' -> {
                        val isLookaround = pattern.startsWith("(?=", i) ||
                            pattern.startsWith("(?!", i) ||
                            pattern.startsWith("(?<=", i) ||
                            pattern.startsWith("(?<!", i)
                        stack.addLast(GroupFrame(isLookaround))
                        i++
                    }
                    ')' -> {
                        val closed = stack.removeLastOrNull()
                        val (quantEnd, unbounded) = parseQuantifier(pattern, i + 1)
                        if (closed != null && !closed.isLookaround) {
                            if (closed.hasQuantifier && unbounded) return true
                            if ((closed.hasQuantifier || unbounded) && stack.isNotEmpty()) {
                                stack.last().hasQuantifier = true
                            }
                        }
                        i = quantEnd
                    }
                    '*', '+' -> {
                        val (quantEnd, _) = parseQuantifier(pattern, i)
                        if (stack.isNotEmpty()) stack.last().hasQuantifier = true
                        i = quantEnd
                    }
                    '{' -> {
                        val (quantEnd, unbounded) = parseQuantifier(pattern, i)
                        if (unbounded && stack.isNotEmpty()) stack.last().hasQuantifier = true
                        i = if (quantEnd > i) quantEnd else i + 1
                    }
                    else -> i++
                }
            }
            return false
        }

        /**
         * If [index] starts a regex quantifier (`*`, `+`, `{m,}`), returns `(endIndex, isUnbounded)`.
         * Otherwise returns `(index, false)`. Skips trailing lazy/possessive modifiers (`?`, `+`).
         */
        private fun parseQuantifier(pattern: String, index: Int): Pair<Int, Boolean> {
            if (index >= pattern.length) return index to false
            return when (pattern[index]) {
                '*', '+' -> {
                    var end = index + 1
                    if (end < pattern.length && (pattern[end] == '?' || pattern[end] == '+')) end++
                    end to true
                }
                '{' -> {
                    val close = pattern.indexOf('}', index + 1)
                    if (close < 0) return index to false
                    val body = pattern.substring(index + 1, close)
                    val comma = body.indexOf(',')
                    val validDigits = if (comma < 0) {
                        body.isNotEmpty() && body.all(Char::isDigit)
                    } else {
                        val min = body.substring(0, comma)
                        val max = body.substring(comma + 1)
                        min.isNotEmpty() && min.all(Char::isDigit) && max.all(Char::isDigit)
                    }
                    if (!validDigits) return index to false
                    val unbounded = comma >= 0 && comma == body.lastIndex
                    var end = close + 1
                    if (end < pattern.length && (pattern[end] == '?' || pattern[end] == '+')) end++
                    end to unbounded
                }
                else -> index to false
            }
        }

        private const val ISO_CODES =
            "TRY|USD|EUR|GBP|CHF|JPY|CNY|RMB|CAD|AUD|NZD|SEK|NOK|DKK|PLN|CZK|HUF|RON|BGN|RUB|UAH|" +
                "AED|SAR|QAR|KWD|BHD|OMR|EGP|ILS|INR|KRW|SGD|HKD|MXN|BRL|ZAR|AZN|GEL|PKR|IDR|MYR|" +
                "THB|VND|PHP|TWD|ARS|CLP|COP|PEN|RSD|BAM|MKD|ALL|MDL|BYN|KZT|UZS|IQD|JOD|LBP|MAD|" +
                "TND|DZD|NGN|KES|GHS|ETB|TZS|UGX|XOF|XAF|ISK|BDT|LKR|NPR|AMD|KGS|TJS|TMT|UYU|PYG|" +
                "BOB|CRC|DOP|GTQ|HNL|NIO|PAB|JMD|TTD|BBD"

        private const val CUR_SYMBOL =
            "(?:(?<!\\p{L})(?:US|CA|AU|NZ|HK|SG|MX|NT|RD|ARS|R|C|A|S)\\$|\\p{Sc}|(?<!\\p{L})(?:zł|Kč|лв)(?!\\p{L}))"
        private const val CUR_TOKEN = "(?:(?<!\\p{L})(?:TL|(?-i:$ISO_CODES))(?!\\p{L}))"
        private const val CUR_ANY = "(?:$CUR_SYMBOL|$CUR_TOKEN)"
        private const val CUR_SUFFIX = "(?:$CUR_ANY|(?<!\\p{L})(?-i:kr)(?!\\p{L}))"
        private const val NUM = "(?:\\d[\\d.,]*\\d|\\d)"
        /** Kotlin's RegexOption has no UNICODE_CASE, so flags go through java.util.regex directly. */
        private const val CI_FLAGS = Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        /** The lookahead reads "card 1234 ₺80" and "1234 ARS$80" as 80, not 1234. */
        private val amountRegex =
            Pattern.compile("$CUR_ANY\\s*($NUM)|($NUM)\\s*$CUR_SUFFIX(?!\\d|\\p{Sc})", CI_FLAGS).toRegex()

        fun hasAmount(text: String): Boolean = amountRegex.containsMatchIn(text)

        /**
         * The first amount in [text], ignoring its currency. Later amounts are skipped on purpose: bank
         * messages name the transaction first and often end with the remaining balance or limit.
         */
        fun firstAmount(text: String): Double? {
            val groups = amountRegex.find(text)?.groupValues ?: return null
            return parseNumber(groups[1].ifEmpty { groups[2] })
        }

        /** Reads both 1.250,50 and 1,250.50; a lone separator before exactly three digits groups thousands. */
        private fun parseNumber(s: String): Double? {
            val last = s.indexOfLast { it == '.' || it == ',' }
            if (last < 0) return s.toDoubleOrNull()
            val mixed = '.' in s && ',' in s
            val repeated = s.indexOf(s[last]) != last
            val isDecimal = !repeated && (mixed || s.length - last - 1 != 3)
            fun digits(part: String) = part.filter { it != '.' && it != ',' }
            return if (isDecimal) {
                (digits(s.substring(0, last)) + "." + s.substring(last + 1)).toDoubleOrNull()
            } else {
                digits(s).toDoubleOrNull()
            }
        }
    }
}
