package com.savsir.sieve.notify

import android.app.NotificationManager
import com.savsir.sieve.core.model.Level

/**
 * What a notification channel should look like; data only, so it stays JVM-testable.
 * The IMPORTANCE_* values are compile-time constants and are inlined (HIGH=4, DEFAULT=3, LOW=2).
 */
data class ChannelSpec(
    val id: String,
    val importance: Int,
    val bypassDnd: Boolean,
    val alarmSound: Boolean,
    val vibration: LongArray?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChannelSpec) return false
        return id == other.id &&
            importance == other.importance &&
            bypassDnd == other.bypassDnd &&
            alarmSound == other.alarmSound &&
            vibration.contentEquals(other.vibration)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + importance
        result = 31 * result + bypassDnd.hashCode()
        result = 31 * result + alarmSound.hashCode()
        result = 31 * result + vibration.contentHashCode()
        return result
    }
}

object ChannelSpecs {
    const val CRITICAL_PREFIX = "priority_critical_v"
    const val HIGH_ID = "priority_high"
    const val NORMAL_ID = "priority_normal"
    const val STACKED_ID = "stacked"
    const val DIGEST_ID = "digest"

    private val CRITICAL_VIBRATION = longArrayOf(0, 800, 400, 800, 400, 800)

    fun criticalId(version: Int): String = "$CRITICAL_PREFIX$version"

    fun forLevel(level: Level, criticalVersion: Int, dndGranted: Boolean): ChannelSpec = when (level) {
        Level.CRITICAL -> ChannelSpec(
            id = criticalId(criticalVersion),
            importance = NotificationManager.IMPORTANCE_HIGH,
            bypassDnd = dndGranted,
            alarmSound = true,
            // Copy so callers cannot mutate the shared pattern.
            vibration = CRITICAL_VIBRATION.copyOf(),
        )
        Level.HIGH -> ChannelSpec(HIGH_ID, NotificationManager.IMPORTANCE_HIGH, false, false, null)
        Level.NORMAL -> ChannelSpec(NORMAL_ID, NotificationManager.IMPORTANCE_DEFAULT, false, false, null)
    }

    val STACKED: ChannelSpec = ChannelSpec(STACKED_ID, NotificationManager.IMPORTANCE_LOW, false, false, null)
    val DIGEST: ChannelSpec = ChannelSpec(DIGEST_ID, NotificationManager.IMPORTANCE_DEFAULT, false, false, null)

    /**
     * R9: recreate the critical channel only when DND access is granted now, the channel exists
     * without bypass, and it was created before access was granted. If it was created with DND
     * access and cannot bypass, the user turned bypass off; that choice is kept.
     */
    fun shouldRecreateCritical(dndGranted: Boolean, existingCanBypass: Boolean?, createdWithDnd: Boolean): Boolean =
        dndGranted && existingCanBypass == false && !createdWithDnd
}
