package com.savsir.sieve.core.text

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val combiningMarks = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")

    fun fold(s: String): String {
        val mapped = buildString(s.length) {
            for (c in s) {
                append(
                    when (c) {
                        'İ', 'I', 'ı' -> 'i'
                        'ş', 'Ş' -> 's'
                        'ğ', 'Ğ' -> 'g'
                        'ç', 'Ç' -> 'c'
                        'ö', 'Ö' -> 'o'
                        'ü', 'Ü' -> 'u'
                        else -> c
                    }
                )
            }
        }
        return Normalizer.normalize(mapped.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .replace(whitespace, " ")
            .trim()
    }
}
