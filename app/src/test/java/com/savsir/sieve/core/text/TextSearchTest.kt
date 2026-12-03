package com.savsir.sieve.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSearchTest {
    private val text = searchableText(listOf("Garanti BBVA", null, "Kartınızla 250 TL\nharcama yapıldı"))

    private fun matches(query: String) = matchesSearch(text, searchWords(query))

    @Test
    fun blankQueryHasNoWords() = assertEquals(emptyList<String>(), searchWords("  \n "))

    @Test
    fun blankQueryMatchesEverything() = assertTrue(matches(" "))

    @Test
    fun ignoresCaseAndTurkishLetters() {
        assertTrue(matches("KARTINIZLA"))
        assertTrue(matches("kartinizla"))
        assertTrue(matches("YAPILDI"))
    }

    @Test
    fun wordsMatchAcrossFieldsInAnyOrder() = assertTrue(matches("harcama garanti"))

    @Test
    fun matchesPartOfAWord() = assertTrue(matches("harc"))

    @Test
    fun everyWordMustMatch() = assertFalse(matches("garanti iade"))
}
