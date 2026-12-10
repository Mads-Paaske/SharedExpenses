package com.example.sharedexpenses.data.sync

import com.example.sharedexpenses.data.local.ActivityDao
import com.example.sharedexpenses.data.local.ActivityEntity
import com.example.sharedexpenses.data.local.ActivityKind
import com.example.sharedexpenses.data.local.ExpenseDao
import com.example.sharedexpenses.data.local.OutboxDao
import com.example.sharedexpenses.data.local.OutboxEntity
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.data.local.updatesExpenseStatus
import com.example.sharedexpenses.data.remote.RemoteApi
import kotlinx.coroutines.CancellationException

interface SyncListener {
    /** Every request the server accepted - used for group activity notifications (F12, F13). */
    suspend fun onRequestSynced(request: OutboxEntity)

    /** A request that failed earlier finally went through (NF05). */
    suspend fun onPreviouslyFailedRequestSynced(request: OutboxEntity)
}

/**
 * Sends everything in the outbox to the server.
 * No Android classes here, so it can be unit tested with fake DAOs and a fake network.
 */
class SyncEngine(
    private val outboxDao: OutboxDao,
    private val expenseDao: ExpenseDao,
    private val activityDao: ActivityDao,
    private val api: RemoteApi,
    private val listener: SyncListener,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** @return true when the outbox is empty afterwards, false if something must be retried later. */
    suspend fun syncPending(): Boolean {
        var allSent = true
        for (request in outboxDao.unsent()) {
            try {
                api.send(request)
                onSuccess(request)
            } catch (e: CancellationException) {
                // WorkManager stopped the job: leave the request as it is, it is sent next time.
                throw e
            } catch (e: Exception) {
                // IOException = offline / no answer. Anything else is unexpected, but must not leave the
                // request PENDING forever or stop the rest of the outbox from being sent.
                // println, not android.util.Log: this class has no Android dependencies (unit tests). Shows in Logcat.
                println("SyncEngine: ${request.type} \"${request.label}\" failed: ${e.javaClass.simpleName}: ${e.message}")
                allSent = false
                outboxDao.update(request.copy(status = SyncStatus.FAILED, attempts = request.attempts + 1))
                if (request.type.updatesExpenseStatus) expenseDao.setStatus(request.refId, SyncStatus.FAILED)
            }
        }
        return allSent
    }

    private suspend fun onSuccess(request: OutboxEntity) {
        outboxDao.update(request.copy(status = SyncStatus.SYNCED))
        if (request.type.updatesExpenseStatus) expenseDao.setStatus(request.refId, SyncStatus.SYNCED)
        listener.onRequestSynced(request)
        if (request.attempts > 0) {
            activityDao.insert(
                ActivityEntity(
                    kind = ActivityKind.SYNC_COMPLETE, groupId = null, groupName = "",
                    actorName = "", title = request.label, amountOre = request.amountOre, createdAt = clock(),
                )
            )
            listener.onPreviouslyFailedRequestSynced(request)
        }
    }
}
