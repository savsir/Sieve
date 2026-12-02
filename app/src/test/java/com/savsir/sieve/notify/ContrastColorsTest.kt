package com.savsir.sieve.notify

import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastColorsTest {
    @Test
    fun darkRedGetsWhite() {
        assertEquals(WHITE, ContrastColors.onColor(0xFFC62828.toInt()))
    }

    @Test
    fun yellowGetsBlack() {
        assertEquals(BLACK, ContrastColors.onColor(0xFFFFEB3B.toInt()))
    }

    @Test
    fun extremes() {
        assertEquals(WHITE, ContrastColors.onColor(0xFF000000.toInt()))
        assertEquals(BLACK, ContrastColors.onColor(0xFFFFFFFF.toInt()))
    }

    private companion object {
        val WHITE = 0xFFFFFFFF.toInt()
        val BLACK = 0xFF000000.toInt()
    }
}
