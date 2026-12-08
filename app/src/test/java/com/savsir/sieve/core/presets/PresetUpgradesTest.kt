package com.savsir.sieve.core.presets

import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.engine.RuleEngine
import com.savsir.sieve.core.engine.ThrottleTracker
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetUpgradesTest {
    private val trendyol = TurkishNoisePresets.campaigns.first { it.pkg == "trendyol.com" }
    private val legacy = TurkishNoisePresets.legacyRules(trendyol)
    private val current = TurkishNoisePresets.rule(trendyol)

    /** A finance preset as it was stored before: the pattern as a text condition. */
    private fun legacyFinance(id: String): Rule {
        val p = FinancePresets.rules.first { it.presetId == id }
        return p.copy(anyText = null, text = p.anyText!!.copy(fields = null))
    }

    @Test
    fun currentPresetsNeedNoUpgrade() {
        val all = (FinancePresets.rules + NoisePresets.rules).mapIndexed { i, r -> r.copy(id = i + 1L) }
        assertTrue(PresetUpgrades.plan(all).isEmpty)
    }

    @Test
    fun singleFieldPresetBecomesSearchKeepingUserState() {
        val old = legacyFinance("fin.otp").copy(id = 7, enabled = false, hitCount = 3, lastHitAt = 99L)
        val plan = PresetUpgrades.plan(listOf(old))
        val up = plan.updated.single()
        assertEquals(7L, up.id)
        assertFalse(up.enabled)
        assertEquals(3L, up.hitCount)
        assertEquals(FinancePresets.rules.first { it.presetId == "fin.otp" }.anyText, up.anyText)
        assertEquals(null, up.text)
        assertTrue(PresetUpgrades.plan(plan.updated).isEmpty)
    }

    @Test
    fun editedPresetIsLeftAlone() {
        val edited = legacyFinance("fin.otp").copy(id = 7, text = TextCondition(MatchMode.REGEX, "kod"))
        assertTrue(PresetUpgrades.plan(listOf(edited)).isEmpty)
        val editedPair = listOf(
            legacy.first.copy(id = 1, exclude = TextCondition(MatchMode.CONTAINS, "x")),
            legacy.second.copy(id = 2),
        )
        // The title rule stays: the text rule is still there, edited.
        assertTrue(PresetUpgrades.plan(editedPair).isEmpty)
    }

    @Test
    fun turkishPairMergesIntoOneRule() {
        val pair = listOf(
            legacy.first.copy(id = 1, hitCount = 2, lastHitAt = 10L, source = RuleSource.IMPORT),
            legacy.second.copy(id = 2, hitCount = 5, lastHitAt = 20L),
        )
        val plan = PresetUpgrades.plan(pair)
        assertEquals(listOf(2L), plan.deletedIds)
        val merged = plan.updated.single()
        assertEquals(1L, merged.id)
        assertEquals(current.anyText, merged.anyText)
        assertEquals(current.exclude, merged.exclude)
        assertEquals(null, merged.title)
        assertEquals(7L, merged.hitCount)
        assertEquals(20L, merged.lastHitAt)
        assertEquals(current.name, merged.name)
        assertEquals(RuleSource.IMPORT, merged.source)
    }

    @Test
    fun turkishTitleRuleAloneTakesThePlace() {
        val titleOnly = legacy.second.copy(id = 2, name = "Mine")
        val up = PresetUpgrades.plan(listOf(titleOnly)).updated.single()
        assertEquals(current.presetId, up.presetId)
        assertEquals("Mine", up.name)
        assertEquals(current.anyText, up.anyText)
    }

    @Test
    fun mergedRuleDecidesLikeThePair() {
        val matcher = ConditionMatcher()
        val engine = RuleEngine(matcher, ThrottleTracker { 0L })
        val pair = listOf(legacy.first.copy(id = 1), legacy.second.copy(id = 2))
        val single = listOf(current.copy(id = 1))
        val cases = listOf(
            "Trendyol" to "Sepette %30 İNDİRİM seni bekliyor!",
            "Süper Fırsatlar Başladı" to "Tıkla, incele",
            "Siparişin yola çıktı" to "Kampanyalı ürünlerin kargoda",
            "Trendyol" to "İndirim kuponun hazır\nSiparişin teslim edildi",
            "Trendyol" to "Merhaba",
        )
        for ((title, text) in cases) {
            val n = NotificationSnapshot("k", trendyol.pkg, "Trendyol", title, text, null, 0L, false, false)
            val now = ZonedDateTime.now()
            assertEquals(
                "$title / $text",
                engine.evaluate(n, pair, now) is Decision.Block,
                engine.evaluate(n, single, now) is Decision.Block,
            )
        }
    }
}
