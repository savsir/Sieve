package com.savsir.sieve.core.engine

import org.junit.Assert.assertEquals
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

    @Test
    fun allowAllIsAtomicWhenAnyRequestFails() {
        assertTrue(tracker.allow(1, 1000))
        time += 500
        var callbackCount = 0
        val requests = listOf(
            ThrottleRequest(ThrottleTracker.throttleKey(1, null), 1000),
            ThrottleRequest(ThrottleTracker.throttleKey(2, null), 1000),
        )
        assertFalse(tracker.allowAll(requests) { callbackCount++ })
        assertEquals(0, callbackCount)
        // Rule 2 was not recorded when rule 1 failed.
        assertTrue(tracker.allow(2, 1000))
    }

    @Test
    fun allowAllEmptyReturnsTrueWithoutCallback() {
        var called = false
        assertTrue(tracker.allowAll(emptyList()) { called = true })
        assertFalse(called)
        assertTrue(tracker.snapshot().isEmpty())
    }

    @Test
    fun perAppKeysAreIndependent() {
        val reqA = listOf(ThrottleRequest(ThrottleTracker.throttleKey(1, "com.a"), 1000))
        val reqB = listOf(ThrottleRequest(ThrottleTracker.throttleKey(1, "com.b"), 1000))
        assertTrue(tracker.allowAll(reqA))
        assertTrue(tracker.allowAll(reqB))
        assertFalse(tracker.allowAll(reqA))
    }

    @Test
    fun loadSnapshotAndRemoveRule() {
        var lastSnapshot: Map<String, Long>? = null
        tracker.allowAll(
            listOf(
                ThrottleRequest(ThrottleTracker.throttleKey(1, "com.a"), 1000),
                ThrottleRequest(ThrottleTracker.throttleKey(2, null), 1000),
            ),
        ) { lastSnapshot = it }
        assertEquals(mapOf("1:com.a" to 1_000L, "2:*" to 1_000L), lastSnapshot)

        val restored = ThrottleTracker { time }
        restored.load(lastSnapshot!!)
        assertEquals(lastSnapshot, restored.snapshot())

        val afterRemove = restored.removeRule(1)
        assertEquals(mapOf("2:*" to 1_000L), afterRemove)
        assertEquals(mapOf("2:*" to 1_000L), restored.snapshot())
    }

    @Test
    fun clockMovingBackwardsAllowsNotification() {
        assertTrue(tracker.allow(1, 1000))
        time = 500L
        assertTrue(tracker.allow(1, 1000))
    }

    @Test
    fun loadMergesWithoutWipingNewerEntries() {
        time = 2_000L
        assertTrue(tracker.allow(1, 1000))
        tracker.load(mapOf("1:*" to 500L, "2:*" to 1_500L))
        assertEquals(mapOf("1:*" to 2_000L, "2:*" to 1_500L), tracker.snapshot())
    }
}
