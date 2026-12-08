package com.example.sharedexpenses.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

/**
 * NF01 for the Firestore listeners: a listener that fails (e.g. PERMISSION_DENIED because a new group
 * is not on the server yet, or a dropped connection) is started again instead of staying dead
 * until the next log in. No Firebase classes here, so it is unit tested in ListenerRetryTest.
 */
object ListenerRetry {
    private const val FIRST_DELAY_MS = 1_000L
    private const val MAX_DELAY_MS = 60_000L

    /** 1 s, 2 s, 4 s, ... up to 60 s. [failuresInARow] starts at 0. */
    fun delayMs(failuresInARow: Int): Long =
        (FIRST_DELAY_MS shl failuresInARow.coerceIn(0, 6)).coerceAtMost(MAX_DELAY_MS)
}

/**
 * Collects this flow again after an error, waiting [delayMs] first. The wait starts over at the
 * shortest delay once the flow delivers a value again. Cancellation (log out) is never retried.
 * Only errors from upstream are caught (retryWhen), not errors thrown by the collector.
 */
fun <T> Flow<T>.retryWithBackoff(
    delayMs: (failuresInARow: Int) -> Long = ListenerRetry::delayMs,
    onError: (Throwable) -> Unit = {},
): Flow<T> = flow {
    var failuresInARow = 0
    emitAll(
        this@retryWithBackoff
            .onEach { failuresInARow = 0 }
            .retryWhen { cause, _ ->
                if (cause is CancellationException) return@retryWhen false
                onError(cause)
                delay(delayMs(failuresInARow))
                failuresInARow++
                true
            }
    )
}
