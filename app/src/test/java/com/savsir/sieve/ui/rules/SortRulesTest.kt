package com.savsir.sieve.ui.rules

import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSort
import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SortRulesTest {
    private val rules = listOf(
        Rule(name = "Zil", action = RuleAction.BLOCK),
        Rule(name = "Dolap", action = RuleAction.PRIORITIZE, level = Level.HIGH),
        Rule(name = "çanta", action = RuleAction.BLOCK),
        Rule(name = "Su", action = RuleAction.PRIORITIZE, level = Level.CRITICAL),
        Rule(name = "Cam", action = RuleAction.PRIORITIZE, level = Level.HIGH),
    )

    private fun names(sort: RuleSort) =
        sortRules(rules, sort, Collator.getInstance(Locale.forLanguageTag("tr"))).map { it.name }

    @Test
    fun addedKeepsOrder() = assertEquals(rules.map { it.name }, names(RuleSort.ADDED))

    @Test
    fun nameUsesLocaleOrder() = assertEquals(listOf("Cam", "çanta", "Dolap", "Su", "Zil"), names(RuleSort.NAME))

    @Test
    fun actionThenLevelThenName() =
        assertEquals(listOf("Su", "Cam", "Dolap", "çanta", "Zil"), names(RuleSort.ACTION))
}
