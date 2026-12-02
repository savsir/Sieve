package com.savsir.sieve.core.engine

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TimeWindow
import com.savsir.sieve.core.text.TextNormalizer
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/** Evaluates the AND of all conditions of a [Rule]. Thread-safe. */
class ConditionMatcher {

    /** Cache holder; [regex] is null for an invalid pattern (ConcurrentHashMap rejects null values). */
    private class Compiled(val regex: Regex?, val error: String?)

    private val cache = ConcurrentHashMap<String, Compiled>()

    private fun compiled(pattern: String): Compiled =
        cache.getOrPut(pattern) {
            try {
                Compiled(Pattern.compile(pattern, CI_FLAGS).toRegex(), null)
            } catch (e: PatternSyntaxException) {
                Compiled(null, e.description ?: e.message ?: "invalid regex")
            }
        }

    fun matches(rule: Rule, n: NotificationSnapshot, now: ZonedDateTime): Boolean {
        if (!inScope(rule, n, now)) return false
        if (!textMatches(rule.title, n.title)) return false
        if (!textMatches(rule.text, n.text)) return false
        if (!textMatches(rule.sender, n.sender ?: n.title)) return false
        if (rule.requiresAmount && !hasAmount(n.title + " " + n.text)) return false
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

    /** Null if [pattern] is a valid regex, otherwise a human-readable error. */
    fun regexError(pattern: String): String? = compiled(pattern).error

    private fun textMatches(cond: TextCondition?, field: String): Boolean {
        if (cond == null || cond.pattern.isBlank()) return true
        return when (cond.mode) {
            MatchMode.CONTAINS -> TextNormalizer.fold(field).contains(TextNormalizer.fold(cond.pattern))
            MatchMode.REGEX -> {
                val re = compiled(cond.pattern).regex ?: return false
                re.containsMatchIn(field) || re.containsMatchIn(TextNormalizer.fold(field))
            }
        }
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
        private const val CUR = "(?:₺|\\$|€|(?<!\\p{L})(?:TL|TRY|USD|EUR)(?!\\p{L}))"
        private const val NUM = "(?:\\d[\\d.,]*\\d|\\d)"
        /** Kotlin's RegexOption has no UNICODE_CASE, so flags go through java.util.regex directly. */
        private const val CI_FLAGS = Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        private val amountRegex = Pattern.compile("$CUR\\s?$NUM|$NUM\\s?$CUR", CI_FLAGS).toRegex()

        fun hasAmount(text: String): Boolean = amountRegex.containsMatchIn(text)
    }
}
