package com.example.sharedexpenses

import com.example.sharedexpenses.data.local.OutboxEntity
import com.example.sharedexpenses.data.network.NetworkMonitor
import com.example.sharedexpenses.data.remote.RemoteApi
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Test double for the server.
 * Behaves like a real network call: it takes time, and it fails when the device is offline.
 * Put an exception in [errors] to make the request with that id throw it instead (e.g. a bug, or cancellation).
 */
class FakeRemoteApi(
    private val network: NetworkMonitor,
    private val latencyMs: Long = 2_500,
) : RemoteApi {
    /** Ids the "server" has accepted - makes sending the same request twice harmless. */
    val received = mutableSetOf<Long>()

    /** Request id -> exception that send() throws for it. */
    val errors = mutableMapOf<Long, Exception>()

    override suspend fun send(request: OutboxEntity) {
        delay(latencyMs)
        if (!network.isOnline()) throw IOException("Network unavailable")
        errors[request.id]?.let { throw it }
        received += request.id
    }
}
