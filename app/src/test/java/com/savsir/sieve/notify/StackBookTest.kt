package com.savsir.sieve.notify

import com.savsir.sieve.core.model.NotificationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StackBookTest {
    private var now = 1_000L
    private val book = StackBook({ now })

    private fun snap(key: String, pkg: String = "a.pkg") = NotificationSnapshot(
        key = key, packageName = pkg, appLabel = pkg, title = "t$key", text = "x",
        sender = null, postedAt = 0L, isSms = false, isRedacted = false,
    )

    @Test fun groupsByPackage() {
        book.add(snap("1", "a"))
        book.add(snap("2", "b"))
        assertEquals(listOf("1", "3"), book.add(snap("3", "a")).map { it.key })
        assertEquals(listOf("2"), book.add(snap("2", "b")).map { it.key })
    }

    @Test fun capsAtMaxDroppingOldest() {
        var last = emptyList<NotificationSnapshot>()
        for (i in 1..21) last = book.add(snap("k$i"))
        assertEquals(20, last.size)
        assertEquals("k2", last.first().key)
        assertEquals("k21", last.last().key)
    }

    @Test fun prunesExpired() {
        book.add(snap("old"))
        now += 86_400_000L + 1
        assertEquals(listOf("new"), book.add(snap("new")).map { it.key })
    }

    @Test fun sameKeyReplaces() {
        book.add(snap("1"))
        book.add(snap("2"))
        val r = book.add(snap("1").copy(text = "updated"))
        assertEquals(listOf("2", "1"), r.map { it.key })
        assertEquals("updated", r.last().text)
    }

    @Test fun dismissedChildIsNoLongerCounted() {
        book.add(snap("1", "a"))
        book.add(snap("2", "a"))
        assertNull(book.removeChild { it == "1" })
        assertEquals(listOf("2", "3"), book.add(snap("3", "a")).map { it.key })
    }

    @Test fun removingLastChildReportsItsPackage() {
        book.add(snap("1", "a"))
        book.add(snap("2", "b"))
        assertEquals("a", book.removeChild { it == "1" })
        assertNull(book.removeChild { it == "1" })
    }

    @Test fun removeGroupDropsOnlyThatPackage() {
        book.add(snap("1", "a"))
        book.add(snap("2", "b"))
        book.removeGroup { it == "a" }
        assertEquals(listOf("3"), book.add(snap("3", "a")).map { it.key })
        assertEquals(listOf("2", "4"), book.add(snap("4", "b")).map { it.key })
    }

    @Test fun reportsPrunedKeys() {
        book.add(snap("old"))
        now += 86_400_000L + 1
        assertEquals(listOf("old"), book.addAndPruned(snap("new")).second)
    }

    @Test fun restoreIfAbsentIsIdempotentWhenKeyExists() {
        book.add(snap("1").copy(text = "live"))
        now += 5_000L
        book.restoreIfAbsent(snap("1").copy(text = "stale"), addedAt = 500L)
        val items = book.add(snap("2"))
        assertEquals(listOf("1", "2"), items.map { it.key })
        assertEquals("live", items.first().text)
    }

    @Test fun restoreIfAbsentIgnoresExpiredItems() {
        now = 100_000_000L
        book.restoreIfAbsent(snap("expired"), addedAt = now - 86_400_000L - 1L)
        assertEquals(listOf("fresh"), book.add(snap("fresh")).map { it.key })
    }

    @Test fun restoreIfAbsentPreservesInsertionOrderAndCap() {
        for (i in 1..22) {
            book.restoreIfAbsent(snap("k$i"), addedAt = now)
        }
        val items = book.add(snap("k23"))
        assertEquals(20, items.size)
        assertEquals("k4", items.first().key)
        assertEquals("k23", items.last().key)
    }
}
