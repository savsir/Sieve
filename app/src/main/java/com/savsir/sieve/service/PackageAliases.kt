package com.savsir.sieve.service

/**
 * Some apps post their notifications through another package. The Gemini app
 * (com.google.android.apps.bard) is a thin shell: its chat replies, Deep Research results and tips
 * are posted by the Google app (com.google.android.googlequicksearchbox). Without an alias those
 * notifications show up as "Google", and a rule, history filter or unmonitored entry for Gemini
 * never sees them.
 */
object PackageAliases {
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
    const val GEMINI_APP = "com.google.android.apps.bard"

    /**
     * The package a notification should be attributed to. [isInstalled] guards against aliasing to
     * an app that is not on the device, which would have no label or icon.
     */
    fun effectivePackage(
        pkg: String,
        channelId: String?,
        shortcutId: String?,
        isInstalled: (String) -> Boolean,
    ): String {
        if (pkg == GOOGLE_APP && isGemini(channelId, shortcutId) && isInstalled(GEMINI_APP)) return GEMINI_APP
        return pkg
    }

    /** Gemini channels are named gemini_* or GeminiChannel_*; chat replies also carry a gemini-* shortcut. */
    private fun isGemini(channelId: String?, shortcutId: String?): Boolean =
        channelId?.startsWith("gemini", ignoreCase = true) == true ||
            shortcutId?.startsWith("gemini", ignoreCase = true) == true
}
