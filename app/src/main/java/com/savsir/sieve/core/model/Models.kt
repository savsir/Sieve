package com.savsir.sieve.core.model

import java.time.DayOfWeek
import kotlinx.serialization.Serializable

enum class Level { NORMAL, HIGH, CRITICAL }

/**
 * [ALLOWLIST] gates its apps: a notification from one of the rule's [Rule.packages] (during its
 * [Rule.timeWindow], if any) that does not match the rule's other conditions is blocked.
 */
enum class RuleAction { PRIORITIZE, BLOCK, STACK, THROTTLE, ALLOWLIST, DIGEST }

enum class MatchMode { CONTAINS, REGEX }

enum class RuleSource { PRESET, USER, IMPORT }

/** Display order of the rules list; it does not affect matching. */
enum class RuleSort { ADDED, NAME, ACTION }

/** Notification fields a [Rule.anyText] condition can search. */
enum class TextField { TITLE, TEXT, SENDER }

/**
 * [fields] is only used by [Rule.anyText]: the fields to search, any of which may match. Null (or
 * empty) means [DEFAULT_FIELDS], which keeps rules saved before the field was added unchanged.
 */
@Serializable
data class TextCondition(
    val mode: MatchMode,
    val pattern: String,
    val fields: Set<TextField>? = null,
) {
    companion object {
        val DEFAULT_FIELDS: Set<TextField> = setOf(TextField.TITLE, TextField.TEXT)
    }
}

/** Minutes of day 0..1439; empty [days] means every day. */
@Serializable
data class TimeWindow(val startMinute: Int, val endMinute: Int, val days: Set<DayOfWeek>)

const val SMS_PACKAGE_TOKEN = "@sms"

/**
 * Invariants (validated elsewhere, not here): [level] is required iff [action] is
 * [RuleAction.PRIORITIZE]; [throttleWindowMs] is required iff [action] is [RuleAction.THROTTLE];
 * [packages] must not be empty when [action] is [RuleAction.ALLOWLIST];
 * [minAmount] (whole units, any currency) is only set together with [requiresAmount].
 * [anyText] must match any of its [TextCondition.fields] (title or text by default);
 * [exclude] suppresses a match when it matches either title or text;
 * [throttlePerApp] scopes [RuleAction.THROTTLE] windows per package name.
 * A prioritized notification is posted at exactly the highest [level] among its matched rules.
 */
@Serializable
data class Rule(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val packages: Set<String> = emptySet(),
    val title: TextCondition? = null,
    val text: TextCondition? = null,
    val sender: TextCondition? = null,
    val requiresAmount: Boolean = false,
    val minAmount: Long? = null,
    val requiresRedacted: Boolean = false,
    val timeWindow: TimeWindow? = null,
    val action: RuleAction,
    val level: Level? = null,
    val throttleWindowMs: Long? = null,
    val source: RuleSource = RuleSource.USER,
    val presetId: String? = null,
    val hitCount: Long = 0,
    val lastHitAt: Long? = null,
    val anyText: TextCondition? = null,
    val exclude: TextCondition? = null,
    val throttlePerApp: Boolean = false,
)

data class NotificationSnapshot(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val sender: String?,
    val postedAt: Long,
    val isSms: Boolean,
    val isRedacted: Boolean,
)
