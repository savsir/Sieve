package com.savsir.sieve.service

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap

/** Thread-safe LRU (128 entries) of app labels, icons, and icon bitmaps. Labels fall back to the package name. */
class AppInfoCache(private val pm: PackageManager) {
    private val labels = LruCache<String, String>(MAX_ENTRIES)
    private val icons = LruCache<String, Drawable>(MAX_ENTRIES)
    private val bitmaps = LruCache<String, Bitmap>(MAX_ENTRIES)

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

    /** Not cached: rarely called, and the answer changes when the app is installed or removed. */
    fun isInstalled(pkg: String): Boolean = try {
        pm.getApplicationInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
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

    fun cachedBitmap(pkg: String): Bitmap? = bitmaps.get(pkg)

    fun bitmap(pkg: String, sizePx: Int = 96): Bitmap? {
        bitmaps.get(pkg)?.let { return it }
        val bmp = try {
            icon(pkg)?.toBitmap(sizePx, sizePx)
        } catch (_: Exception) {
            null
        }
        if (bmp != null) bitmaps.put(pkg, bmp)
        return bmp
    }

    private companion object {
        const val MAX_ENTRIES = 128
    }
}
