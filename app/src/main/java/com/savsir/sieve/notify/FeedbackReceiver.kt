package com.savsir.sieve.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.savsir.sieve.SieveApp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** "Not important": marks the history row and dismisses the copy. */
class FeedbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val originalKey = intent.getStringExtra(EXTRA_ORIGINAL_KEY)
        originalKey?.let {
            NotificationManagerCompat.from(context).cancel(PriorityNotifier.notificationId(it))
        }
        // Absent for test notifications, which have no history row.
        val postedAt = if (intent.hasExtra(EXTRA_POSTED_AT)) intent.getLongExtra(EXTRA_POSTED_AT, 0L) else null
        if (originalKey == null || postedAt == null) return

        val container = (context.applicationContext as SieveApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                guarded("history feedback") { container.history.setFeedbackFor(originalKey, postedAt, false) }
                guarded("nag cancel") { NagScheduler(context, container.nag).cancel(originalKey) }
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

    companion object {
        private const val TAG = "SieveFeedback"
        const val EXTRA_POSTED_AT = "com.savsir.sieve.extra.POSTED_AT"
        const val EXTRA_ORIGINAL_KEY = "com.savsir.sieve.extra.ORIGINAL_KEY"
    }
}
