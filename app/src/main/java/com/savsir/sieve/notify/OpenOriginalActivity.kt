package com.savsir.sieve.notify

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.savsir.sieve.SieveApp
import kotlinx.coroutines.launch

/**
 * Invisible trampoline-free opener: started directly by the notification, it fires the original's
 * content intent while in the foreground, explicitly allowing the background activity start on
 * API 34+. Falls back to the original app's launcher intent.
 */
class OpenOriginalActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val key = intent.getStringExtra(EXTRA_ORIGINAL_KEY)
            val pkg = intent.getStringExtra(EXTRA_PACKAGE)
            // Action buttons do not auto-cancel; dismiss the copy either way.
            if (key != null) {
                NotificationManagerCompat.from(this).cancel(PriorityNotifier.notificationId(key))
                val app = application as SieveApp
                app.container.appScope.launch {
                    runCatching { NagScheduler(this@OpenOriginalActivity, app.container.nag).cancel(key) }
                }
            }
            val pi = key?.let { PendingIntentCache.get(it) }
            if (pi == null || !send(pi)) launchApp(pkg)
        } catch (e: Exception) {
            Log.w(TAG, "Opening original failed: ${e.javaClass.simpleName}")
        } finally {
            finish()
        }
    }

    private fun send(pi: PendingIntent): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION") // MODE_BACKGROUND_ACTIVITY_START_ALLOWED is deprecated on API 36.
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
            pi.send(this, 0, null, null, null, null, options)
        } else {
            pi.send()
        }
        true
    } catch (e: PendingIntent.CanceledException) {
        false
    }

    private fun launchApp(pkg: String?) {
        if (pkg == null) return
        val launch: Intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    companion object {
        private const val TAG = "SieveOpenOriginal"
        const val EXTRA_ORIGINAL_KEY = "com.savsir.sieve.extra.ORIGINAL_KEY"
        const val EXTRA_PACKAGE = "com.savsir.sieve.extra.PACKAGE"
    }
}
