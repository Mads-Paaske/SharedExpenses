package com.example.sharedexpenses.data.remote

import android.util.Log
import com.example.sharedexpenses.data.local.UserEntity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Listens to Firestore while a user is logged in and hands every change to [RemoteMerger],
 * which writes it into Room. This is how one member's phone sees what the others added.
 */
class FirestoreSync(
    private val firestore: FirebaseFirestore,
    private val merger: RemoteMerger,
) {
    /** Runs until the coroutine is cancelled (log out). */
    suspend fun follow(userId: String): Unit = coroutineScope {
        // All users, so they can be added to groups and shown by name.
        launch {
            firestore.collection(FirestoreRemoteApi.USERS).listen().collect { docs ->
                merger.saveUsers(docs.map { it.toUser() })
            }
        }
        firestore.collection(FirestoreRemoteApi.GROUPS)
            .whereArrayContains("memberIds", userId)
            .listen()
            .collectLatest { docs ->
                merger.saveGroups(userId, docs.map { it.toGroup() })
                // One listener per group. collectLatest restarts them when the list of groups changes.
                coroutineScope {
                    for (group in docs) {
                        launch {
                            group.reference.collection(FirestoreRemoteApi.EXPENSES).listen().collect { expenses ->
                                merger.saveExpenses(group.id, expenses.map { it.toExpense() })
                            }
                        }
                    }
                }
            }
    }

    /** Used right after log in, so the profile is there before the first screen needs it. */
    suspend fun fetchUser(userId: String): UserEntity? = try {
        firestore.collection(FirestoreRemoteApi.USERS).document(userId).get().await()
            .takeIf { it.exists() }?.toUser()
    } catch (e: Exception) {
        Log.w(TAG, "Could not load profile", e)
        null
    }

    /**
     * Firestore snapshot listener as a Flow. Snapshots that only come from Firestore's cache are skipped:
     * an empty cache would otherwise look like "everything was deleted" when the app starts offline.
     */
    private fun Query.listen(): Flow<List<DocumentSnapshot>> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Listener stopped", error)
                close()
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.metadata.isFromCache) trySend(snapshot.documents)
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toUser() = UserEntity(
        id = id,
        name = getString("name").orEmpty(),
        email = getString("email").orEmpty(),
        phone = getString("phone").orEmpty(),
    )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toGroup() = RemoteGroup(
        id = id,
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        createdAt = getLong("createdAt") ?: 0L,
        memberIds = get("memberIds") as? List<String> ?: emptyList(),
    )

    private fun DocumentSnapshot.toExpense() = RemoteExpense(
        id = id,
        title = getString("title").orEmpty(),
        amountOre = getLong("amountOre") ?: 0L,
        payerId = getString("payerId").orEmpty(),
        createdAt = getLong("createdAt") ?: 0L,
        isPayment = getBoolean("isPayment") ?: false,
        shares = (get("shares") as? Map<*, *>).orEmpty()
            .mapNotNull { (user, share) -> (user as? String)?.let { u -> (share as? Number)?.let { u to it.toLong() } } }
            .toMap(),
    )

    private companion object {
        const val TAG = "FirestoreSync"
    }
}
