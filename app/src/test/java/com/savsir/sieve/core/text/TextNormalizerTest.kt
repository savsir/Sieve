package com.savsir.sieve.core.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    @Test
    fun foldsTurkishVariants() {
        listOf("İŞLEM", "ISLEM", "işlem", "islem", "Işlem").forEach {
            assertEquals("islem", TextNormalizer.fold(it))
        }
    }

    @Test
    fun foldsAllTurkishLetters() = assertEquals("sgcoui", TextNormalizer.fold("ŞĞÇÖÜI"))

    @Test
    fun collapsesWhitespace() = assertEquals("kart harcama", TextNormalizer.fold("  Kart\n\tHARCAMA "))

    @Test
    fun keepsDigitsAndSymbols() = assertEquals("₺1.250,00 tl", TextNormalizer.fold("₺1.250,00 TL"))
}
