package com.savsir.sieve.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.savsir.sieve.R
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.service.AppInfoCache

/**
 * In-memory book of stacked notifications, grouped by package. Children are ordered oldest to
 * newest; a group holds at most [maxPerGroup] children, each living at most [ttlMs]. Thread-safe.
 */
class StackBook(private val clock: () -> Long, val maxPerGroup: Int = 20, val ttlMs: Long = 86_400_000) {
    private class Entry(val snapshot: NotificationSnapshot, val addedAt: Long)

    // package -> (key -> entry), insertion order = oldest first.
    private val groups = HashMap<String, LinkedHashMap<String, Entry>>()

    /** Returns the current children of [n]'s package group (oldest first) after pruning. */
    fun add(n: NotificationSnapshot): List<NotificationSnapshot> = addAndPruned(n).first

    /** Like [add], also returning the keys of children pruned by TTL or cap (never [n] itself). */
    fun addAndPruned(n: NotificationSnapshot): Pair<List<NotificationSnapshot>, List<String>> = synchronized(groups) {
        val now = clock()
        val group = groups.getOrPut(n.packageName) { LinkedHashMap() }
        val pruned = ArrayList<String>()
        // Same key replaces and becomes the newest.
        group.remove(n.key)
        val expired = group.entries.filter { now - it.value.addedAt > ttlMs }.map { it.key }
        expired.forEach { group.remove(it) }
        pruned.addAll(expired)
        group[n.key] = Entry(n, now)
        while (group.size > maxPerGroup) {
            val oldest = group.keys.first()
            group.remove(oldest)
            pruned.add(oldest)
        }
        group.values.map { it.snapshot } to pruned
    }

    /** Removes the child(ren) whose key matches; returns the package whose group became empty, if any. */
    fun removeChild(matches: (key: String) -> Boolean): String? = synchronized(groups) {
        var emptied: String? = null
        val it = groups.entries.iterator()
        while (it.hasNext()) {
            val (pkg, group) = it.next()
            if (group.keys.removeAll { key -> matches(key) } && group.isEmpty()) {
                it.remove()
                emptied = pkg
            }
        }
        emptied
    }

    /** Drops the whole group of the package that matches. */
    fun removeGroup(matches: (pkg: String) -> Boolean) {
        synchronized(groups) { groups.keys.removeAll { pkg -> matches(pkg) } }
    }
}

/** Posts stacked notifications silently, one summary per app. */
class StackManager(context: Context, private val book: StackBook, private val appInfo: AppInfoCache) {
    private val ctx: Context = context.applicationContext

    /** Returns whether the copy was posted; false if it could not be shown to the user. */
    fun add(n: NotificationSnapshot): Boolean {
        try {
            if (!canPost()) return false
            val channelId = ensureStackedChannel(ctx)
            if (isChannelBlocked(channelId)) return false

            val (children, pruned) = book.addAndPruned(n)
            val nm = NotificationManagerCompat.from(ctx)
            pruned.forEach { nm.cancel(TAG_STACK, it.hashCode()) }

            val groupKey = GROUP_PREFIX + n.packageName
            val appLabel = n.appLabel.ifBlank { appInfo.label(n.packageName) }

            val child = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.drawable.ic_stat_sieve)
                .setContentTitle(n.title.ifBlank { appLabel })
                .setContentText(n.text)
                .setSubText(appLabel)
                .setWhen(n.postedAt)
                .setGroup(groupKey)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(OpenIntents.openOriginal(ctx, n.key.hashCode(), n))
                .build()

            val inbox = NotificationCompat.InboxStyle().setBigContentTitle(appLabel)
            // Latest 5, newest first.
            children.takeLast(INBOX_LINES).asReversed().forEach { inbox.addLine(it.title.ifBlank { it.text }) }
            val countText = ctx.resources.getQuantityString(R.plurals.stack_summary_count, children.size, children.size)
            inbox.setSummaryText(countText)

            val summary = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.drawable.ic_stat_sieve)
                .setContentTitle(appLabel)
                .setContentText(countText)
                .setStyle(inbox)
                .setGroup(groupKey)
                .setGroupSummary(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(OpenIntents.openOriginal(ctx, summaryId(n.packageName), n))
                .build()

            notify(nm, n.key.hashCode(), child)
            notify(nm, summaryId(n.packageName), summary)
            return true
        } catch (e: Exception) {
            book.removeChild { it == n.key }
            // Content-free log.
            Log.e(TAG, "Posting stacked notification for ${n.packageName} failed: ${e.javaClass.simpleName}")
            return false
        }
    }

    /**
     * Call when one of our notifications was dismissed, so later summaries do not count it. The summary
     * is not re-posted here: while a whole group is being swiped away that would bring it back.
     */
    fun onRemoved(tag: String?, id: Int) {
        if (tag != TAG_STACK) return
        book.removeGroup { summaryId(it) == id }
        val emptied = book.removeChild { it.hashCode() == id } ?: return
        NotificationManagerCompat.from(ctx).cancel(TAG_STACK, summaryId(emptied))
    }

    /** A copy posted on a channel the user turned off would never be seen. */
    private fun isChannelBlocked(channelId: String): Boolean =
        ctx.getSystemService(NotificationManager::class.java).getNotificationChannel(channelId)?.importance ==
            NotificationManager.IMPORTANCE_NONE

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // Checked in canPost().
    private fun notify(nm: NotificationManagerCompat, id: Int, notification: android.app.Notification) {
        nm.notify(TAG_STACK, id, notification)
    }

    private companion object {
        const val TAG = "SieveStack"

        /** Notification tag; keeps stack ids apart from priority copies (untagged). */
        const val TAG_STACK = "stack"
        const val GROUP_PREFIX = "stack:"
        const val INBOX_LINES = 5

        fun summaryId(pkg: String): Int = (GROUP_PREFIX + pkg).hashCode()
    }
}
