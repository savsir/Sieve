package com.savsir.sieve.service

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerConnectionTest {
    private var rebinds = 0

    private fun connection(granted: Boolean = true) = ListenerConnection(
        accessGranted = { granted },
        rebindService = { rebinds++ },
        bindGraceMs = 20,
        settleMs = 20,
    )

    @Test
    fun rebindsWhenGrantedButNotConnected() = runBlocking {
        connection().ensureConnected()
        assertEquals(1, rebinds)
    }

    @Test
    fun leavesConnectedServiceAlone() = runBlocking {
        val c = connection()
        c.setConnected(true)
        c.ensureConnected()
        assertEquals(0, rebinds)
    }

    @Test
    fun doesNothingWithoutAccess() = runBlocking {
        connection(granted = false).ensureConnected()
        assertEquals(0, rebinds)
    }

    @Test
    fun settledValueFollowsConnection() = runBlocking {
        val c = connection()
        assertFalse(c.settledConnected.first())
        c.setConnected(true)
        assertTrue(c.settledConnected.first())
    }
}
