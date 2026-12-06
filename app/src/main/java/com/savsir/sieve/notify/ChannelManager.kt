package com.savsir.sieve.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.data.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Creates the priority and stacked channels. A channel's sound, vibration and DND bypass are
 * fixed once created, so the critical channel is versioned and recreated when DND access was
 * granted after it was first made.
 */
class ChannelManager(context: Context, private val settings: SettingsRepository) {
    private val context = context.applicationContext

    private fun manager(): NotificationManager = context.getSystemService(NotificationManager::class.java)

    suspend fun ensureChannels() {
        suspendLock.withLock {
            val nm = manager()
            val dnd = nm.isNotificationPolicyAccessGranted
            val s = settings.settings.first()
            var version = s.criticalChannelVersion
            // Non-null when the critical channel was (re)created here and must be persisted.
            var createdWithDnd: Boolean? = null

            // Channel changes happen under channelLock so channelIdFor never sees a half-done
            // migration; the new id exists before the settings write below.
            synchronized(channelLock) {
                val existing = nm.getNotificationChannel(ChannelSpecs.criticalId(version))
                if (ChannelSpecs.shouldRecreateCritical(dnd, existing?.canBypassDnd(), s.criticalChannelCreatedWithDnd)) {
                    nm.deleteNotificationChannel(ChannelSpecs.criticalId(version))
                    version += 1
                    create(nm, ChannelSpecs.forLevel(Level.CRITICAL, version, dnd))
                    createdWithDnd = dnd
                } else if (existing == null) {
                    create(nm, ChannelSpecs.forLevel(Level.CRITICAL, version, dnd))
                    createdWithDnd = dnd
                }
                val currentId = ChannelSpecs.criticalId(version)
                nm.notificationChannels
                    .filter { it.id.startsWith(ChannelSpecs.CRITICAL_PREFIX) && it.id != currentId }
                    .forEach { nm.deleteNotificationChannel(it.id) }
                Level.entries
                    .filter { it != Level.CRITICAL }
                    .forEach { create(nm, ChannelSpecs.forLevel(it, version, dnd)) }
                create(nm, ChannelSpecs.STACKED)
                create(nm, ChannelSpecs.DIGEST)
            }

            val created = createdWithDnd
            if (created != null) {
                val v = version
                settings.update { it.copy(criticalChannelVersion = v, criticalChannelCreatedWithDnd = created) }
            }
        }
    }

    /**
     * Non-suspend lookup for posting paths: returns the channel id to post [level] on, creating the
     * channel if missing. For CRITICAL any existing critical channel is preferred over creating the
     * requested version. When a critical channel is created here, [onCriticalCreated] gets whether
     * DND access was granted, so the caller can persist `criticalChannelCreatedWithDnd`.
     */
    fun channelIdFor(
        level: Level,
        criticalVersion: Int,
        onCriticalCreated: (dndGranted: Boolean) -> Unit = {},
    ): String {
        val nm = manager()
        if (level != Level.CRITICAL) {
            val spec = ChannelSpecs.forLevel(level, criticalVersion, false)
            synchronized(channelLock) {
                if (nm.getNotificationChannel(spec.id) == null) create(nm, spec)
            }
            return spec.id
        }
        val wanted = ChannelSpecs.criticalId(criticalVersion)
        var dnd = false
        synchronized(channelLock) {
            val critical = nm.notificationChannels.filter { it.id.startsWith(ChannelSpecs.CRITICAL_PREFIX) }
            critical.firstOrNull { it.id == wanted }?.let { return it.id }
            critical.firstOrNull()?.let { return it.id }
            dnd = nm.isNotificationPolicyAccessGranted
            create(nm, ChannelSpecs.forLevel(Level.CRITICAL, criticalVersion, dnd))
        }
        onCriticalCreated(dnd)
        return wanted
    }

    private fun create(nm: NotificationManager, spec: ChannelSpec) = createChannel(context, nm, spec)
}

/** Serializes [ChannelManager.ensureChannels] callers across instances. */
private val suspendLock = Mutex()

/** Guards channel create/delete in ChannelManager, [ensureStackedChannel], and [ensureDigestChannel]. */
private val channelLock = Any()

/** Returns the stacked channel id, creating the channel if it is missing. Needs no settings. */
fun ensureStackedChannel(context: Context): String = ensureChannel(context, ChannelSpecs.STACKED)

/** Returns the digest channel id, creating the channel if it is missing. Needs no settings. */
fun ensureDigestChannel(context: Context): String = ensureChannel(context, ChannelSpecs.DIGEST)

private fun ensureChannel(context: Context, spec: ChannelSpec): String {
    val ctx = context.applicationContext
    val nm = ctx.getSystemService(NotificationManager::class.java)
    synchronized(channelLock) {
        if (nm.getNotificationChannel(spec.id) == null) createChannel(ctx, nm, spec)
    }
    return spec.id
}

/** Returns true if [channelId] exists and is disabled by the user or its channel group. */
fun isChannelBlocked(context: Context, channelId: String): Boolean {
    val nm = context.applicationContext.getSystemService(NotificationManager::class.java) ?: return false
    val ch = nm.getNotificationChannel(channelId) ?: return false
    if (ch.importance == NotificationManager.IMPORTANCE_NONE) return true
    if (Build.VERSION.SDK_INT >= 28 && ch.group != null) {
        return nm.getNotificationChannelGroup(ch.group)?.isBlocked == true
    }
    return false
}

/** Returns true if any priority notification channel (Critical, High, or Normal) is currently blocked. */
fun isAnyPriorityChannelBlocked(context: Context, criticalVersion: Int): Boolean {
    val ctx = context.applicationContext
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
    val wantedCritical = ChannelSpecs.criticalId(criticalVersion)
    val criticalId = nm.notificationChannels
        .let { list ->
            list.firstOrNull { it.id == wantedCritical }
                ?: list.firstOrNull { it.id.startsWith(ChannelSpecs.CRITICAL_PREFIX) }
        }?.id ?: wantedCritical
    return isChannelBlocked(ctx, criticalId) ||
        isChannelBlocked(ctx, ChannelSpecs.HIGH_ID) ||
        isChannelBlocked(ctx, ChannelSpecs.NORMAL_ID)
}

private fun createChannel(context: Context, nm: NotificationManager, spec: ChannelSpec) {
    val (nameRes, descRes) = when (spec.id) {
        ChannelSpecs.HIGH_ID -> R.string.channel_high_name to R.string.channel_high_desc
        ChannelSpecs.NORMAL_ID -> R.string.channel_normal_name to R.string.channel_normal_desc
        ChannelSpecs.STACKED_ID -> R.string.channel_stacked_name to R.string.channel_stacked_desc
        ChannelSpecs.DIGEST_ID -> R.string.channel_digest_name to R.string.channel_digest_desc
        else -> R.string.channel_critical_name to R.string.channel_critical_desc
    }
    val channel = NotificationChannel(spec.id, context.getString(nameRes), spec.importance).apply {
        description = context.getString(descRes)
        setBypassDnd(spec.bypassDnd)
        if (spec.alarmSound) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), attrs)
        }
        // Priority content may be an OTP: hide it on the lock screen by default.
        if (spec.id != ChannelSpecs.STACKED_ID) lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        spec.vibration?.let {
            enableVibration(true)
            vibrationPattern = it
        }
        if (spec.id == ChannelSpecs.STACKED_ID) setShowBadge(false)
    }
    // Creating an existing id only refreshes its name and description.
    nm.createNotificationChannel(channel)
}
