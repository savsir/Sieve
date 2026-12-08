package com.savsir.sieve.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Launches [block] in [viewModelScope]. A failure other than cancellation is logged under [tag] as
 * "[what] failed" with only the exception's class (never its message, which may hold notification
 * text), then passed to [onError], so one failed write never crashes the screen.
 */
internal fun ViewModel.launchLogged(
    tag: String,
    what: String,
    onError: suspend (Exception) -> Unit = {},
    block: suspend CoroutineScope.() -> Unit,
): Job = viewModelScope.launch {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(tag, "$what failed: ${e.javaClass.simpleName}")
        onError(e)
    }
}
