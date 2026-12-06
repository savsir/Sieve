package com.savsir.sieve.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.savsir.sieve.SieveApp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Cancels any pending critical repeat reminders when the user swipes away a priority copy. */
class PriorityDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_ORIGINAL_KEY) ?: return
        val container = (context.applicationContext as SieveApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                NagScheduler(context, container.nag).cancel(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Dismiss nag cancel failed: ${e.javaClass.simpleName}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SieveDismiss"
        const val EXTRA_ORIGINAL_KEY = "com.savsir.sieve.extra.ORIGINAL_KEY"
    }
}
