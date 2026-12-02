package com.savsir.sieve

import android.app.Application
import android.util.Log
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.notify.ChannelManager
import kotlin.coroutines.cancellation.CancellationException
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
        container.appScope.launch {
            try {
                ChannelManager(this@SieveApp, container.settings).ensureChannels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Creating channels failed: ${e.javaClass.simpleName}")
            }
            removeLegacyConversationShortcut()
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
