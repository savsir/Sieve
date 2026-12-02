package com.savsir.sieve.service

import android.app.Notification
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.core.presets.FinancePresets

object SnapshotExtractor {
    /** Well-known SMS apps, used in addition to the system default SMS package. */
    val KNOWN_SMS_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
    )

    fun isSmsPackage(pkg: String, defaultSmsPackage: String?): Boolean =
        pkg == defaultSmsPackage || pkg in KNOWN_SMS_PACKAGES

    /** Pure part: no Android APIs, unit-tested on the JVM. */
    fun fromExtras(
        key: String,
        pkg: String,
        appLabel: String,
        postedAt: Long,
        title: CharSequence?,
        text: CharSequence?,
        bigText: CharSequence?,
        lastMessageSender: CharSequence?,
        lastMessageText: CharSequence?,
        isSms: Boolean,
        apiLevel: Int,
    ): NotificationSnapshot {
        val titleStr = title?.toString().orEmpty()
        val textStr = (bigText.nonBlank() ?: lastMessageText.nonBlank() ?: text.nonBlank() ?: "")
        val sender = lastMessageSender.nonBlank()
        // Android 15+ hides sensitive content (e.g. OTPs) from untrusted listeners: title stays,
        // text is blanked.
        val isRedacted = apiLevel >= 35 &&
            titleStr.isNotBlank() &&
            textStr.isBlank() &&
            (pkg in FinancePresets.BANK_PACKAGES || isSms)
        return NotificationSnapshot(
            key = key,
            packageName = pkg,
            appLabel = appLabel,
            title = titleStr,
            text = textStr,
            sender = sender,
            postedAt = postedAt,
            isSms = isSms,
            isRedacted = isRedacted,
        )
    }

    /** Thin Android adapter over [fromExtras]; not unit-tested. */
    fun fromSbn(sbn: StatusBarNotification, appLabel: String, defaultSmsPackage: String?): NotificationSnapshot {
        val notification = sbn.notification
        val extras = notification.extras
        val lastMessage = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)
            ?.messages
            ?.lastOrNull()
        return fromExtras(
            key = sbn.key,
            pkg = sbn.packageName,
            appLabel = appLabel,
            postedAt = sbn.postTime,
            title = extras?.getCharSequence(Notification.EXTRA_TITLE),
            text = extras?.getCharSequence(Notification.EXTRA_TEXT),
            bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT),
            lastMessageSender = lastMessage?.person?.name,
            lastMessageText = lastMessage?.text,
            isSms = isSmsPackage(sbn.packageName, defaultSmsPackage),
            apiLevel = Build.VERSION.SDK_INT,
        )
    }

    private fun CharSequence?.nonBlank(): String? = this?.toString()?.takeIf { it.isNotBlank() }
}
