package com.savsir.sieve.service

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.presets.FinancePresets
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.notify.ChannelManager
import com.savsir.sieve.notify.PriorityNotifier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** End-to-end decision path on in-memory DBs with a real [PriorityNotifier]. */
class PriorityFlowTest {
    private lateinit var ctx: Context
    private lateinit var container: AppContainer
    private lateinit var actions: RecordingActions
    private lateinit var handler: NotificationHandler
    private var now = 1_000_000L

    private class RecordingActions(private val notifier: PriorityNotifier) : DecisionActions {
        val cancels = mutableListOf<String>()
        val stacks = mutableListOf<NotificationSnapshot>()
        val digests = mutableListOf<NotificationSnapshot>()
        val criticalNags = mutableListOf<Pair<String, Int>>()
        var stackPosts = true
        var prioritizePosts: Boolean? = null
        var digestSucceeds = true

        override fun cancel(key: String) {
            cancels += key
        }

        override fun prioritize(n: NotificationSnapshot, d: Decision.Prioritize, settings: Settings): Boolean =
            prioritizePosts ?: notifier.show(n, d, settingsOverride = settings)

        override fun stack(n: NotificationSnapshot): Boolean {
            stacks += n
            return stackPosts
        }

        override suspend fun digest(n: NotificationSnapshot, digestTimesMinutes: List<Int>): Boolean {
            digests += n
            return digestSucceeds
        }

        override fun scheduleCriticalNag(n: NotificationSnapshot, d: Decision.Prioritize, repeatMinutes: Int) {
            criticalNags += n.key to repeatMinutes
        }
    }

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(ctx.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        container = AppContainer(ctx, inMemory = true)
        val notifier = PriorityNotifier(ctx, container.settings, AppInfoCache(ctx.packageManager))
        actions = RecordingActions(notifier)
        // Own package differs from the bank's so the filter does not treat it as our own.
        val filter = IncomingFilter(ownPackage = "com.savsir.sieve.test.ownpkg") { now }
        handler = NotificationHandler(container, actions, filter) { now }
        runBlocking { ChannelManager(ctx, container.settings).ensureChannels() }
    }

    @After
    fun tearDown() {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        postedIds.forEach { nm.cancel(it) }
    }

    /** Ids of notifications this test may have posted; cancelled in [tearDown]. */
    private val postedIds = mutableSetOf<Int>()

    /** Polls until [predicate] holds or [timeoutMs] passes; returns our matching notifications. */
    private fun awaitActive(
        n: NotificationSnapshot,
        timeoutMs: Long = 2000,
        stepMs: Long = 50,
        predicate: (List<StatusBarNotification>) -> Boolean,
    ): List<StatusBarNotification> {
        postedIds += n.key.hashCode()
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var copies = activeCopies(n)
        while (!predicate(copies) && SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(stepMs)
            copies = activeCopies(n)
        }
        return copies
    }

    private fun snapshot(key: String, pkg: String, text: String) = NotificationSnapshot(
        key = key,
        packageName = pkg,
        appLabel = pkg,
        title = "Bildirim",
        text = text,
        sender = null,
        postedAt = now,
        isSms = false,
        isRedacted = false,
    )

    private fun meta(n: NotificationSnapshot) = IncomingMeta(
        key = n.key,
        packageName = n.packageName,
        isOngoing = false,
        isGroupSummary = false,
        contentHash = (n.title + n.text).hashCode(),
    )

    private fun activeCopies(n: NotificationSnapshot) = ctx.getSystemService(NotificationManager::class.java)
        .activeNotifications
        .filter { it.id == n.key.hashCode() }

    @Test
    fun bankCardSpendingBecomesSingleCriticalHighlight() = runBlocking {
        container.rules.importRules(FinancePresets.rules)
        val n = snapshot("0|com.garanti.cepsubesi|1|null|10", "com.garanti.cepsubesi", "KARTINIZDAN 1.250,00 TL HARCAMA")
        val m = meta(n)

        val decision = handler.handle(m, null) { n }

        assertTrue("expected Prioritize but was $decision", decision is Decision.Prioritize)
        assertEquals(Level.CRITICAL, (decision as Decision.Prioritize).level)

        val rows = container.history.observe(DecisionKind.PRIORITIZED, null).first()
        assertEquals(1, rows.size)
        assertEquals(Level.CRITICAL, rows[0].level)

        val active = awaitActive(n) { it.isNotEmpty() }
        assertEquals(1, active.size)
        val channelId = active[0].notification.channelId
        assertNotNull(channelId)
        assertTrue("unexpected channel $channelId", channelId.startsWith("priority_critical_v"))

        // Same key and content within 5 s is filtered as a duplicate.
        now += 1_000
        assertNull(handler.handle(m, null) { n })
        Thread.sleep(500)
        assertEquals(1, activeCopies(n).size)
    }

    @Test
    fun blockedDuplicateIsRecancelled() = runBlocking {
        container.rules.upsert(
            Rule(
                name = "Noise",
                packages = setOf("com.example.noise"),
                action = RuleAction.BLOCK,
            ),
        )
        val n = snapshot("0|com.example.noise|2|null|10", "com.example.noise", "Gurultu")
        val m = meta(n)

        val first = handler.handle(m, null) { n }
        assertTrue("expected Block but was $first", first is Decision.Block)
        assertEquals(listOf(n.key), actions.cancels)

        now += 1_000
        assertNull(handler.handle(m, null) { n })
        assertEquals(listOf(n.key, n.key), actions.cancels)
        assertEquals(2, actions.cancels.size)
    }

    @Test
    fun throttleKeepsUpdatesOfTheNotificationStillShowing() = runBlocking {
        container.rules.upsert(
            Rule(
                name = "Chat",
                packages = setOf("com.example.chat"),
                action = RuleAction.THROTTLE,
                throttleWindowMs = 3_600_000L,
            ),
        )
        suspend fun post(key: String, text: String): Decision? {
            val n = snapshot(key, "com.example.chat", text)
            return handler.handle(meta(n), null) { n }
        }

        assertTrue(post("chat1", "first") is Decision.Pass)
        assertTrue(post("chat1", "second") is Decision.Pass)
        assertTrue(actions.cancels.isEmpty())

        assertTrue(post("chat2", "other chat") is Decision.Throttle)
        assertEquals(listOf("chat2"), actions.cancels)

        // Once dismissed, the next message is throttled as usual.
        handler.onRemoved("chat1")
        assertTrue(post("chat1", "third") is Decision.Throttle)
        assertEquals(listOf("chat2", "chat1"), actions.cancels)
    }

    @Test
    fun originalStaysWhenStackedCopyCannotBePosted() = runBlocking {
        container.rules.upsert(
            Rule(name = "Stack", packages = setOf("com.example.stack"), action = RuleAction.STACK),
        )
        actions.stackPosts = false
        val failed = snapshot("s1", "com.example.stack", "one")
        assertTrue(handler.handle(meta(failed), null) { failed } is Decision.Pass)
        assertTrue(actions.cancels.isEmpty())

        actions.stackPosts = true
        val ok = snapshot("s2", "com.example.stack", "two")
        assertTrue(handler.handle(meta(ok), null) { ok } is Decision.Stack)
        assertEquals(listOf("s2"), actions.cancels)
    }

    @Test
    fun hideOriginalOnPrioritizeCancelsOnlyWhenCopyPosts() = runBlocking {
        container.settings.update { it.copy(hideOriginalOnPrioritize = true, criticalRepeatMinutes = 5) }
        container.rules.upsert(
            Rule(
                name = "Critical Alert",
                packages = setOf("com.example.bank"),
                action = RuleAction.PRIORITIZE,
                level = Level.CRITICAL,
            ),
        )

        actions.prioritizePosts = false
        val failed = snapshot("p1", "com.example.bank", "alert 1")
        val failedDecision = handler.handle(meta(failed), null) { failed }
        assertTrue(failedDecision is Decision.Prioritize)
        assertTrue(actions.cancels.isEmpty())
        assertTrue(actions.criticalNags.isEmpty())

        actions.prioritizePosts = true
        val posted = snapshot("p2", "com.example.bank", "alert 2")
        val postedDecision = handler.handle(meta(posted), null) { posted }
        assertTrue(postedDecision is Decision.Prioritize)
        assertEquals(listOf("p2"), actions.cancels)
        assertEquals(listOf("p2" to 5), actions.criticalNags)
    }

    @Test
    fun digestCancelsOriginalOnlyWhenEnqueueSucceeds() = runBlocking {
        container.rules.upsert(
            Rule(
                name = "Newsletter",
                packages = setOf("com.example.news"),
                action = RuleAction.DIGEST,
            ),
        )

        actions.digestSucceeds = false
        val failed = snapshot("d1", "com.example.news", "morning brief")
        val failedDecision = handler.handle(meta(failed), null) { failed }
        assertTrue(failedDecision is Decision.Pass)
        assertTrue(actions.cancels.isEmpty())
        assertEquals(1, container.history.observe(DecisionKind.PASSED, null).first().size)
        assertTrue(container.history.observe(DecisionKind.DIGESTED, null).first().isEmpty())

        actions.digestSucceeds = true
        val ok = snapshot("d2", "com.example.news", "evening brief")
        val okDecision = handler.handle(meta(ok), null) { ok }
        assertTrue(okDecision is Decision.Digest)
        assertEquals(listOf("d2"), actions.cancels)
        assertFalse(container.history.observe(DecisionKind.DIGESTED, null).first().isEmpty())
    }
}
