package com.savsir.sieve.notify

import android.app.PendingIntent

/** Thread-safe LRU (256 entries) of original notifications' content intents, keyed by sbn key. */
object PendingIntentCache {
    private const val MAX_ENTRIES = 256

    private val map = object : LinkedHashMap<String, PendingIntent>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PendingIntent>?): Boolean =
            size > MAX_ENTRIES
    }

    /** A null [pi] removes the entry. */
    fun put(key: String, pi: PendingIntent?) {
        synchronized(map) {
            if (pi == null) map.remove(key) else map[key] = pi
        }
    }

    fun get(key: String): PendingIntent? = synchronized(map) { map[key] }
}
