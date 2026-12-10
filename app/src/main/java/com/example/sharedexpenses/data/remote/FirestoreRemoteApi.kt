package com.example.sharedexpenses.data.remote

import com.example.sharedexpenses.data.local.ExpenseDao
import com.example.sharedexpenses.data.local.GroupDao
import com.example.sharedexpenses.data.local.OutboxEntity
import com.example.sharedexpenses.data.local.RequestType
import com.example.sharedexpenses.data.local.UserDao
import com.example.sharedexpenses.data.network.NetworkMonitor
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.io.IOException

/**
 * Sends outbox requests to Cloud Firestore.
 *
 * Firestore layout:
 *  users/{userId}                         name, email, phone
 *  groups/{groupId}                       name, description, createdAt, memberIds
 *  groups/{groupId}/expenses/{expenseId}  title, amountOre, payerId, createdAt, isPayment, shares {userId: øre}
 *
 * A request only carries the row id, so we send what the row looks like in Room *now*.
 * Sending the same request twice writes the same document twice - harmless (safe to retry).
 */
class FirestoreRemoteApi(
    private val firestore: FirebaseFirestore,
    private val network: NetworkMonitor,
    private val groupDao: GroupDao,
    private val expenseDao: ExpenseDao,
    private val userDao: UserDao,
) : RemoteApi {

    override suspend fun send(request: OutboxEntity) {
        // Fail fast when offline: the worker has no network constraint, so this is how a request becomes FAILED.
        if (!network.isOnline()) throw IOException("Network unavailable")

        val write: Task<Void>? = when (request.type) {
            RequestType.CREATE_GROUP, RequestType.UPDATE_GROUP, RequestType.UPDATE_MEMBERS -> writeGroup(request.refId)
            RequestType.ADD_EXPENSE, RequestType.UPDATE_EXPENSE, RequestType.RECORD_PAYMENT -> writeExpense(request.refId)
            RequestType.DELETE_EXPENSE -> request.groupId?.let { expenses(it).document(request.refId).delete() }
            RequestType.UPDATE_PROFILE -> writeProfile(request.refId)
            // No push to other phones (that needs Cloud Functions) - the reminder lives in the activity feed.
            RequestType.SEND_REMINDER -> null
        }
        // null = nothing to send (e.g. the row was deleted again before it was sent).
        write ?: return

        try {
            // Firestore never fails a write when offline, it waits. We stop waiting so the outbox can mark it FAILED.
            withTimeout(TIMEOUT_MS) { write.await() }
        } catch (e: TimeoutCancellationException) {
            throw IOException("Firestore did not answer", e)
        } catch (e: FirebaseException) {
            throw IOException(e.message, e)
        }
    }

    private suspend fun writeGroup(groupId: String): Task<Void>? {
        val group = groupDao.get(groupId) ?: return null
        return firestore.collection(GROUPS).document(groupId).set(
            mapOf(
                "name" to group.name,
                "description" to group.description,
                "createdAt" to group.createdAt,
                "memberIds" to groupDao.memberIds(groupId),
            )
        )
    }

    private suspend fun writeExpense(expenseId: String): Task<Void>? {
        val expense = expenseDao.get(expenseId) ?: return null
        // The receipt photo stays on the phone that took it (only the expense data is shared).
        return expenses(expense.groupId).document(expenseId).set(
            mapOf(
                "title" to expense.title,
                "amountOre" to expense.amountOre,
                "payerId" to expense.payerId,
                "createdAt" to expense.createdAt,
                "isPayment" to expense.isPayment,
                "shares" to expenseDao.getShares(expenseId).associate { it.userId to it.shareOre },
            )
        )
    }

    private suspend fun writeProfile(userId: String): Task<Void>? {
        val user = userDao.get(userId) ?: return null
        return firestore.collection(USERS).document(userId).set(
            mapOf("name" to user.name, "email" to user.email, "phone" to user.phone),
            SetOptions.merge(),
        )
    }

    private fun expenses(groupId: String) =
        firestore.collection(GROUPS).document(groupId).collection(EXPENSES)

    companion object {
        const val USERS = "users"
        const val GROUPS = "groups"
        const val EXPENSES = "expenses"
        private const val TIMEOUT_MS = 15_000L
    }
}
