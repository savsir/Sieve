package com.savsir.sieve.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/** Schedules and cancels the next daily digest alarm via [AlarmManager]. */
object DigestScheduler {
    private const val REQUEST_CODE = 7701
    private const val PI_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /**
     * Returns the next [ZonedDateTime] strictly after [now] matching any minute-of-day in
     * [timesMinutes] (0..1439), wrapping to tomorrow if all valid slots have already passed today.
     * Returns null when [timesMinutes] has no valid entries.
     */
    fun nextFireTime(timesMinutes: List<Int>, now: ZonedDateTime): ZonedDateTime? {
        val sorted = timesMinutes
            .filter { it in 0..1439 }
            .distinct()
            .sorted()
        if (sorted.isEmpty()) return null

        val today = now.toLocalDate()
        for (m in sorted) {
            val candidate = today.atTime(m / 60, m % 60).atZone(now.zone)
            if (candidate.isAfter(now)) return candidate
        }

        val first = sorted.first()
        return today.plusDays(1).atTime(first / 60, first % 60).atZone(now.zone)
    }

    /** Arms an idle-allowed RTC wakeup alarm for the next fire time, or cancels if none is configured. */
    fun scheduleNext(context: Context, timesMinutes: List<Int>, now: ZonedDateTime = ZonedDateTime.now()) {
        val ctx = context.applicationContext
        val next = nextFireTime(timesMinutes, now)
        if (next == null) {
            cancel(ctx)
            return
        }
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            next.toInstant().toEpochMilli(),
            alarmIntent(ctx),
        )
    }

    /** Cancels any pending digest alarm. */
    fun cancel(context: Context) {
        val ctx = context.applicationContext
        val pi = alarmIntent(ctx)
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pi)
        pi.cancel()
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, DigestAlarmReceiver::class.java),
            PI_FLAGS,
        )
}
