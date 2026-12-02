package com.savsir.sieve.ui.home

import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.data.settings.ListenerStatus
import com.savsir.sieve.ui.onboarding.PermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStateTest {
    private fun perms(
        listener: Boolean = true,
        post: Boolean = true,
        dnd: Boolean = true,
    ) = PermissionSnapshot(
        sdk = 34,
        listenerGranted = listener,
        postGranted = post,
        dndGranted = dnd,
        batteryExempt = true,
    )

    private val connected = ListenerStatus(connected = true, lastConnectedAt = 1_000L)
    private val today = mapOf(DecisionKind.PRIORITIZED to 3)

    @Test
    fun disconnectedShowsWarning() {
        val s = buildHomeState(ListenerStatus(false, 1_000L), perms(), today, emptyList())
        assertFalse(s.listenerOk)
        assertEquals(listOf(HomeWarning.LISTENER_DISCONNECTED), s.warnings)
        assertEquals(1_000L, s.lastConnectedAt)
    }

    @Test
    fun missingListenerPermissionShowsPermissionWarningOnly() {
        val s = buildHomeState(ListenerStatus(false, null), perms(listener = false), today, emptyList())
        assertFalse(s.listenerOk)
        assertEquals(listOf(HomeWarning.LISTENER_PERMISSION_MISSING), s.warnings)
    }

    @Test
    fun missingDndShowsWarning() {
        val s = buildHomeState(connected, perms(dnd = false), today, emptyList())
        assertTrue(s.listenerOk)
        assertEquals(listOf(HomeWarning.DND_MISSING), s.warnings)
    }

    @Test
    fun missingPostShowsWarning() {
        val s = buildHomeState(connected, perms(post = false), today, emptyList())
        assertEquals(listOf(HomeWarning.POST_PERMISSION_MISSING), s.warnings)
    }

    @Test
    fun allGoodNoWarnings() {
        val s = buildHomeState(connected, perms(), today, emptyList())
        assertTrue(s.listenerOk)
        assertTrue(s.warnings.isEmpty())
        assertEquals(today, s.today)
    }
}
