package com.savsir.sieve.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.savsir.sieve.SieveApp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Fires on each scheduled digest alarm, delivers any queued digest, and arms the next slot. */
class DigestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val container = (appContext as? SieveApp)?.container ?: return
        val pending = goAsync()
        container.appScope.launch {
            try {
                guarded("digest delivery") {
                    DigestManager(appContext, container).deliverNow()
                }
                guarded("digest reschedule") {
                    val times = container.settings.settings.first().digestTimesMinutes
                    DigestScheduler.scheduleNext(appContext, times)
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
        const val TAG = "SieveDigestAlarm"
    }
}
