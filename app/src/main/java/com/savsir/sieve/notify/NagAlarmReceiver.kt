package com.savsir.sieve.notify

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.savsir.sieve.SieveApp
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import com.savsir.sieve.service.AppInfoCache
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Re-alerts an unacknowledged critical notification when its nag alarm fires. */
class NagAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(NagScheduler.EXTRA_ORIGINAL_KEY) ?: return
        val container = (context.applicationContext as SieveApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                val entity = container.nag.getByKey(key) ?: return@launch
                val nm = context.getSystemService(NotificationManager::class.java)
                val stillActive = nm?.activeNotifications?.any {
                    it.id == PriorityNotifier.notificationId(key) && it.tag == null
                } == true
                if (!stillActive) {
                    container.nag.deleteByKey(key)
                    return@launch
                }

                val settings = container.settings.settings.first()
                val repeatMinutes = settings.criticalRepeatMinutes
                if (repeatMinutes <= 0) {
                    container.nag.deleteByKey(key)
                    return@launch
                }

                val snap = NotificationSnapshot(
                    key = entity.originalKey,
                    packageName = entity.packageName,
                    appLabel = entity.appLabel,
                    title = entity.title,
                    text = entity.text,
                    sender = null,
                    postedAt = entity.postedAt,
                    isSms = false,
                    isRedacted = false,
                )
                val decision = Decision.Prioritize(
                    level = Level.CRITICAL,
                    matchedRuleIds = emptyList(),
                    reasonRuleName = entity.reasonRuleName,
                    reasonPresetId = entity.reasonPresetId,
                )
                PriorityNotifier(context, container.settings, AppInfoCache(context.packageManager))
                    .reAlert(snap, decision, settingsOverride = settings)

                val nextRemaining = entity.remainingRepeats - 1
                if (nextRemaining > 0) {
                    val nextFireAt = System.currentTimeMillis() + repeatMinutes * 60_000L
                    container.nag.upsert(entity.copy(remainingRepeats = nextRemaining, nextFireAt = nextFireAt))
                    NagScheduler(context, container.nag).arm(key, nextFireAt)
                } else {
                    container.nag.deleteByKey(key)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Nag alarm handling failed: ${e.javaClass.simpleName}")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "SieveNagAlarm"
    }
}
