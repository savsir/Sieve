package com.savsir.sieve.notify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShouldRecreateCriticalTest {
    @Test
    fun dndGrantedAfterCreationRecreates() {
        assertTrue(ChannelSpecs.shouldRecreateCritical(dndGranted = true, existingCanBypass = false, createdWithDnd = false))
    }

    @Test
    fun userTurnedBypassOffIsRespected() {
        assertFalse(ChannelSpecs.shouldRecreateCritical(dndGranted = true, existingCanBypass = false, createdWithDnd = true))
    }

    @Test
    fun noDndAccessNeverRecreates() {
        assertFalse(ChannelSpecs.shouldRecreateCritical(dndGranted = false, existingCanBypass = false, createdWithDnd = false))
    }

    @Test
    fun missingOrBypassingChannelNotRecreated() {
        assertFalse(ChannelSpecs.shouldRecreateCritical(dndGranted = true, existingCanBypass = null, createdWithDnd = false))
        assertFalse(ChannelSpecs.shouldRecreateCritical(dndGranted = true, existingCanBypass = true, createdWithDnd = false))
    }
}
