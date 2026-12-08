package com.savsir.sieve.core.io

import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupSettings(
    val historyRetentionDays: Int? = null,
    val levelColors: Map<Level, Int>? = null,
    val unmonitoredPackages: Set<String>? = null,
    val ignoredNoisyPackages: Set<String>? = null,
    val hideOriginalOnPrioritize: Boolean? = null,
    val criticalRepeatMinutes: Int? = null,
    val digestTimesMinutes: List<Int>? = null,
)

data class BackupPayload(
    val version: Int,
    val rules: List<Rule>,
    val settings: BackupSettings? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private data class RuleFile(
    @EncodeDefault val version: Int = 1,
    val rules: List<Rule>,
    val settings: BackupSettings? = null,
)

object RuleJsonCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
    }

    /** Ids, hit counts and last-hit times are reset to defaults so encodeDefaults=false omits them. */
    fun encode(rules: List<Rule>): String = encodeBackup(rules, settings = null)

    fun decode(json: String): Result<List<Rule>> = decodeBackup(json).map { it.rules }

    fun encodeBackup(rules: List<Rule>, settings: BackupSettings?): String {
        val clean = rules.map { it.copy(id = 0, hitCount = 0, lastHitAt = null) }
        val needsV2 = settings != null || clean.any {
            it.anyText != null || it.exclude != null || it.throttlePerApp || it.action == RuleAction.DIGEST
        }
        val version = if (needsV2) 2 else 1
        return json.encodeToString(RuleFile(version = version, rules = clean, settings = settings))
    }

    fun decodeBackup(json: String): Result<BackupPayload> = runCatching {
        val file = this.json.decodeFromString<RuleFile>(json)
        require(file.version in 1..MAX_BACKUP_VERSION) { "Unsupported backup version: ${file.version}" }
        BackupPayload(
            version = file.version,
            rules = file.rules.take(MAX_IMPORT_RULES).map { sanitize(it) },
            settings = file.settings?.let(::sanitizeSettings),
        )
    }

    private const val MAX_BACKUP_VERSION = 2

    private const val MAX_IMPORT_RULES = 500
    private const val MAX_MIN_AMOUNT = 999_999_999L
    private const val MIN_THROTTLE_MS = 60_000L
    private const val MAX_THROTTLE_MS = 31_536_000_000L
    private val VALID_RETENTION_DAYS = setOf(1, 3, 7, 14, 30)
    private val VALID_CRITICAL_REPEAT_MINUTES = setOf(0, 2, 5, 10)
    private const val MAX_DIGEST_TIMES = 4
    private const val MAX_MINUTE_OF_DAY = 1439

    private fun sanitizeSettings(s: BackupSettings): BackupSettings = BackupSettings(
        historyRetentionDays = s.historyRetentionDays?.takeIf { it in VALID_RETENTION_DAYS },
        levelColors = s.levelColors,
        unmonitoredPackages = s.unmonitoredPackages?.filter { it.isNotBlank() }?.toSet(),
        ignoredNoisyPackages = s.ignoredNoisyPackages?.filter { it.isNotBlank() }?.toSet(),
        hideOriginalOnPrioritize = s.hideOriginalOnPrioritize,
        criticalRepeatMinutes = s.criticalRepeatMinutes?.takeIf { it in VALID_CRITICAL_REPEAT_MINUTES },
        digestTimesMinutes = s.digestTimesMinutes
            ?.filter { it in 0..MAX_MINUTE_OF_DAY }
            ?.distinct()
            ?.sorted()
            ?.take(MAX_DIGEST_TIMES)
            ?.takeIf { it.isNotEmpty() },
    )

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
            throttlePerApp = r.action == RuleAction.THROTTLE && r.throttlePerApp,
        )
        if (out.action != RuleAction.PRIORITIZE) {
            out = out.copy(level = null)
        } else if (out.level == null) {
            out = out.copy(level = Level.NORMAL)
        }
        if (out.action == RuleAction.THROTTLE && out.throttleWindowMs == null) {
            out = out.copy(enabled = false)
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
    fun c(t: com.savsir.sieve.core.model.TextCondition?) = t?.let { cond ->
        val fields = cond.fields?.takeIf { it.isNotEmpty() && it != com.savsir.sieve.core.model.TextCondition.DEFAULT_FIELDS }
        "${cond.mode}:${cond.pattern}" + (fields?.sorted()?.joinToString(",", prefix = "@") ?: "")
    } ?: ""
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
        c(anyText),
        c(exclude),
        throttlePerApp.toString(),
    ).joinToString("|")
}
