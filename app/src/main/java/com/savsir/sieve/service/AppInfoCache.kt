package com.savsir.sieve.service

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.LruCache

/** Thread-safe LRU (128 entries) of app labels and icons. Labels fall back to the package name. */
class AppInfoCache(private val pm: PackageManager) {
    private val labels = LruCache<String, String>(MAX_ENTRIES)
    private val icons = LruCache<String, Drawable>(MAX_ENTRIES)

    fun label(pkg: String): String {
        labels.get(pkg)?.let { return it }
        val label = try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().ifBlank { pkg }
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
        labels.put(pkg, label)
        return label
    }

    fun icon(pkg: String): Drawable? {
        icons.get(pkg)?.let { return it }
        val icon = try {
            pm.getApplicationIcon(pkg)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        if (icon != null) icons.put(pkg, icon)
        return icon
    }

    private companion object {
        const val MAX_ENTRIES = 128
    }
}
