package com.savsir.sieve.ui.rules

import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.presets.FinancePresets
import org.junit.Assert.assertEquals
import org.junit.Test

class AddablePresetsTest {
    private val suggested = FinancePresets.rules

    @Test
    fun allAreAddableWhenNoneIsInstalled() = assertEquals(suggested, addablePresets(suggested, emptyList()))

    @Test
    fun editedPresetStillCountsAsAdded() {
        val edited = suggested.first().copy(id = 1, minAmount = 1_000L)
        assertEquals(suggested.drop(1), addablePresets(suggested, listOf(edited)))
    }

    @Test
    fun identicalOwnRuleIsNotOfferedAgain() {
        val own = suggested.first().copy(id = 1, presetId = null, source = RuleSource.USER)
        assertEquals(suggested.drop(1), addablePresets(suggested, listOf(own)))
    }
}
