package com.savsir.sieve.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Whether the system has the listener service bound right now. Kept in memory only: the service
 * runs in this process, so a killed process correctly starts over as disconnected.
 */
class ListenerConnection(
    private val accessGranted: () -> Boolean,
    private val rebindService: () -> Unit,
    private val bindGraceMs: Long = 3_000,
    private val settleMs: Long = 1_000,
) {
    constructor(context: Context) : this(
        accessGranted = {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        },
        rebindService = { toggleListenerComponent(context) },
    )

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    /** [connected], but holds back the first value briefly so a cold start does not flash a warning. */
    val settledConnected: Flow<Boolean> = flow {
        awaitConnected(settleMs)
        emitAll(_connected)
    }

    fun setConnected(value: Boolean) {
        _connected.value = value
    }

    /**
     * Asks the system to bind the service if it has not done so by itself shortly after the app
     * came to the foreground. OEM task managers (e.g. Honor iAware) can refuse the bind after an
     * update or a kill, and the system does not retry on its own.
     */
    suspend fun ensureConnected() {
        if (!accessGranted() || awaitConnected(bindGraceMs)) return
        rebind()
    }

    fun rebind() = rebindService()

    private suspend fun awaitConnected(timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) { _connected.first { it } } ?: false
}

/**
 * Disabling and re-enabling the component makes the system evaluate and bind the listener again.
 * NotificationListenerService.requestRebind is not enough: it only undoes an earlier requestUnbind.
 * The system may take several seconds to act on the change.
 */
private fun toggleListenerComponent(context: Context) {
    try {
        val pm = context.packageManager
        val component = ComponentName(context, SieveListenerService::class.java)
        pm.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        pm.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
    } catch (e: Exception) {
        Log.w("SieveConnection", "Rebinding listener failed: ${e.javaClass.simpleName}")
    }
}
