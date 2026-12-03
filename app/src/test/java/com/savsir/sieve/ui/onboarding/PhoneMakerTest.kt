package com.savsir.sieve.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneMakerTest {
    @Test
    fun matchesIgnoringCase() {
        assertEquals(PhoneMaker.XIAOMI, phoneMakerOf("Xiaomi", "POCO"))
        assertEquals(PhoneMaker.HONOR, phoneMakerOf("HONOR", "HONOR"))
        assertEquals(PhoneMaker.OPPO, phoneMakerOf("OnePlus", "OnePlus"))
    }

    @Test
    fun manufacturerWinsOverBrand() {
        assertEquals(PhoneMaker.HUAWEI, phoneMakerOf("HUAWEI", "HONOR"))
    }

    @Test
    fun brandIsTheFallback() {
        assertEquals(PhoneMaker.XIAOMI, phoneMakerOf("unknown", "Redmi"))
    }

    @Test
    fun otherMakersHaveNoTip() {
        assertNull(phoneMakerOf("Google", "google"))
        assertNull(phoneMakerOf("", ""))
    }
}
