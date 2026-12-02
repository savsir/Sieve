package com.savsir.sieve.notify

import com.savsir.sieve.core.model.Level
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Importance values hard-coded on purpose (NotificationManager.IMPORTANCE_*): HIGH=4, DEFAULT=3, LOW=2.
class ChannelSpecTest {
    @Test
    fun criticalUsesVersionedIdAndAlarm() {
        val spec = ChannelSpecs.forLevel(Level.CRITICAL, 2, true)
        assertEquals("priority_critical_v2", spec.id)
        assertEquals(4, spec.importance)
        assertTrue(spec.bypassDnd)
        assertTrue(spec.alarmSound)
        assertArrayEquals(longArrayOf(0, 800, 400, 800, 400, 800), spec.vibration)
    }

    @Test
    fun criticalWithoutDndDoesNotBypass() {
        val spec = ChannelSpecs.forLevel(Level.CRITICAL, 1, false)
        assertEquals("priority_critical_v1", spec.id)
        assertFalse(spec.bypassDnd)
        assertTrue(spec.alarmSound)
    }

    @Test
    fun highIsHighImportanceWithoutAlarm() {
        val spec = ChannelSpecs.forLevel(Level.HIGH, 3, true)
        assertEquals("priority_high", spec.id)
        assertEquals(4, spec.importance)
        assertFalse(spec.bypassDnd)
        assertFalse(spec.alarmSound)
    }

    @Test
    fun normalIsDefaultImportance() {
        val spec = ChannelSpecs.forLevel(Level.NORMAL, 1, true)
        assertEquals("priority_normal", spec.id)
        assertEquals(3, spec.importance)
        assertFalse(spec.bypassDnd)
        assertFalse(spec.alarmSound)
        assertNull(spec.vibration)
    }

    @Test
    fun stackedIsLowImportance() {
        assertEquals("stacked", ChannelSpecs.STACKED.id)
        assertEquals(2, ChannelSpecs.STACKED.importance)
    }

    @Test
    fun equalityComparesVibrationContents() {
        assertEquals(ChannelSpecs.forLevel(Level.CRITICAL, 2, true), ChannelSpecs.forLevel(Level.CRITICAL, 2, true))
        assertEquals(
            ChannelSpecs.forLevel(Level.CRITICAL, 2, true).hashCode(),
            ChannelSpecs.forLevel(Level.CRITICAL, 2, true).hashCode(),
        )
    }
}
