package com.savsir.sieve.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStepsTest {
    private fun snap(sdk: Int, listener: Boolean = false) = PermissionSnapshot(
        sdk = sdk,
        listenerGranted = listener,
        postGranted = false,
        dndGranted = false,
        batteryExempt = false,
    )

    @Test
    fun api26Steps() {
        val steps = applicableSteps(snap(26))
        assertFalse(OnboardingStep.RESTRICTED_SETTINGS in steps)
        assertFalse(OnboardingStep.POST_NOTIFICATIONS in steps)
        assertEquals(
            listOf(
                OnboardingStep.LISTENER_ACCESS,
                OnboardingStep.DND_ACCESS,
                OnboardingStep.BATTERY,
                OnboardingStep.PRESETS,
            ),
            steps,
        )
    }

    @Test
    fun api34StepsInOrder() {
        assertEquals(OnboardingStep.entries.toList(), applicableSteps(snap(34).copy(maker = PhoneMaker.XIAOMI)))
    }

    @Test
    fun makerStepOnlyOnKnownMakers() {
        assertFalse(OnboardingStep.PHONE_MAKER in applicableSteps(snap(34)))
        assertTrue(OnboardingStep.PHONE_MAKER in applicableSteps(snap(34).copy(maker = PhoneMaker.SAMSUNG)))
    }

    @Test
    fun makerStepNeedsConfirmationEvenWhenBatteryExempt() {
        val p = snap(34).copy(batteryExempt = true, maker = PhoneMaker.HONOR)
        assertFalse(isDone(OnboardingStep.PHONE_MAKER, p, false))
        assertTrue(isDone(OnboardingStep.PHONE_MAKER, p, false, makerConfirmed = true))
    }

    @Test
    fun restrictedHiddenOnceListenerGranted() {
        assertFalse(OnboardingStep.RESTRICTED_SETTINGS in applicableSteps(snap(34, listener = true)))
        assertTrue(OnboardingStep.RESTRICTED_SETTINGS in applicableSteps(snap(34, listener = false)))
    }

    @Test
    fun isDoneFollowsSnapshot() {
        val p = snap(34).copy(dndGranted = true)
        assertTrue(isDone(OnboardingStep.DND_ACCESS, p, false))
        assertFalse(isDone(OnboardingStep.BATTERY, p, false))
        assertTrue(isDone(OnboardingStep.PRESETS, p, true))
    }
}
