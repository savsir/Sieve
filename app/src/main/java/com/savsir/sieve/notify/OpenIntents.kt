package com.savsir.sieve.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.savsir.sieve.core.model.NotificationSnapshot

/** Shared PendingIntent builders for re-posted notifications. */
object OpenIntents {
    private const val PI_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /** Intent that opens the original notification's target through [OpenOriginalActivity]. */
    fun openOriginalIntent(context: Context, key: String, pkg: String): Intent =
        Intent(context, OpenOriginalActivity::class.java)
            .putExtra(OpenOriginalActivity.EXTRA_ORIGINAL_KEY, key)
            .putExtra(OpenOriginalActivity.EXTRA_PACKAGE, pkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens the original notification's target through [OpenOriginalActivity]. */
    fun openOriginal(context: Context, requestCode: Int, n: NotificationSnapshot): PendingIntent =
        PendingIntent.getActivity(context, requestCode, openOriginalIntent(context, n.key, n.packageName), PI_FLAGS)
}
