package com.example.sharedexpenses

import android.content.Context
import com.example.sharedexpenses.data.files.ReceiptStorage
import com.example.sharedexpenses.data.local.AppDatabase
import com.example.sharedexpenses.data.network.AndroidNetworkMonitor
import com.example.sharedexpenses.data.prefs.PreferencesStore
import com.example.sharedexpenses.data.remote.FirestoreRemoteApi
import com.example.sharedexpenses.data.remote.FirestoreSync
import com.example.sharedexpenses.data.remote.RemoteMerger
import com.example.sharedexpenses.data.repository.GroupRepository
import com.example.sharedexpenses.data.repository.SyncRepository
import com.example.sharedexpenses.data.repository.UserRepository
import com.example.sharedexpenses.data.sync.Notifier
import com.example.sharedexpenses.data.sync.SyncEngine
import com.example.sharedexpenses.data.sync.SyncScheduler
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Creates every object once and hands them out (manual dependency injection, no library).
 * Lives as long as the app process.
 */
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob())

    private val database = AppDatabase.create(context)
    private val network = AndroidNetworkMonitor(context)
    private val firestore = FirebaseFirestore.getInstance().apply {
        // Room is already the offline copy, so Firestore only needs a cache in memory.
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
    private val api = FirestoreRemoteApi(firestore, network, database.groupDao(), database.expenseDao(), database.userDao())
    private val firestoreSync = FirestoreSync(
        firestore, RemoteMerger(database.groupDao(), database.expenseDao(), database.userDao(), database.outboxDao()),
    )
    private val scheduler = SyncScheduler(context)
    private val prefs = PreferencesStore(context)

    val notifier = Notifier(context, prefs)
    val receiptStorage = ReceiptStorage(context)

    val syncRepository = SyncRepository(database.outboxDao(), scheduler, network)
    val userRepository = UserRepository(
        FirebaseAuth.getInstance(), firestoreSync, database.userDao(), database.activityDao(), prefs, syncRepository,
        clearLocalData = { withContext(Dispatchers.IO) { database.clearAllTables() } },
    )
    val groupRepository = GroupRepository(
        database.groupDao(), database.expenseDao(), database.userDao(), database.activityDao(), syncRepository,
    )
    val syncEngine = SyncEngine(database.outboxDao(), database.expenseDao(), database.activityDao(), api, notifier)

    init {
        notifier.createChannels()
        // While someone is logged in, keep Room up to date with what the other group members change.
        appScope.launch {
            userRepository.currentUserId.collectLatest { uid -> if (uid != null) firestoreSync.follow(uid) }
        }
        // When the connection comes back, send queued requests right away instead of waiting for the backoff.
        appScope.launch {
            network.online.drop(1).filter { it }.collect { scheduler.syncNow() }
        }
        scheduler.syncNow()
    }
}
