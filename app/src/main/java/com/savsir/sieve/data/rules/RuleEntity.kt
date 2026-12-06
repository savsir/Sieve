package com.savsir.sieve.data.rules

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean,
    val action: RuleAction,
    val level: Level?,
    val throttleWindowMs: Long?,
    val source: RuleSource,
    val presetId: String?,
    val hitCount: Long,
    val lastHitAt: Long?,
    val requiresAmount: Boolean,
    /** Added in schema version 2. */
    val minAmount: Long?,
    val requiresRedacted: Boolean,
    /** JSON array of package names. */
    val packages: String,
    /** JSON-serialized TextCondition or null. */
    val title: String?,
    val text: String?,
    val sender: String?,
    /** JSON-serialized TimeWindow or null. */
    val timeWindow: String?,
    /** Added in schema version 4. */
    val anyText: String? = null,
    val exclude: String? = null,
    val throttlePerApp: Boolean = false,
)

fun RuleEntity.toModel(): Rule = Rule(
    id = id,
    name = name,
    enabled = enabled,
    packages = RuleJson.decodePackages(packages),
    title = RuleJson.decodeCondition(title),
    text = RuleJson.decodeCondition(text),
    sender = RuleJson.decodeCondition(sender),
    requiresAmount = requiresAmount,
    minAmount = minAmount,
    requiresRedacted = requiresRedacted,
    timeWindow = RuleJson.decodeTimeWindow(timeWindow),
    action = action,
    level = level,
    throttleWindowMs = throttleWindowMs,
    source = source,
    presetId = presetId,
    hitCount = hitCount,
    lastHitAt = lastHitAt,
    anyText = RuleJson.decodeCondition(anyText),
    exclude = RuleJson.decodeCondition(exclude),
    throttlePerApp = throttlePerApp,
)

fun Rule.toEntity(): RuleEntity = RuleEntity(
    id = id,
    name = name,
    enabled = enabled,
    action = action,
    level = level,
    throttleWindowMs = throttleWindowMs,
    source = source,
    presetId = presetId,
    hitCount = hitCount,
    lastHitAt = lastHitAt,
    requiresAmount = requiresAmount,
    minAmount = minAmount,
    requiresRedacted = requiresRedacted,
    packages = RuleJson.encodePackages(packages),
    title = RuleJson.encodeCondition(title),
    text = RuleJson.encodeCondition(text),
    sender = RuleJson.encodeCondition(sender),
    timeWindow = RuleJson.encodeTimeWindow(timeWindow),
    anyText = RuleJson.encodeCondition(anyText),
    exclude = RuleJson.encodeCondition(exclude),
    throttlePerApp = throttlePerApp,
)
