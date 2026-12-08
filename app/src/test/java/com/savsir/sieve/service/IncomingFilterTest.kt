package com.savsir.sieve.service

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingFilterTest {
    private var time = 0L
    private val filter = IncomingFilter(OWN) { time }

    private fun meta(
        key: String = "k1",
        pkg: String = "com.example.app",
        ongoing: Boolean = false,
        summary: Boolean = false,
        hash: Int = 42,
    ) = IncomingMeta(
        key = key,
        packageName = pkg,
        isOngoing = ongoing,
        isGroupSummary = summary,
        contentHash = hash,
    )

    @Test
    fun ownPackageSkipped() {
        assertEquals(SkipReason.OWN, filter.skipReason(meta(pkg = OWN), emptySet()))
    }

    @Test
    fun ongoingSkipped() {
        assertEquals(SkipReason.ONGOING, filter.skipReason(meta(ongoing = true), emptySet()))
    }

    @Test
    fun groupSummarySkipped() {
        assertEquals(SkipReason.SUMMARY, filter.skipReason(meta(summary = true), emptySet()))
    }

    @Test
    fun summaryFlagCountsOnlyWithGroup() {
        val summary = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_AUTO_CANCEL
        assertTrue(isGroupSummary(summary, "messages"))
        assertFalse(isGroupSummary(summary, null))
        assertFalse(isGroupSummary(Notification.FLAG_AUTO_CANCEL, "messages"))
        // A summary is skipped only when its group has a visible child.
        assertTrue(isSkippableSummary(summary, "messages") { true })
        assertFalse(isSkippableSummary(summary, "messages") { false })
        assertFalse(isSkippableSummary(summary, null) { error("not called for a groupless notification") })
    }

    @Test
    fun unmonitoredSkipped() {
        assertEquals(SkipReason.UNMONITORED, filter.skipReason(meta(pkg = "com.muted"), setOf("com.muted")))
    }

    @Test
    fun duplicateWithin5sSkipped() {
        time = 0
        assertNull(filter.skipReason(meta(), emptySet()))
        time = 4_999
        assertEquals(SkipReason.DUPLICATE, filter.skipReason(meta(), emptySet()))
        time = 5_001
        assertNull(filter.skipReason(meta(), emptySet()))
    }

    @Test
    fun duplicateReasonReported() {
        time = 0
        assertNull(filter.skipReason(meta(), emptySet()))
        time = 1_000
        assertEquals(SkipReason.DUPLICATE, filter.skipReason(meta(), emptySet()))
        assertEquals(SkipReason.OWN, filter.skipReason(meta(pkg = OWN), emptySet()))
    }

    @Test
    fun sameKeyNewContentNotSkipped() {
        time = 0
        assertNull(filter.skipReason(meta(hash = 1), emptySet()))
        time = 100
        assertNull(filter.skipReason(meta(hash = 2), emptySet()))
    }

    private companion object {
        const val OWN = "com.savsir.sieve"
    }
}
