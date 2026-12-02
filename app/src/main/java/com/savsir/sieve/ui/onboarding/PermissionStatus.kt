package com.savsir.sieve.ui.onboarding

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat

enum class OnboardingStep {
    RESTRICTED_SETTINGS,
    LISTENER_ACCESS,
    POST_NOTIFICATIONS,
    DND_ACCESS,
    BATTERY,
    PRESETS,
}

data class PermissionSnapshot(
    val sdk: Int,
    val listenerGranted: Boolean,
    val postGranted: Boolean,
    val dndGranted: Boolean,
    val batteryExempt: Boolean,
)

/** Steps to show for [p], in enum (spec) order. Pure, so it is JVM-testable. */
fun applicableSteps(p: PermissionSnapshot): List<OnboardingStep> = OnboardingStep.entries.filter { step ->
    when (step) {
        OnboardingStep.RESTRICTED_SETTINGS -> p.sdk >= 33 && !p.listenerGranted
        OnboardingStep.POST_NOTIFICATIONS -> p.sdk >= 33
        else -> true
    }
}

fun isDone(step: OnboardingStep, p: PermissionSnapshot, presetsInstalled: Boolean): Boolean =
    when (step) {
        OnboardingStep.RESTRICTED_SETTINGS -> p.listenerGranted
        OnboardingStep.LISTENER_ACCESS -> p.listenerGranted
        OnboardingStep.POST_NOTIFICATIONS -> p.postGranted
        OnboardingStep.DND_ACCESS -> p.dndGranted
        OnboardingStep.BATTERY -> p.batteryExempt
        OnboardingStep.PRESETS -> presetsInstalled
    }

fun readPermissions(context: Context): PermissionSnapshot {
    val ctx = context.applicationContext
    val nm = ctx.getSystemService(NotificationManager::class.java)
    val pm = ctx.getSystemService(PowerManager::class.java)
    return PermissionSnapshot(
        sdk = Build.VERSION.SDK_INT,
        listenerGranted = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName),
        postGranted = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
        dndGranted = nm.isNotificationPolicyAccessGranted,
        batteryExempt = pm.isIgnoringBatteryOptimizations(ctx.packageName),
    )
}
