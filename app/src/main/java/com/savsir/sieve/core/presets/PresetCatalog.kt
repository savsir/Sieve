package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.Rule

object PresetCatalog {
    /** All finance rules plus noise rules whose packages intersect [installed]. */
    fun suggestFor(installed: Set<String>): List<Rule> =
        NoisePresets.rules.filter { r -> r.packages.any { it in installed } } + FinancePresets.rules
}
