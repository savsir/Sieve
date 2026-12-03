package com.savsir.sieve.core.presets

import com.savsir.sieve.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PresetNamesTest {
    @Test
    fun everyPresetHasALocalizedName() {
        (FinancePresets.rules + NoisePresets.rules).forEach {
            assertNotNull(it.presetId, presetName(it.presetId, it.name))
        }
    }

    @Test
    fun noiseNameKeepsTheApp() {
        assertEquals(PresetName(R.string.preset_noise, "Getir"), presetName("noise.com.getir.1", "Getir noise"))
        assertEquals(
            PresetName(R.string.preset_noise_title, "Getir"),
            presetName("noise.com.getir.2", "Getir noise (title)"),
        )
    }

    @Test
    fun renamedPresetsAndOwnRulesKeepTheirName() {
        assertNull(presetName("fin.card_spend", "Harcamalarım"))
        assertNull(presetName("noise.com.getir.1", "Getir reklamları"))
        assertNull(presetName(null, "Card spending"))
    }
}
