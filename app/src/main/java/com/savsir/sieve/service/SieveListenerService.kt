package com.savsir.sieve.service

import android.app.Notification
import android.content.ComponentName
import android.content.res.Configuration
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.savsir.sieve.SieveApp
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.notify.DigestManager
import com.savsir.sieve.notify.NagScheduler
import com.savsir.sieve.notify.PriorityNotifier
import com.savsir.sieve.notify.StackBook
import com.savsir.sieve.notify.StackManager
import java.util.Objects
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Reads every posted notification and applies the rule engine's decision. */
class SieveListenerService : NotificationListenerService(), DecisionActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var container: AppContainer
    private lateinit var appInfo: AppInfoCache
    private lateinit var priorityNotifier: PriorityNotifier
    private lateinit var stackManager: StackManager
    private lateinit var digestManager: DigestManager
    private lateinit var nagScheduler: NagScheduler
    private lateinit var handler: NotificationHandler

    @Volatile private var defaultSmsPackage: String? = null

    /** Placeholder the system puts in place of hidden content; changes with the system language. */
    @Volatile private var redactedText: String? = null

    override fun onCreate() {
        super.onCreate()
        container = (application as SieveApp).container
        appInfo = AppInfoCache(packageManager)
        priorityNotifier = PriorityNotifier(this, container.settings, appInfo)
        priorityNotifier.start(scope)
        stackManager = StackManager(this, StackBook({ System.currentTimeMillis() }), appInfo)
        digestManager = DigestManager(this, container)
        nagScheduler = NagScheduler(this, container.nag)
        val filter = IncomingFilter(packageName) { System.currentTimeMillis() }
        handler = NotificationHandler(container, this, filter)
        defaultSmsPackage = readDefaultSmsPackage()
        redactedText = SnapshotExtractor.systemRedactedText(this)
        handler.start(scope)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        redactedText = SnapshotExtractor.systemRedactedText(this)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        defaultSmsPackage = readDefaultSmsPackage()
        container.listenerConnection.setConnected(true)
        recordConnectedAt()
        try {
            activeNotifications?.let { stackManager.restoreFromActive(it) }
        } catch (_: SecurityException) {
        } catch (e: Exception) {
            Log.w(TAG, "Stack restore failed: ${e.javaClass.simpleName}")
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        container.listenerConnection.setConnected(false)
        requestRebind(ComponentName(this, SieveListenerService::class.java))
    }

    /** Runs on the container's app scope so the write survives [onDestroy] cancelling [scope]. */
    private fun recordConnectedAt() {
        container.appScope.launch {
            try {
                container.settings.setListenerLastConnectedAt(System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to record connection time: ${e.javaClass.simpleName}")
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        scope.launch {
            try {
                val notification = sbn.notification
                val extras = notification.extras
                val contentHash = Objects.hash(
                    extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                    extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                    extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                )
                val pkg = PackageAliases.effectivePackage(
                    sbn.packageName,
                    notification.channelId,
                    notification.shortcutId,
                    appInfo::isInstalled,
                )
                val meta = IncomingMeta(
                    key = sbn.key,
                    packageName = pkg,
                    isOngoing = sbn.isOngoing,
                    isGroupSummary = isSkippableSummary(notification.flags, notification.group) {
                        hasGroupChildren(sbn)
                    },
                    contentHash = contentHash,
                )
                // The filter runs on meta first; extraction and label lookup happen only if it passes.
                handler.handle(meta, notification.contentIntent) {
                    SnapshotExtractor.fromSbn(sbn, pkg, appInfo.label(pkg), defaultSmsPackage, redactedText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never log notification content; the package name is enough to investigate.
                Log.e(TAG, "Failed to handle notification from ${sbn.packageName}: ${e.javaClass.simpleName}")
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn == null) return
        if (sbn.packageName != packageName) {
            handler.onRemoved(sbn.key)
            if (reason != REASON_LISTENER_CANCEL) {
                container.appScope.launch {
                    try {
                        nagScheduler.cancel(sbn.key)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }
        } else if (reason != REASON_APP_CANCEL) {
            // Our own cancels already updated the book.
            stackManager.onRemoved(sbn.tag, sbn.id)
        }
    }

    // DecisionActions

    override fun cancel(key: String) {
        try {
            cancelNotification(key)
        } catch (e: Exception) {
            Log.w(TAG, "cancelNotification failed: ${e.javaClass.simpleName}")
        }
    }

    override fun prioritize(n: NotificationSnapshot, d: Decision.Prioritize, settings: Settings): Boolean =
        priorityNotifier.show(n, d, settingsOverride = settings)

    override fun stack(n: NotificationSnapshot): Boolean = stackManager.add(n)

    override suspend fun digest(n: NotificationSnapshot, digestTimesMinutes: List<Int>): Boolean =
        digestManager.enqueue(n, digestTimesMinutes)

    override fun scheduleCriticalNag(n: NotificationSnapshot, d: Decision.Prioritize, repeatMinutes: Int) {
        container.appScope.launch {
            try {
                nagScheduler.scheduleInitial(n, d, repeatMinutes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Whether [summary]'s group has another visible notification. Most apps post the children
     * before the summary. If the shade cannot be read, assume children exist, as before.
     */
    private fun hasGroupChildren(summary: StatusBarNotification): Boolean = try {
        activeNotifications?.any {
            it.key != summary.key &&
                it.packageName == summary.packageName &&
                it.groupKey == summary.groupKey &&
                !isGroupSummary(it.notification.flags, it.notification.group)
        } ?: true
    } catch (e: Exception) {
        true
    }

    private fun readDefaultSmsPackage(): String? = try {
        Telephony.Sms.getDefaultSmsPackage(this)
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val TAG = "SieveListener"
    }
}
