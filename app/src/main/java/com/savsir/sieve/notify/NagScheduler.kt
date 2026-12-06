package com.savsir.sieve.notify

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.data.history.NagRepository
import com.savsir.sieve.data.history.PendingNagEntity

/** Schedules, cancels, and restores AlarmManager repeat reminders for critical priority copies. */
class NagScheduler(context: Context, private val repo: NagRepository) {
    private val ctx: Context = context.applicationContext

    suspend fun scheduleInitial(n: NotificationSnapshot, d: Decision.Prioritize, repeatMinutes: Int) {
        if (repeatMinutes <= 0) return
        val nextFireAt = System.currentTimeMillis() + repeatMinutes * 60_000L
        val entity = PendingNagEntity(
            originalKey = n.key,
            packageName = n.packageName,
            appLabel = n.appLabel,
            title = n.title,
            text = n.text,
            reasonRuleName = d.reasonRuleName,
            reasonPresetId = d.reasonPresetId,
            postedAt = n.postedAt,
            remainingRepeats = MAX_REPEATS,
            nextFireAt = nextFireAt,
        )
        repo.upsert(entity)
        arm(n.key, nextFireAt)
    }

    suspend fun cancel(originalKey: String) {
        val pi = PendingIntent.getBroadcast(
            ctx,
            PriorityNotifier.notificationId(originalKey),
            alarmIntentBase(originalKey),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pi != null) {
            alarmManager()?.cancel(pi)
            pi.cancel()
        }
        repo.deleteByKey(originalKey)
    }

    suspend fun rescheduleAll() {
        val nm = notificationManager() ?: return
        val activeIds = nm.activeNotifications
            .asSequence()
            .filter { it.tag == null }
            .map { it.id }
            .toSet()
        val now = System.currentTimeMillis()
        for (entity in repo.getAll()) {
            if (PriorityNotifier.notificationId(entity.originalKey) !in activeIds) {
                repo.deleteByKey(entity.originalKey)
            } else {
                arm(entity.originalKey, maxOf(entity.nextFireAt, now + RESCHEDULE_LEAD_MS))
            }
        }
    }

    /** Arms an idle-tolerant wakeup alarm for [originalKey] at [triggerAtMillis]. */
    fun arm(originalKey: String, triggerAtMillis: Long) {
        val am = alarmManager() ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            PriorityNotifier.notificationId(originalKey),
            alarmIntentBase(originalKey),
            PI_FLAGS,
        )
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (e: Exception) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (fallback: Exception) {
                Log.w(TAG, "Arming nag alarm failed: ${fallback.javaClass.simpleName}")
            }
        }
    }

    private fun alarmIntentBase(originalKey: String): Intent =
        Intent(ctx, NagAlarmReceiver::class.java).putExtra(EXTRA_ORIGINAL_KEY, originalKey)

    private fun alarmManager(): AlarmManager? = ctx.getSystemService(AlarmManager::class.java)

    private fun notificationManager(): NotificationManager? = ctx.getSystemService(NotificationManager::class.java)

    companion object {
        private const val TAG = "SieveNag"
        private const val RESCHEDULE_LEAD_MS = 5_000L
        private const val PI_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        const val MAX_REPEATS = 3
        const val EXTRA_ORIGINAL_KEY = "com.savsir.sieve.extra.NAG_KEY"
    }
}
