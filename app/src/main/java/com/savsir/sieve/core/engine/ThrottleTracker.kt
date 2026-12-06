package com.savsir.sieve.core.engine

/** Rate-limit check request for [ThrottleTracker.allowAll]. */
data class ThrottleRequest(val key: String, val windowMs: Long)

/** Per-rule (or per-rule-and-app) rate limiter. Times are recorded only when allowed. */
class ThrottleTracker(private val clock: () -> Long) {
    private val lastAllowed = HashMap<String, Long>()

    fun allow(ruleId: Long, windowMs: Long): Boolean =
        allowAll(listOf(ThrottleRequest(throttleKey(ruleId, null), windowMs)))

    /**
     * Checks all [requests] atomically against [lastAllowed]; mutates state and invokes [onChanged]
     * only if every request passes (or returns true immediately when [requests] is empty).
     */
    fun allowAll(
        requests: List<ThrottleRequest>,
        onChanged: ((Map<String, Long>) -> Unit)? = null,
    ): Boolean {
        if (requests.isEmpty()) return true
        val snapshot = synchronized(lastAllowed) {
            val now = clock()
            for (req in requests) {
                val last = lastAllowed[req.key]
                if (last != null && now >= last && now - last < req.windowMs) {
                    return false
                }
            }
            for (req in requests) {
                lastAllowed[req.key] = now
            }
            HashMap(lastAllowed)
        }
        onChanged?.invoke(snapshot)
        return true
    }

    fun load(initial: Map<String, Long>) {
        synchronized(lastAllowed) {
            initial.forEach { (key, value) ->
                lastAllowed.merge(key, value, ::maxOf)
            }
        }
    }

    fun snapshot(): Map<String, Long> = synchronized(lastAllowed) {
        HashMap(lastAllowed)
    }

    fun removeRule(ruleId: Long): Map<String, Long> = synchronized(lastAllowed) {
        val prefix = "$ruleId:"
        lastAllowed.keys.removeAll { it.startsWith(prefix) }
        HashMap(lastAllowed)
    }

    companion object {
        fun throttleKey(ruleId: Long, packageName: String?): String =
            if (packageName == null) "$ruleId:*" else "$ruleId:$packageName"
    }
}
