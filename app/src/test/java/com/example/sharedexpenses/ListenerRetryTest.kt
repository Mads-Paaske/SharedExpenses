package com.example.sharedexpenses

import com.example.sharedexpenses.data.remote.ListenerRetry
import com.example.sharedexpenses.data.remote.retryWithBackoff
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * NF01 for the Firestore listeners (FirestoreSync): a listener that fails must listen again,
 * not stay dead until the next log in. Uses virtual time, so the delays take no real time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ListenerRetryTest {

    @Test
    fun delays_double_and_stop_at_one_minute() {
        assertEquals(1_000L, ListenerRetry.delayMs(0))
        assertEquals(2_000L, ListenerRetry.delayMs(1))
        assertEquals(4_000L, ListenerRetry.delayMs(2))
        assertEquals(60_000L, ListenerRetry.delayMs(6))
        assertEquals(60_000L, ListenerRetry.delayMs(100))
    }

    @Test
    fun deniedListener_listensAgain_andDeliversData() = runTest {
        // Like a new group: the expense listener is refused twice, then the server has the group.
        var attempts = 0
        val listener = flow {
            attempts++
            if (attempts <= 2) throw IOException("PERMISSION_DENIED")
            emit(listOf("Dinner"))
        }

        val received = listener.retryWithBackoff().toList()

        assertEquals(listOf(listOf("Dinner")), received)
        assertEquals(3, attempts)
        assertEquals(1_000L + 2_000L, currentTime)
    }

    @Test
    fun waitStartsOver_afterTheListenerDeliveredData() = runTest {
        // fail -> wait 1 s -> data, then fail -> wait 1 s again (not 2 s) -> data.
        var attempts = 0
        val listener = flow {
            attempts++
            when (attempts) {
                1 -> throw IOException("offline")
                2 -> { emit("a"); throw IOException("connection dropped") }
                else -> emit("b")
            }
        }

        val received = listener.retryWithBackoff().toList()

        assertEquals(listOf("a", "b"), received)
        assertEquals(1_000L + 1_000L, currentTime)
    }

    @Test
    fun everyFailure_isReported() = runTest {
        val errors = mutableListOf<Throwable>()
        var attempts = 0
        val listener = flow {
            attempts++
            if (attempts == 1) throw IOException("PERMISSION_DENIED")
            emit(Unit)
        }

        listener.retryWithBackoff(onError = { errors += it }).toList()

        assertEquals(1, errors.size)
        assertTrue(errors.single() is IOException)
    }
}
