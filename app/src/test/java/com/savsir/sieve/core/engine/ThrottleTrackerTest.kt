package com.savsir.sieve.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrottleTrackerTest {
    private var time = 1_000L
    private val tracker = ThrottleTracker { time }

    @Test
    fun firstAllowedThenBlockedWithinWindow() {
        assertTrue(tracker.allow(1, 1000))
        time += 999
        assertFalse(tracker.allow(1, 1000))
    }

    @Test
    fun allowedAgainAfterWindow() {
        assertTrue(tracker.allow(1, 1000))
        time += 1000
        assertTrue(tracker.allow(1, 1000))
    }

    @Test
    fun deniedCallDoesNotExtendWindow() {
        assertTrue(tracker.allow(1, 1000))
        time += 600
        assertFalse(tracker.allow(1, 1000))
        time += 400
        assertTrue(tracker.allow(1, 1000))
    }

    @Test
    fun rulesAreIndependent() {
        assertTrue(tracker.allow(1, 1000))
        assertTrue(tracker.allow(2, 1000))
    }
}
