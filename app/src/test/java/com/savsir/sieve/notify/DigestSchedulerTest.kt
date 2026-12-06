package com.savsir.sieve.notify

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DigestSchedulerTest {
    private val utc = ZoneId.of("UTC")

    @Test
    fun emptyOrOutOfRangeReturnsNull() {
        val now = ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc)
        assertNull(DigestScheduler.nextFireTime(emptyList(), now))
        assertNull(DigestScheduler.nextFireTime(listOf(-1, 1440, 2000), now))
    }

    @Test
    fun picksNextSameDaySlot() {
        val now = ZonedDateTime.of(2026, 6, 1, 10, 15, 0, 0, utc)
        val next = DigestScheduler.nextFireTime(listOf(8 * 60, 12 * 60, 20 * 60), now)
        assertEquals(ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc), next)
    }

    @Test
    fun exactMatchAdvancesToNextSlot() {
        val now = ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc)
        val next = DigestScheduler.nextFireTime(listOf(8 * 60, 12 * 60, 20 * 60), now)
        assertEquals(ZonedDateTime.of(2026, 6, 1, 20, 0, 0, 0, utc), next)
    }

    @Test
    fun wrapsToTomorrowAfterLastSlot() {
        val now = ZonedDateTime.of(2026, 6, 1, 20, 0, 1, 0, utc)
        val next = DigestScheduler.nextFireTime(listOf(8 * 60, 20 * 60), now)
        assertEquals(ZonedDateTime.of(2026, 6, 2, 8, 0, 0, 0, utc), next)
    }

    @Test
    fun handlesUnsortedDuplicatesAndInvalidEntries() {
        val now = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, utc)
        val next = DigestScheduler.nextFireTime(listOf(1200, -5, 600, 600, 1500, 480), now)
        assertEquals(ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, utc), next)
    }

    @Test
    fun handlesDstSpringForward() {
        val ny = ZoneId.of("America/New_York")
        val now = ZonedDateTime.of(2024, 3, 10, 1, 30, 0, 0, ny)
        // 02:30 does not exist on 2024-03-10 in America/New_York; ZonedDateTime advances to 03:30 EDT.
        val next = DigestScheduler.nextFireTime(listOf(2 * 60 + 30), now)
        assertEquals(ZonedDateTime.of(2024, 3, 10, 3, 30, 0, 0, ny), next)
    }

    @Test
    fun handlesDstFallBackWithoutDoubleFire() {
        val berlin = ZoneId.of("Europe/Berlin")
        val secondTwoThirty = ZonedDateTime.of(2024, 10, 27, 2, 30, 0, 0, berlin)
            .withLaterOffsetAtOverlap()
        val next = DigestScheduler.nextFireTime(listOf(2 * 60 + 30), secondTwoThirty)
        assertEquals(ZonedDateTime.of(2024, 10, 28, 2, 30, 0, 0, berlin), next)
    }
}
