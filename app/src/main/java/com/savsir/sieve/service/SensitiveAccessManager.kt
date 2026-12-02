package com.savsir.sieve.service

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import com.savsir.sieve.data.settings.SettingsRepository
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_RUNNING, NO_PERMISSION, READY }

data class SensitiveAccessStatus(
    /** False below Android 15, where nothing is hidden from listeners. */
    val needed: Boolean,
    val granted: Boolean,
    val shizuku: ShizukuState,
)

enum class GrantResult { GRANTED, ALREADY_GRANTED, NOT_NEEDED, SHIZUKU_NOT_RUNNING, PERMISSION_REQUESTED, FAILED }

/**
 * Android 15+ hides sensitive content (OTPs) from listeners without RECEIVE_SENSITIVE_NOTIFICATIONS.
 * The matching app op can be set from a shell; when Shizuku is running we run that shell command
 * ourselves, automatically if the user turned it on.
 */
class SensitiveAccessManager(
    context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val app = context.applicationContext
    private val grantLock = Mutex()

    private val _status = MutableStateFlow(SensitiveAccessStatus(needed = NEEDED, granted = false, shizuku = ShizukuState.NOT_RUNNING))
    val status: StateFlow<SensitiveAccessStatus> = _status.asStateFlow()

    private val binderReceived = Shizuku.OnBinderReceivedListener {
        refresh()
        scope.launch { autoGrantIfEnabled() }
    }
    private val binderDead = Shizuku.OnBinderDeadListener { refresh() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { code, result ->
        refresh()
        if (code == PERMISSION_REQUEST_CODE && result == PackageManager.PERMISSION_GRANTED) {
            scope.launch { autoGrantIfEnabled() }
        }
    }

    /** Call once per process. The sticky listener fires now if Shizuku is already up, later otherwise. */
    fun start() {
        if (!NEEDED) {
            refresh()
            return
        }
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        refresh()
    }

    fun refresh() {
        _status.value = SensitiveAccessStatus(needed = NEEDED, granted = isGranted(), shizuku = shizukuState())
    }

    suspend fun autoGrantIfEnabled() {
        if (!NEEDED) return
        val enabled = try {
            settings.settings.first().shizukuAutoGrant
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        if (enabled && shizukuState() == ShizukuState.READY) grant()
    }

    /** Grants the op via Shizuku, asking for Shizuku permission first if needed (the result arrives later). */
    suspend fun grant(): GrantResult = grantLock.withLock {
        try {
            if (!NEEDED) return GrantResult.NOT_NEEDED
            if (isGranted()) return GrantResult.ALREADY_GRANTED
            when (shizukuState()) {
                ShizukuState.NOT_RUNNING -> return GrantResult.SHIZUKU_NOT_RUNNING
                ShizukuState.NO_PERMISSION -> {
                    return if (requestShizukuPermission()) GrantResult.PERMISSION_REQUESTED else GrantResult.FAILED
                }
                ShizukuState.READY -> Unit
            }
            val exit = withContext(Dispatchers.IO) {
                runShell("appops set ${app.packageName} $OP_NAME allow")
            }
            if (exit != 0 || !isGranted()) {
                Log.w(TAG, "Granting via Shizuku failed (exit $exit)")
                return GrantResult.FAILED
            }
            rebindListener()
            GrantResult.GRANTED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Granting via Shizuku failed", e)
            GrantResult.FAILED
        } finally {
            refresh()
        }
    }

    private fun requestShizukuPermission(): Boolean = try {
        // Denied with "don't ask again": Shizuku won't show its dialog, the user must allow us in Shizuku.
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            false
        } else {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            true
        }
    } catch (e: Exception) {
        Log.w(TAG, "Requesting Shizuku permission failed: ${e.javaClass.simpleName}")
        false
    }

    private fun shizukuState(): ShizukuState = try {
        when {
            !Shizuku.pingBinder() || Shizuku.isPreV11() -> ShizukuState.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
            else -> ShizukuState.NO_PERMISSION
        }
    } catch (e: Exception) {
        ShizukuState.NOT_RUNNING
    }

    private fun isGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return true
        return try {
            val appOps = app.getSystemService(AppOpsManager::class.java)
            appOps.unsafeCheckOpNoThrow(OPSTR, Process.myUid(), app.packageName) == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            // Unknown op on this build: we cannot tell, treat it as not granted.
            false
        }
    }

    /** Shizuku.newProcess went private in API 13 but still works; it runs as shell (or root). */
    private fun runShell(command: String): Int {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        ).apply { isAccessible = true }
        val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as java.lang.Process
        return try {
            process.outputStream.close()
            waitForExit(process) ?: run {
                Log.w(TAG, "Shell command timed out")
                -1
            }
        } finally {
            process.destroy()
        }
    }

    /**
     * Process.waitFor(timeout) can't be used: it polls exitValue() and expects IllegalThreadStateException,
     * but over Binder that arrives as a plain IllegalArgumentException and escapes the loop.
     */
    private fun waitForExit(process: java.lang.Process): Int? {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SHELL_TIMEOUT_SECONDS)
        while (true) {
            try {
                return process.exitValue()
            } catch (e: IllegalArgumentException) {
                // Still running (IllegalThreadStateException is a subclass, in case it comes through as is).
            }
            if (System.nanoTime() >= deadline) return null
            Thread.sleep(SHELL_POLL_MS)
        }
    }

    /**
     * The system may decide a listener's trust when it binds; disabling and re-enabling the component
     * makes it unbind and bind again so the new op takes effect without a reboot.
     */
    private fun rebindListener() {
        try {
            val pm = app.packageManager
            val component = ComponentName(app, SieveListenerService::class.java)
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
            Log.w(TAG, "Rebinding listener failed: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "SieveSensitive"
        const val OP_NAME = "RECEIVE_SENSITIVE_NOTIFICATIONS"
        const val OPSTR = "android:receive_sensitive_notifications"
        const val PERMISSION_REQUEST_CODE = 4211
        const val SHELL_TIMEOUT_SECONDS = 10L
        const val SHELL_POLL_MS = 50L
        val NEEDED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    }
}
