package com.savsir.sieve.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.savsir.sieve.MainActivity
import com.savsir.sieve.R
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.history.DigestEntity
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/** Queues digest-matched notifications and posts a single summary notification on schedule. */
class DigestManager(context: Context, private val container: AppContainer) {
    private val ctx: Context = context.applicationContext

    /** Persists [n] into the digest queue and ensures the next digest alarm is armed. */
    suspend fun enqueue(n: NotificationSnapshot, timesMinutes: List<Int>): Boolean {
        return try {
            container.digest.upsert(
                DigestEntity(
                    key = n.key,
                    packageName = n.packageName,
                    appLabel = n.appLabel,
                    title = n.title,
                    text = n.text,
                    postedAt = n.postedAt,
                    queuedAt = System.currentTimeMillis(),
                ),
            )
            DigestScheduler.scheduleNext(ctx, timesMinutes)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Content-free log.
            Log.e(TAG, "Enqueuing digest item for ${n.packageName} failed: ${e.javaClass.simpleName}")
            false
        }
    }

    /**
     * Posts a summary notification for all queued digest items, removes delivered items, and
     * schedules the next digest. Leaves queued items untouched if posting is not permitted.
     */
    suspend fun deliverNow(): Boolean {
        return try {
            val items = container.digest.getAll()
            if (items.isEmpty()) return true
            if (!canPost()) return false
            val channelId = ensureDigestChannel(ctx)
            if (isChannelBlocked(ctx, channelId)) return false

            val title = ctx.resources.getQuantityString(R.plurals.digest_notif_title, items.size, items.size)
            val appCount = items.map { it.packageName }.distinct().size
            val body = ctx.resources.getQuantityString(R.plurals.digest_notif_body, appCount, items.size, appCount)

            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(title)
                .setSummaryText(body)
            items.takeLast(MAX_INBOX_LINES).asReversed().forEach { item ->
                inbox.addLine("${item.appLabel}: ${item.title.ifBlank { item.text }}")
            }

            val intent = Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_HISTORY_FILTER, DecisionKind.DIGESTED.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val contentIntent = PendingIntent.getActivity(ctx, DIGEST_NOTIF_ID, intent, PI_FLAGS)

            val notification = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.drawable.ic_stat_sieve)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(inbox)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(contentIntent)
                .build()

            notify(NotificationManagerCompat.from(ctx), notification)
            container.digest.deleteDelivered(items)
            val times = container.settings.settings.first().digestTimesMinutes
            DigestScheduler.scheduleNext(ctx, times)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Content-free log.
            Log.e(TAG, "Delivering digest failed: ${e.javaClass.simpleName}")
            false
        }
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return ctx.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true
    }

    @SuppressLint("MissingPermission") // Checked in canPost().
    private fun notify(nm: NotificationManagerCompat, notification: android.app.Notification) {
        nm.notify(TAG_DIGEST, DIGEST_NOTIF_ID, notification)
    }

    companion object {
        private const val TAG = "SieveDigest"
        private const val MAX_INBOX_LINES = 7
        private const val PI_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        const val EXTRA_OPEN_HISTORY_FILTER = "com.savsir.sieve.extra.OPEN_HISTORY_FILTER"
        const val TAG_DIGEST = "digest"
        const val DIGEST_NOTIF_ID = 7702
    }
}
