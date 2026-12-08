package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField

/** What [PresetUpgrades.plan] changes: rules to save in place and rules to delete. */
data class PresetUpgrade(val updated: List<Rule>, val deletedIds: List<Long>) {
    val isEmpty: Boolean get() = updated.isEmpty() && deletedIds.isEmpty()
}

/**
 * Brings installed copies of older preset versions to the current ones, so they open in the
 * editor's single search box. Only copies whose conditions are exactly an older version are
 * touched; one the user edited is left alone. Running it again changes nothing.
 */
object PresetUpgrades {

    fun plan(installed: List<Rule>): PresetUpgrade {
        val updated = mutableListOf<Rule>()
        val deleted = mutableListOf<Long>()

        // One field searched on its own used to be stored as a title or text condition.
        val singleField = FinancePresets.rules + NoisePresets.rules
        for (current in singleField) {
            for (r in installed) {
                if (r.presetId != current.presetId) continue
                if (sameConditions(r, current)) continue
                if (sameConditions(r.withSingleFieldAsSearch(), current)) updated += r.withConditionsOf(current)
            }
        }

        // Each Turkish campaign used to be two rules, one per field; they become one.
        for (c in TurkishNoisePresets.campaigns) {
            val (legacyText, legacyTitle) = TurkishNoisePresets.legacyRules(c)
            val current = TurkishNoisePresets.rule(c)
            val textRule = installed.firstOrNull { it.presetId == legacyText.presetId && sameConditions(it, legacyText) }
            val titleRule = installed.firstOrNull { it.presetId == legacyTitle.presetId && sameConditions(it, legacyTitle) }
            when {
                textRule != null -> {
                    updated += textRule.withConditionsOf(current, renamedFrom = legacyText.name).copy(
                        hitCount = textRule.hitCount + (titleRule?.hitCount ?: 0),
                        lastHitAt = listOfNotNull(textRule.lastHitAt, titleRule?.lastHitAt).maxOrNull(),
                    )
                    if (titleRule != null) deleted += titleRule.id
                }
                // The text rule was deleted, not edited: the title rule takes its place.
                titleRule != null && installed.none { it.presetId == current.presetId } ->
                    updated += titleRule.withConditionsOf(current, renamedFrom = legacyTitle.name)
                        .copy(presetId = current.presetId)
            }
        }
        return PresetUpgrade(updated, deleted)
    }

    /** Conditions and action; name, state, source and statistics are the user's. */
    private fun sameConditions(a: Rule, b: Rule): Boolean =
        a.packages == b.packages &&
            a.title == b.title &&
            a.text == b.text &&
            a.sender == b.sender &&
            a.anyText == b.anyText &&
            a.exclude == b.exclude &&
            a.requiresAmount == b.requiresAmount &&
            a.minAmount == b.minAmount &&
            a.requiresRedacted == b.requiresRedacted &&
            a.timeWindow == b.timeWindow &&
            a.action == b.action

    /** The conditions of [preset] on this rule; the preset's name too unless the user renamed it. */
    private fun Rule.withConditionsOf(preset: Rule, renamedFrom: String = preset.name): Rule = copy(
        name = if (name == renamedFrom) preset.name else name,
        title = preset.title,
        text = preset.text,
        sender = preset.sender,
        anyText = preset.anyText,
        exclude = preset.exclude,
    )
}

/**
 * A rule with just one of title, text or sender, and no search, matches exactly like a search in
 * that one field: the sender field also falls back to the title. Other rules are returned as is.
 */
fun Rule.withSingleFieldAsSearch(): Rule {
    fun used(c: TextCondition?) = c != null && c.pattern.isNotBlank()
    if (used(anyText)) return this
    val single = listOfNotNull(
        title?.takeIf(::used)?.let { TextField.TITLE to it },
        text?.takeIf(::used)?.let { TextField.TEXT to it },
        sender?.takeIf(::used)?.let { TextField.SENDER to it },
    ).singleOrNull() ?: return this
    val (field, cond) = single
    return copy(title = null, text = null, sender = null, anyText = cond.copy(fields = setOf(field)))
}
