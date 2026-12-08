package com.savsir.sieve.ui.rules

import android.content.pm.PackageManager
import android.util.Log
import java.text.Collator
import kotlin.coroutines.cancellation.CancellationException

data class AppEntry(val pkg: String, val label: String)

/**
 * Installed apps sorted by label, for the app pickers; [excludePackage] is left out. Blocking: call
 * it off the main thread. Empty when the list cannot be read.
 */
@Suppress("DEPRECATION")
internal fun loadInstalledApps(pm: PackageManager, excludePackage: String? = null): List<AppEntry> = try {
    val collator = Collator.getInstance()
    pm.getInstalledApplications(0)
        .filter { it.packageName != excludePackage }
        .map { AppEntry(it.packageName, pm.getApplicationLabel(it).toString().ifBlank { it.packageName }) }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("SieveInstalledApps", "Listing apps failed: ${e.javaClass.simpleName}")
    emptyList()
}
