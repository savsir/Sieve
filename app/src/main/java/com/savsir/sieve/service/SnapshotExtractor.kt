package com.savsir.sieve.service

import android.app.LocaleManager
import android.app.Notification
import android.content.Context
import android.content.res.Configuration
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

    /** Known values of the system's placeholder, in case [systemRedactedText] cannot be read. */
    val KNOWN_REDACTED_TEXTS: Set<String> = setOf(
        "Sensitive notification content hidden",
        "Hassas bildirim içerikleri gizlendi",
    )

    /**
     * The text Android 15+ puts in place of hidden content, in the system language (the system writes
     * it, so this app's own language setting does not apply). Null if this build does not have it.
     */
    fun systemRedactedText(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
        return try {
            val config = Configuration(context.resources.configuration)
            config.setLocales(context.getSystemService(LocaleManager::class.java).systemLocales)
            val res = context.createConfigurationContext(config).resources
            val id = res.getIdentifier("redacted_notification_message", "string", "android")
            if (id == 0) null else res.getString(id).takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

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
        redactedText: String? = null,
    ): NotificationSnapshot {
        val titleStr = title?.toString().orEmpty()
        val textStr = (bigText.nonBlank() ?: lastMessageText.nonBlank() ?: text.nonBlank() ?: "")
        val sender = lastMessageSender.nonBlank()
        // Android 15+ hides sensitive content (e.g. OTPs) from untrusted listeners: the title becomes
        // the app name and the text a fixed placeholder. A blank text from a bank or SMS app is also
        // treated as hidden, in case a vendor build blanks it instead.
        val isPlaceholder = textStr == redactedText || textStr in KNOWN_REDACTED_TEXTS
        val isBlanked = titleStr.isNotBlank() &&
            textStr.isBlank() &&
            (pkg in FinancePresets.BANK_PACKAGES || isSms)
        val isRedacted = apiLevel >= 35 && (isPlaceholder || isBlanked)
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
    /** [pkg] is the attributed package (see [PackageAliases]), which may differ from the poster's. */
    fun fromSbn(
        sbn: StatusBarNotification,
        pkg: String,
        appLabel: String,
        defaultSmsPackage: String?,
        redactedText: String?,
    ): NotificationSnapshot {
        val notification = sbn.notification
        val extras = notification.extras
        val lastMessage = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)
            ?.messages
            ?.lastOrNull()
        return fromExtras(
            key = sbn.key,
            pkg = pkg,
            appLabel = appLabel,
            postedAt = sbn.postTime,
            title = extras?.getCharSequence(Notification.EXTRA_TITLE),
            text = extras?.getCharSequence(Notification.EXTRA_TEXT),
            bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT),
            lastMessageSender = lastMessage?.person?.name,
            lastMessageText = lastMessage?.text,
            isSms = isSmsPackage(pkg, defaultSmsPackage),
            apiLevel = Build.VERSION.SDK_INT,
            redactedText = redactedText,
        )
    }

    private fun CharSequence?.nonBlank(): String? = this?.toString()?.takeIf { it.isNotBlank() }
}
