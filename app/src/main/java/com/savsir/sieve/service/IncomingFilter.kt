package com.savsir.sieve.service

import android.app.Notification

data class IncomingMeta(
    val key: String,
    val packageName: String,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val contentHash: Int,
)

/**
 * Whether a notification summarizes a group. Some apps (e.g. DonanımHaber) set the summary flag on
 * every notification without a group; those are ordinary notifications and must reach the rules.
 */
fun isGroupSummary(flags: Int, group: String?): Boolean =
    group != null && (flags and Notification.FLAG_GROUP_SUMMARY) != 0

/**
 * Whether a posted notification should be skipped as a group summary: only if its group has at
 * least one other visible notification. Some apps (e.g. Gemini scheduled actions, posted by the
 * Google app) post a lone summary with no children; that summary is the only thing the user sees
 * and must reach the rules. [hasChildren] is evaluated only for real summaries.
 */
fun isSkippableSummary(flags: Int, group: String?, hasChildren: () -> Boolean): Boolean =
    isGroupSummary(flags, group) && hasChildren()

enum class SkipReason { OWN, ONGOING, SUMMARY, UNMONITORED, DUPLICATE }

/**
 * Cheap pre-filter run before extraction and evaluation. Skips our own notifications, ongoing
 * and group-summary notifications, unmonitored packages, and re-posts of the same key with the
 * same content within [DUPLICATE_WINDOW_MS].
 */
class IncomingFilter(private val ownPackage: String, private val clock: () -> Long) {
    private data class Seen(val contentHash: Int, val lastSeenAt: Long)

    private val seen = HashMap<String, Seen>()

    /**
     * Why [meta] should be skipped, or null to process it. Call once per posted notification:
     * a non-skipped call records the key for duplicate detection.
     */
    fun skipReason(meta: IncomingMeta, unmonitored: Set<String>): SkipReason? = when {
        meta.packageName == ownPackage -> SkipReason.OWN
        meta.isOngoing -> SkipReason.ONGOING
        meta.isGroupSummary -> SkipReason.SUMMARY
        meta.packageName in unmonitored -> SkipReason.UNMONITORED
        isDuplicate(meta) -> SkipReason.DUPLICATE
        else -> null
    }

    private fun isDuplicate(meta: IncomingMeta): Boolean = synchronized(seen) {
        val now = clock()
        val prev = seen[meta.key]
        val duplicate = prev != null &&
            prev.contentHash == meta.contentHash &&
            now - prev.lastSeenAt < DUPLICATE_WINDOW_MS
        // On a duplicate the original timestamp is kept, so a steady stream of re-posts
        // cannot extend the window indefinitely.
        if (!duplicate) {
            seen[meta.key] = Seen(meta.contentHash, now)
            if (seen.size > PRUNE_THRESHOLD) {
                seen.entries.removeAll { now - it.value.lastSeenAt > PRUNE_AGE_MS }
            }
        }
        duplicate
    }

    private companion object {
        const val DUPLICATE_WINDOW_MS = 5_000L
        const val PRUNE_THRESHOLD = 500
        const val PRUNE_AGE_MS = 60_000L
    }
}
