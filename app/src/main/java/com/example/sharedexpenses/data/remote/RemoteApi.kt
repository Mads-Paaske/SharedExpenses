package com.example.sharedexpenses.data.remote

import com.example.sharedexpenses.data.local.OutboxEntity
import java.io.IOException

/** The server the outbox sends to. The app uses [FirestoreRemoteApi]; tests use a fake. */
interface RemoteApi {
    /** @throws IOException when the request could not reach the server - the outbox retries it later. */
    suspend fun send(request: OutboxEntity)
}
