package com.savsir.sieve.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.savsir.sieve.SieveApp
import kotlinx.coroutines.flow.first

/** Daily: deletes history older than the user's retention window. */
class HistoryCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as SieveApp).container
        val days = container.settings.settings.first().historyRetentionDays
        container.history.deleteOlderThan(System.currentTimeMillis() - days * 86_400_000L)
        return Result.success()
    }
}
