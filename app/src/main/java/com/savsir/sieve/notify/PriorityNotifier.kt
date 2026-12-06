package com.savsir.sieve.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.presets.ruleDisplayName
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.data.settings.SettingsRepository
import com.savsir.sieve.service.AppInfoCache
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Re-posts a prioritized notification as the app's own, colored by level: every level uses a
 * colored DecoratedCustomViewStyle with rounded corners. CRITICAL additionally alerts through
 * its own channel (alarm sound, vibration, DND bypass).
 */
class PriorityNotifier(context: Context, private val settings: SettingsRepository, private val appInfo: AppInfoCache) {
    private val ctx: Context = context.applicationContext
    private val channels = ChannelManager(ctx, settings)

    /** Latest settings, kept fresh by [start]; defaults until the first emission. */
    @Volatile var current: Settings = Settings()

    /** Scope from [start], used to persist channel facts from the non-suspend posting path. */
    @Volatile private var scope: CoroutineScope? = null

    fun start(scope: CoroutineScope) {
        this.scope = scope
        scope.launch {
            try {
                settings.settings.collect { current = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Settings collection failed: ${e.javaClass.simpleName}")
            }
        }
    }

    fun show(n: NotificationSnapshot, d: Decision.Prioritize, settingsOverride: Settings? = null): Boolean =
        post(n, d, recordHistory = true, settingsOverride = settingsOverride)

    fun showTest(level: Level, settingsOverride: Settings? = null): Boolean {
        val n = NotificationSnapshot(
            key = "sieve:test:${level.name}",
            packageName = ctx.packageName,
            appLabel = ctx.getString(R.string.app_name),
            title = ctx.getString(R.string.test_notif_title, ctx.getString(levelLabelRes(level))),
            text = ctx.getString(R.string.test_notif_text),
            sender = null,
            postedAt = System.currentTimeMillis(),
            isSms = false,
            isRedacted = false,
        )
        val d = Decision.Prioritize(level, emptyList(), ctx.getString(R.string.test_notif_reason))
        return post(n, d, recordHistory = false, settingsOverride = settingsOverride)
    }

    fun reAlert(n: NotificationSnapshot, d: Decision.Prioritize, settingsOverride: Settings? = null): Boolean =
        post(n, d, recordHistory = true, settingsOverride = settingsOverride)

    fun cancel(originalKey: String) {
        NotificationManagerCompat.from(ctx).cancel(notificationId(originalKey))
    }

    private fun post(
        n: NotificationSnapshot,
        d: Decision.Prioritize,
        recordHistory: Boolean,
        settingsOverride: Settings? = null,
    ): Boolean {
        return try {
            if (!canPost()) return false
            val s = settingsOverride ?: current
            val id = notificationId(n.key)
            val color = s.levelColors[d.level] ?: LevelColors.DEFAULT.getValue(d.level)
            val channelId = channels.channelIdFor(d.level, s.criticalChannelVersion) { dnd ->
                persistCriticalCreated(s.criticalChannelVersion, dnd)
            }
            if (isChannelBlocked(ctx, channelId)) return false
            val levelLabel = ctx.getString(levelLabelRes(d.level))
            val openPi = openIntent(id, n)

            val builder = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.drawable.ic_stat_sieve)
                .setColor(color)
                .setContentTitle(n.title.ifBlank { n.appLabel })
                .setContentText(n.text)
                .setSubText(levelLabel)
                // A fresh timestamp keeps the copy near the top of the shade.
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(openPi)
                .setPublicVersion(publicVersion(channelId, color, n.appLabel, levelLabel))
                .addAction(NotificationCompat.Action.Builder(0, ctx.getString(R.string.action_open), openPi).build())
                .addAction(
                    NotificationCompat.Action.Builder(
                        0,
                        ctx.getString(R.string.action_not_important),
                        feedbackIntent(id, n, recordHistory),
                    ).build()
                )

            if (recordHistory) {
                builder.setDeleteIntent(dismissIntent(id, n.key))
            }

            if (d.level == Level.CRITICAL) {
                builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
            }

            applyCustomView(builder, n, d, color, levelLabel)

            notify(id, builder.build())
            true
        } catch (e: Exception) {
            // Content-free log.
            Log.e(TAG, "Posting priority copy for ${n.packageName} failed: ${e.javaClass.simpleName}")
            false
        }
    }

    /** R9: record whether DND access was granted when the critical channel was created. */
    private fun persistCriticalCreated(version: Int, dndGranted: Boolean) {
        scope?.launch {
            try {
                settings.update {
                    // A concurrent migration may have moved on; only describe the channel we created.
                    if (it.criticalChannelVersion == version) it.copy(criticalChannelCreatedWithDnd = dndGranted) else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Persisting channel state failed: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun applyCustomView(
        builder: NotificationCompat.Builder,
        n: NotificationSnapshot,
        d: Decision.Prioritize,
        color: Int,
        levelLabel: String,
    ) {
        val onColor = ContrastColors.onColor(color)
        val icon = appIconBitmapOrNull(n.packageName)
        val reason = ctx.getString(
            R.string.priority_reason,
            ruleDisplayName(ctx.resources, d.reasonPresetId, d.reasonRuleName),
        )

        fun fill(layout: Int, withReason: Boolean): RemoteViews = RemoteViews(ctx.packageName, layout).apply {
            // Tints the rounded white shape; SRC_ATOP leaves the transparent corners clear.
            setInt(R.id.bg, "setColorFilter", color)
            if (icon != null) {
                setImageViewBitmap(R.id.app_icon, icon)
            } else {
                setViewVisibility(R.id.app_icon, android.view.View.GONE)
            }
            setTextViewText(R.id.app_label, n.appLabel)
            setTextViewText(R.id.level_label, levelLabel)
            setTextViewText(R.id.title, n.title)
            setTextViewText(R.id.text, n.text)
            setTextColor(R.id.app_label, onColor)
            setTextColor(R.id.level_label, onColor)
            setTextColor(R.id.title, onColor)
            setTextColor(R.id.text, onColor)
            if (withReason) {
                setTextViewText(R.id.reason, reason)
                setTextColor(R.id.reason, onColor)
            }
        }

        builder.setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(fill(R.layout.notif_priority_collapsed, withReason = false))
            .setCustomBigContentView(fill(R.layout.notif_priority_expanded, withReason = true))
            .setCustomHeadsUpContentView(fill(R.layout.notif_priority_collapsed, withReason = false))
    }

    private fun publicVersion(channelId: String, color: Int, appLabel: String, levelLabel: String): Notification =
        NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_stat_sieve)
            .setColor(color)
            .setContentTitle(appLabel)
            .setContentText(levelLabel)
            .build()

    private fun openIntent(id: Int, n: NotificationSnapshot): PendingIntent =
        OpenIntents.openOriginal(ctx, requestCode(id, RC_OPEN), n)

    private fun feedbackIntent(id: Int, n: NotificationSnapshot, recordHistory: Boolean): PendingIntent {
        val intent = Intent(ctx, FeedbackReceiver::class.java)
            .putExtra(FeedbackReceiver.EXTRA_ORIGINAL_KEY, n.key)
        // The history row is written after posting, so it is found by key and post time, not id.
        if (recordHistory) intent.putExtra(FeedbackReceiver.EXTRA_POSTED_AT, n.postedAt)
        return PendingIntent.getBroadcast(ctx, requestCode(id, RC_FEEDBACK), intent, PI_FLAGS)
    }

    private fun dismissIntent(id: Int, originalKey: String): PendingIntent {
        val intent = Intent(ctx, PriorityDismissReceiver::class.java)
            .putExtra(PriorityDismissReceiver.EXTRA_ORIGINAL_KEY, originalKey)
        return PendingIntent.getBroadcast(ctx, requestCode(id, RC_DISMISS), intent, PI_FLAGS)
    }

    private fun appIconBitmapOrNull(pkg: String) = try {
        appInfo.icon(pkg)?.toBitmap(ICON_PX, ICON_PX)
    } catch (e: Exception) {
        null
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // Checked in canPost().
    private fun notify(id: Int, notification: Notification) {
        NotificationManagerCompat.from(ctx).notify(id, notification)
    }

    companion object {
        private const val TAG = "SievePriority"
        private const val ICON_PX = 96
        private const val RC_OPEN = 0
        private const val RC_FEEDBACK = 1
        private const val RC_DISMISS = 2
        private const val PI_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        /** Re-posting the same original key updates the copy in place. */
        fun notificationId(originalKey: String): Int = originalKey.hashCode()

        /** Four request codes per copy (0..3), so different copies never overwrite each other's extras. */
        private fun requestCode(id: Int, slot: Int): Int = id * 4 + slot

        fun levelLabelRes(level: Level): Int = when (level) {
            Level.CRITICAL -> R.string.level_critical
            Level.HIGH -> R.string.level_high
            Level.NORMAL -> R.string.level_normal
        }
    }
}
