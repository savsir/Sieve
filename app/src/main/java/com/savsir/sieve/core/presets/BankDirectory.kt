package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.NotificationSnapshot

/**
 * Official bank phone numbers for the "Call bank" button. Starts empty on purpose: add an
 * entry only with a number verified on the bank's official website, and record the source URL
 * in a comment next to it. With no entry, the "Call bank" button is not shown.
 */
object BankDirectory {
    private val numbers: Map<String, String> = emptyMap()

    fun phoneFor(n: NotificationSnapshot): String? = numbers[n.packageName]
}
