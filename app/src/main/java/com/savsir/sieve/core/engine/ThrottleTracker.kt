package com.savsir.sieve.core.engine

/** Per-rule rate limiter. The time is recorded only when a notification is allowed. */
class ThrottleTracker(private val clock: () -> Long) {
    private val lastAllowed = HashMap<Long, Long>()

    fun allow(ruleId: Long, windowMs: Long): Boolean = synchronized(lastAllowed) {
        val now = clock()
        val last = lastAllowed[ruleId]
        if (last == null || now - last >= windowMs) {
            lastAllowed[ruleId] = now
            true
        } else {
            false
        }
    }
}
