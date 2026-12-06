package com.savsir.sieve.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.savsir.sieve.SieveApp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Re-arms digest and critical-repeat alarms after reboot, app update, or clock/timezone changes. */
class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val appContext = context.applicationContext
        val container = (appContext as? SieveApp)?.container ?: return
        val pending = goAsync()
        container.appScope.launch {
            try {
                guarded("digest reschedule") {
                    val times = container.settings.settings.first().digestTimesMinutes
                    DigestScheduler.scheduleNext(appContext, times)
                }
                guarded("nag reschedule") {
                    NagScheduler(appContext, container.nag).rescheduleAll()
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun guarded(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$what failed: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "SieveBootReschedule"
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
