package com.savsir.sieve.core.io

import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private data class RuleFile(@EncodeDefault val version: Int = 1, val rules: List<Rule>)

object RuleJsonCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
    }

    /** Ids, hit counts and last-hit times are reset to defaults so encodeDefaults=false omits them. */
    fun encode(rules: List<Rule>): String {
        val clean = rules.map { it.copy(id = 0, hitCount = 0, lastHitAt = null) }
        return json.encodeToString(RuleFile(version = 1, rules = clean))
    }

    fun decode(json: String): Result<List<Rule>> = runCatching {
        this.json.decodeFromString<RuleFile>(json).rules.take(MAX_IMPORT_RULES).map { sanitize(it) }
    }

    private const val MAX_IMPORT_RULES = 500
    private const val MAX_MIN_AMOUNT = 999_999_999L
    private const val MIN_THROTTLE_MS = 60_000L
    private const val MAX_THROTTLE_MS = 31_536_000_000L

    /** Keeps presetId, but forces the fields into the ranges the editor allows. */
    private fun sanitize(r: Rule): Rule {
        val minAmount = r.minAmount?.takeIf { it > 0 }?.coerceAtMost(MAX_MIN_AMOUNT)
        var out = r.copy(
            requiresAmount = r.requiresAmount || minAmount != null,
            minAmount = minAmount,
            source = RuleSource.IMPORT,
            id = 0,
            hitCount = 0,
            lastHitAt = null,
            throttleWindowMs = if (r.action == RuleAction.THROTTLE) {
                r.throttleWindowMs?.coerceIn(MIN_THROTTLE_MS, MAX_THROTTLE_MS)
            } else {
                null
            },
        )
        if (out.action != RuleAction.PRIORITIZE) {
            out = out.copy(level = null)
        }
        // An allowlist without apps would gate every app; the engine ignores it, so import it disabled.
        if (out.action == RuleAction.ALLOWLIST && out.packages.isEmpty()) {
            out = out.copy(enabled = false)
        }
        return out
    }

    /** Drops incoming rules whose [identityKey] matches an existing rule or an earlier incoming rule. */
    fun dedupe(existing: List<Rule>, incoming: List<Rule>): List<Rule> {
        val seen = existing.map { it.identityKey() }.toHashSet()
        return incoming.filter { seen.add(it.identityKey()) }
    }
}

/**
 * What makes two rules the same for import. Name, level and throttle window are left out on purpose:
 * with equal conditions only one of them can ever take effect.
 */
fun Rule.identityKey(): String {
    fun c(t: com.savsir.sieve.core.model.TextCondition?) = t?.let { "${it.mode}:${it.pattern}" } ?: ""
    return listOf(
        packages.sorted().joinToString(","),
        c(title),
        c(text),
        c(sender),
        action.name,
        requiresAmount.toString(),
        minAmount?.toString() ?: "",
        requiresRedacted.toString(),
        timeWindow?.let { "${it.startMinute}-${it.endMinute}:${it.days.sorted().joinToString(",")}" } ?: "",
    ).joinToString("|")
}
