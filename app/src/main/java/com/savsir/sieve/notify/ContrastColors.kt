package com.savsir.sieve.notify

import kotlin.math.pow

/** Picks black or white text for an ARGB background. Pure Kotlin so it runs in JVM tests. */
object ContrastColors {
    private val BLACK = 0xFF000000.toInt()
    private val WHITE = 0xFFFFFFFF.toInt()

    /** Relative luminance (WCAG) above 0.5 gets black text, otherwise white. Alpha is ignored. */
    fun onColor(argb: Int): Int = if (luminance(argb) > 0.5) BLACK else WHITE

    private fun luminance(argb: Int): Double {
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
