package com.example.sharedexpenses

import com.example.sharedexpenses.data.local.ActivityDao
import com.example.sharedexpenses.data.local.ActivityEntity
import com.example.sharedexpenses.data.local.ActivityKind
import com.example.sharedexpenses.data.local.ExpenseDao
import com.example.sharedexpenses.data.local.ExpenseEntity
import com.example.sharedexpenses.data.local.ExpenseShareEntity
import com.example.sharedexpenses.data.local.OutboxDao
import com.example.sharedexpenses.data.local.OutboxEntity
import com.example.sharedexpenses.data.local.RequestType
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.data.network.NetworkMonitor
import com.example.sharedexpenses.data.sync.SyncEngine
import com.example.sharedexpenses.data.sync.SyncListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Reliability QA test (NF01, NF04, NF05):
 * a request made while offline is kept, marked FAILED, retried, and reported when it finally succeeds.
 */
class SyncEngineReliabilityTest {

    private val network = FakeNetwork()
    private val outbox = FakeOutboxDao()
    private val expenses = FakeExpenseDao()
    private val activity = FakeActivityDao()
    private val api = FakeRemoteApi(network, latencyMs = 0)
    private val notified = mutableListOf<OutboxEntity>()
    private lateinit var engine: SyncEngine

    @Before
    fun setUp() {
        engine = SyncEngine(
            outbox, expenses, activity, api,
            object : SyncListener {
                override suspend fun onRequestSynced(request: OutboxEntity) {}
                override suspend fun onPreviouslyFailedRequestSynced(request: OutboxEntity) { notified += request }
            },
        )
        expenses.statuses["e1"] = SyncStatus.PENDING
        outbox.items += OutboxEntity(id = 1, type = RequestType.ADD_EXPENSE, refId = "e1", label = "Groceries", amountOre = 150_00, createdAt = 0)
    }

    @Test
    fun online_requestIsSentFirstTime_noRetryNotification() = runTest {
        assertTrue(engine.syncPending())
        assertEquals(SyncStatus.SYNCED, outbox.items.single().status)
        assertEquals(SyncStatus.SYNCED, expenses.statuses["e1"])
        assertTrue(notified.isEmpty())
    }

    @Test
    fun offline_requestFails_isKeptAndMarkedFailed() = runTest {
        network.online.value = false

        val done = engine.syncPending()

        assertFalse("worker must ask WorkManager to retry", done)
        val request = outbox.items.single()
        assertEquals(SyncStatus.FAILED, request.status)
        assertEquals(1, request.attempts)
        assertEquals(SyncStatus.FAILED, expenses.statuses["e1"])
    }

    @Test
    fun failedRequest_succeedsOnRetry_andUserIsNotified() = runTest {
        network.online.value = false
        engine.syncPending()
        engine.syncPending() // still offline: second failed attempt
        assertEquals(2, outbox.items.single().attempts)

        network.online.value = true
        val done = engine.syncPending()

        assertTrue(done)
        assertEquals(SyncStatus.SYNCED, outbox.items.single().status)
        assertEquals(SyncStatus.SYNCED, expenses.statuses["e1"])
        assertEquals("Groceries", notified.single().label)
        assertEquals(ActivityKind.SYNC_COMPLETE, activity.items.single().kind)
    }

    @Test
    fun editedExpense_followsItsRequestStatus() = runTest {
        // An edit and a payment are expense changes too: they must show pending / failed / saved (NF04).
        outbox.items.clear()
        expenses.statuses["e1"] = SyncStatus.PENDING
        expenses.statuses["p1"] = SyncStatus.PENDING
        outbox.items += OutboxEntity(id = 2, type = RequestType.UPDATE_EXPENSE, refId = "e1", label = "Groceries", amountOre = 200_00, createdAt = 0)
        outbox.items += OutboxEntity(id = 3, type = RequestType.RECORD_PAYMENT, refId = "p1", label = "Sam → Alex", amountOre = 50_00, createdAt = 0)

        network.online.value = false
        engine.syncPending()
        assertEquals(SyncStatus.FAILED, expenses.statuses["e1"])
        assertEquals(SyncStatus.FAILED, expenses.statuses["p1"])

        network.online.value = true
        assertTrue(engine.syncPending())
        assertEquals(SyncStatus.SYNCED, expenses.statuses["e1"])
        assertEquals(SyncStatus.SYNCED, expenses.statuses["p1"])
        assertEquals(listOf("Groceries", "Sam → Alex"), notified.map { it.label })
    }

    @Test
    fun deleteRequest_offline_isRetried_andDoesNotTouchOtherExpenses() = runTest {
        outbox.items.clear()
        expenses.statuses.remove("e1")
        expenses.statuses["e2"] = SyncStatus.SYNCED
        outbox.items += OutboxEntity(id = 4, type = RequestType.DELETE_EXPENSE, refId = "e1", label = "Dinner", amountOre = 300_00, createdAt = 0)

        network.online.value = false
        assertFalse(engine.syncPending())
        assertEquals(SyncStatus.FAILED, outbox.items.single().status)

        network.online.value = true
        assertTrue(engine.syncPending())
        assertEquals(SyncStatus.SYNCED, outbox.items.single().status)
        assertEquals(mapOf("e2" to SyncStatus.SYNCED), expenses.statuses)
    }

    // ---- real network outage (the worker has no network constraint, so it runs while offline) ----

    @Test
    fun networkOff_requestFailsFast_attemptsIsOne() = runTest {
        network.online.value = false

        assertFalse("worker must return Result.retry()", engine.syncPending())

        val request = outbox.items.single()
        assertEquals(SyncStatus.FAILED, request.status)
        assertEquals(1, request.attempts)
        assertEquals(SyncStatus.FAILED, expenses.statuses["e1"])
        assertTrue(notified.isEmpty())
    }

    @Test
    fun networkOffThenOn_nextSyncMarksSynced_andNotifiesExactlyOnce() = runTest {
        network.online.value = false
        engine.syncPending()

        network.online.value = true
        assertTrue(engine.syncPending())
        assertTrue("nothing left to send", engine.syncPending())

        assertEquals(SyncStatus.SYNCED, outbox.items.single().status)
        assertEquals(SyncStatus.SYNCED, expenses.statuses["e1"])
        assertEquals(1, notified.size)
        assertEquals("Groceries", notified.single().label)
    }

    @Test
    fun unexpectedException_marksFailed_andNextRequestIsStillSent() = runTest {
        expenses.statuses["e2"] = SyncStatus.PENDING
        outbox.items += OutboxEntity(id = 2, type = RequestType.ADD_EXPENSE, refId = "e2", label = "Taxi", amountOre = 80_00, createdAt = 0)
        api.errors[1] = IllegalStateException("bug in send()")

        assertFalse(engine.syncPending())

        val failed = outbox.items.single { it.id == 1L }
        assertEquals(SyncStatus.FAILED, failed.status)
        assertEquals(1, failed.attempts)
        assertEquals(SyncStatus.FAILED, expenses.statuses["e1"])
        assertEquals(SyncStatus.SYNCED, outbox.items.single { it.id == 2L }.status)
        assertEquals(SyncStatus.SYNCED, expenses.statuses["e2"])
        assertEquals(setOf(2L), api.received)
    }

    @Test
    fun cancellation_isRethrown_andRequestIsNotMarkedFailed() = runTest {
        api.errors[1] = CancellationException("WorkManager stopped the job")

        val thrown = try { engine.syncPending(); null } catch (e: CancellationException) { e }

        assertEquals("WorkManager stopped the job", thrown?.message)

        val request = outbox.items.single()
        assertEquals(SyncStatus.PENDING, request.status)
        assertEquals(0, request.attempts)
        assertEquals(SyncStatus.PENDING, expenses.statuses["e1"])
    }

    // ---- fakes ----

    /** The real device state: tests switch [online] like airplane mode on / off. */
    private class FakeNetwork : NetworkMonitor {
        override val online = MutableStateFlow(true)
    }

    private class FakeOutboxDao : OutboxDao {
        val items = mutableListOf<OutboxEntity>()
        override suspend fun unsent() = items.filter { it.status != SyncStatus.SYNCED }
        override fun observeAll(): Flow<List<OutboxEntity>> = flowOf(items)
        override fun observe(id: Long): Flow<OutboxEntity?> = flowOf(items.firstOrNull { it.id == id })
        override suspend fun insert(item: OutboxEntity): Long { items += item; return item.id }
        override suspend fun update(item: OutboxEntity) { items.replaceAll { if (it.id == item.id) item else it } }
        override suspend fun hasUnsent(refId: String) = items.any { it.refId == refId && it.status != SyncStatus.SYNCED }
    }

    private class FakeExpenseDao : ExpenseDao {
        val statuses = mutableMapOf<String, SyncStatus>()
        override suspend fun setStatus(id: String, status: SyncStatus) { statuses[id] = status }
        override fun observeForGroup(groupId: String): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observeAll(): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observe(id: String): Flow<ExpenseEntity?> = flowOf(null)
        override fun observeShares(expenseId: String): Flow<List<ExpenseShareEntity>> = flowOf(emptyList())
        override fun observeAllShares(): Flow<List<ExpenseShareEntity>> = flowOf(emptyList())
        override suspend fun insertShares(shares: List<ExpenseShareEntity>) {}
        override suspend fun upsert(expense: ExpenseEntity) {}
        override suspend fun get(id: String): ExpenseEntity? = null
        override suspend fun deleteShares(expenseId: String) {}
        override suspend fun deleteExpense(id: String) { statuses.remove(id) }
        override suspend fun getForGroup(groupId: String): List<ExpenseEntity> = emptyList()
        override suspend fun getShares(expenseId: String): List<ExpenseShareEntity> = emptyList()
    }

    private class FakeActivityDao : ActivityDao {
        val items = mutableListOf<ActivityEntity>()
        override fun observeAll(): Flow<List<ActivityEntity>> = flowOf(items)
        override suspend fun insert(activity: ActivityEntity) { items += activity }
    }
}
