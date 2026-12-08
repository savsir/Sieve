package com.savsir.sieve

import android.app.Application
import android.util.Log
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.notify.ChannelManager
import com.savsir.sieve.notify.DigestScheduler
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.core.content.pm.ShortcutManagerCompat
import com.savsir.sieve.work.HistoryCleanupWorker
import java.util.concurrent.TimeUnit

class SieveApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.sensitiveAccess.start()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "history_cleanup",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HistoryCleanupWorker>(1, TimeUnit.DAYS).build(),
        )
        ensureChannels()
        container.appScope.launch { removeLegacyConversationShortcut() }
        upgradePresets()
        scheduleNextDigest()
    }

    /** Cheap and idempotent, so it runs on every start; it also catches older rules restored from a backup. */
    private fun upgradePresets() {
        container.appScope.launch {
            try {
                container.rules.upgradePresets()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Upgrading presets failed: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun scheduleNextDigest() {
        container.appScope.launch {
            try {
                val times = container.settings.settings.first().digestTimesMinutes
                DigestScheduler.scheduleNext(this@SieveApp, times)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Scheduling digest failed: ${e.javaClass.simpleName}")
            }
        }
    }

    /** Also called whenever the app is opened: DND access may have been granted since the last time. */
    fun ensureChannels() {
        container.appScope.launch {
            try {
                ChannelManager(this@SieveApp, container.settings).ensureChannels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Creating channels failed: ${e.javaClass.simpleName}")
            }
        }
    }

    /** CRITICAL used to be posted as a conversation on this shortcut; remove it from older installs. */
    private fun removeLegacyConversationShortcut() {
        try {
            val ids = listOf(LEGACY_SHORTCUT_ID)
            ShortcutManagerCompat.removeLongLivedShortcuts(this, ids)
            ShortcutManagerCompat.removeDynamicShortcuts(this, ids)
        } catch (e: Exception) {
            Log.w(TAG, "Removing legacy shortcut failed: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "SieveApp"
        const val LEGACY_SHORTCUT_ID = "sieve_priority"
    }
}
