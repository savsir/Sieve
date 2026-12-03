package com.savsir.sieve.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.data.history.AppDecisionCount
import com.savsir.sieve.data.history.HistoryDatabase
import com.savsir.sieve.data.history.HistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryDaoTest {
    private lateinit var db: HistoryDatabase
    private lateinit var repo: HistoryRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            HistoryDatabase::class.java,
        ).build()
        repo = HistoryRepository(db.historyDao())
    }

    @After
    fun tearDown() = db.close()

    private fun snap(pkg: String, at: Long) = NotificationSnapshot(
        key = "k$pkg$at", packageName = pkg, appLabel = pkg, title = "t", text = "x",
        sender = null, postedAt = at, isSms = false, isRedacted = false,
    )

    private val block = Decision.Block(listOf(1L))
    private val prio = Decision.Prioritize(Level.HIGH, listOf(2L, 3L), "r")

    @Test
    fun countsSinceGroupsByDecision() = runTest {
        repo.insert(snap("a", 100), block)
        repo.insert(snap("a", 200), block)
        repo.insert(snap("b", 300), prio)
        repo.insert(snap("b", 10), prio)
        val counts = repo.countsSince(50).first()
        assertEquals(mapOf(DecisionKind.BLOCKED to 2, DecisionKind.PRIORITIZED to 1), counts)
    }

    @Test
    fun appCountsGroupByAppAndCountImportant() = runTest {
        repo.insert(snap("a", 10), block)
        repo.insert(snap("a", 100), block)
        repo.insert(snap("a", 200), block)
        repo.insert(snap("b", 300), block)
        repo.setFeedback(repo.insert(snap("a", 400), block), important = true)
        repo.setFeedback(repo.insert(snap("b", 500), block), important = false)
        repo.insert(snap("b", 600), prio)
        val counts = repo.appCountsSince(50).first()
        assertEquals(
            setOf(
                AppDecisionCount("a", "a", DecisionKind.BLOCKED, c = 3, important = 1),
                AppDecisionCount("b", "b", DecisionKind.BLOCKED, c = 2, important = 0),
                AppDecisionCount("b", "b", DecisionKind.PRIORITIZED, c = 1, important = 0),
            ),
            counts.toSet(),
        )
    }

    @Test
    fun deleteOlderThanKeepsRecent() = runTest {
        repo.insert(snap("a", 100), block)
        repo.insert(snap("a", 500), block)
        repo.deleteOlderThan(300)
        val rows = repo.observe(null, null).first()
        assertEquals(listOf(500L), rows.map { it.snapshot.postedAt })
    }

    @Test
    fun filterByDecisionAndPackage() = runTest {
        repo.insert(snap("a", 100), block)
        repo.insert(snap("a", 200), prio)
        repo.insert(snap("b", 300), prio)
        assertEquals(2, repo.observe(DecisionKind.PRIORITIZED, null).first().size)
        assertEquals(2, repo.observe(null, "a").first().size)
        val both = repo.observe(DecisionKind.PRIORITIZED, "a").first()
        assertEquals(1, both.size)
        assertEquals(listOf(2L, 3L), both.single().matchedRuleIds)
        assertEquals(Level.HIGH, both.single().level)
    }
}
