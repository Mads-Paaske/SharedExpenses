package com.example.sharedexpenses

import com.example.sharedexpenses.data.local.ExpenseDao
import com.example.sharedexpenses.data.local.ExpenseEntity
import com.example.sharedexpenses.data.local.ExpenseShareEntity
import com.example.sharedexpenses.data.local.GroupDao
import com.example.sharedexpenses.data.local.GroupEntity
import com.example.sharedexpenses.data.local.GroupMemberEntity
import com.example.sharedexpenses.data.local.OutboxDao
import com.example.sharedexpenses.data.local.OutboxEntity
import com.example.sharedexpenses.data.local.RequestType
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.data.local.UserDao
import com.example.sharedexpenses.data.local.UserEntity
import com.example.sharedexpenses.data.remote.RemoteExpense
import com.example.sharedexpenses.data.remote.RemoteGroup
import com.example.sharedexpenses.data.remote.RemoteMerger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Firestore -> Room: other members' changes show up, but a local change that has not
 * reached the server yet is never overwritten or brought back by an older server copy.
 */
class RemoteMergerTest {

    private val groups = FakeGroupDao()
    private val expenses = FakeExpenseDao()
    private val users = FakeUserDao()
    private val outbox = FakeOutboxDao()
    private val merger = RemoteMerger(groups, expenses, users, outbox)

    private fun remote(id: String, amountOre: Long = 100_00) =
        RemoteExpense(id, "Dinner", amountOre, "u_sam", 0, false, mapOf("u_alex" to amountOre / 2, "u_sam" to amountOre / 2))

    private fun local(id: String, status: SyncStatus, amountOre: Long = 100_00) =
        ExpenseEntity(id, "g1", "Dinner", amountOre, "u_alex", "receipt.jpg", 0, status)

    @Test
    fun expenseAddedByAnotherMember_isSavedAsSynced_withItsSplit() = runTest {
        merger.saveExpenses("g1", listOf(remote("e1")))

        assertEquals(SyncStatus.SYNCED, expenses.rows["e1"]!!.syncStatus)
        assertEquals(mapOf("u_alex" to 50_00L, "u_sam" to 50_00L), expenses.shares["e1"])
    }

    @Test
    fun localEditNotSentYet_isNotOverwrittenByServerCopy() = runTest {
        expenses.rows["e1"] = local("e1", SyncStatus.PENDING, amountOre = 250_00)
        outbox.items += OutboxEntity(1, RequestType.UPDATE_EXPENSE, "e1", "Dinner", createdAt = 0)

        merger.saveExpenses("g1", listOf(remote("e1", amountOre = 100_00)))

        assertEquals(250_00L, expenses.rows["e1"]!!.amountOre)
    }

    @Test
    fun localDeleteNotSentYet_doesNotBringTheExpenseBack() = runTest {
        outbox.items += OutboxEntity(1, RequestType.DELETE_EXPENSE, "e1", "Dinner", groupId = "g1", createdAt = 0)

        merger.saveExpenses("g1", listOf(remote("e1")))

        assertNull(expenses.rows["e1"])
    }

    @Test
    fun expenseDeletedByAnotherMember_isRemoved_butNewLocalOneIsKept() = runTest {
        expenses.rows["e1"] = local("e1", SyncStatus.SYNCED)
        expenses.rows["e2"] = local("e2", SyncStatus.PENDING)
        outbox.items += OutboxEntity(1, RequestType.ADD_EXPENSE, "e2", "Dinner", createdAt = 0)

        merger.saveExpenses("g1", emptyList())

        assertNull(expenses.rows["e1"])
        assertTrue("e2" in expenses.rows)
    }

    @Test
    fun serverUpdate_keepsTheReceiptPhotoStoredOnThisPhone() = runTest {
        expenses.rows["e1"] = local("e1", SyncStatus.SYNCED)

        merger.saveExpenses("g1", listOf(remote("e1", amountOre = 80_00)))

        assertEquals(80_00L, expenses.rows["e1"]!!.amountOre)
        assertEquals("receipt.jpg", expenses.rows["e1"]!!.receiptPath)
    }

    @Test
    fun removedFromGroup_groupIsDeleted_butGroupNotCreatedOnServerYetIsKept() = runTest {
        groups.members += GroupMemberEntity("g_old", "u_alex")
        groups.members += GroupMemberEntity("g_new", "u_alex")
        outbox.items += OutboxEntity(1, RequestType.CREATE_GROUP, "g_new", "New", createdAt = 0)

        merger.saveGroups("u_alex", listOf(RemoteGroup("g1", "Trip", "", 0, listOf("u_alex", "u_sam"))))

        assertEquals(setOf("g1", "g_new"), groups.members.filter { it.userId == "u_alex" }.map { it.groupId }.toSet())
        assertEquals(listOf("g_old"), groups.deleted)
    }

    // ---- fakes ----

    private class FakeOutboxDao : OutboxDao {
        val items = mutableListOf<OutboxEntity>()
        override suspend fun unsent() = items.filter { it.status != SyncStatus.SYNCED }
        override fun observeAll(): Flow<List<OutboxEntity>> = flowOf(items)
        override fun observe(id: Long): Flow<OutboxEntity?> = flowOf(null)
        override suspend fun insert(item: OutboxEntity): Long { items += item; return item.id }
        override suspend fun update(item: OutboxEntity) {}
        override suspend fun hasUnsent(refId: String) = items.any { it.refId == refId && it.status != SyncStatus.SYNCED }
    }

    private class FakeExpenseDao : ExpenseDao {
        val rows = mutableMapOf<String, ExpenseEntity>()
        val shares = mutableMapOf<String, Map<String, Long>>()
        override fun observeForGroup(groupId: String): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observeAll(): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observe(id: String): Flow<ExpenseEntity?> = flowOf(null)
        override fun observeShares(expenseId: String): Flow<List<ExpenseShareEntity>> = flowOf(emptyList())
        override fun observeAllShares(): Flow<List<ExpenseShareEntity>> = flowOf(emptyList())
        override suspend fun insertShares(shares: List<ExpenseShareEntity>) {
            shares.groupBy { it.expenseId }.forEach { (id, list) ->
                this.shares[id] = this.shares[id].orEmpty() + list.associate { it.userId to it.shareOre }
            }
        }
        override suspend fun upsert(expense: ExpenseEntity) { rows[expense.id] = expense }
        override suspend fun setStatus(id: String, status: SyncStatus) { rows[id]?.let { rows[id] = it.copy(syncStatus = status) } }
        override suspend fun get(id: String) = rows[id]
        override suspend fun getForGroup(groupId: String) = rows.values.filter { it.groupId == groupId }
        override suspend fun getShares(expenseId: String) =
            shares[expenseId].orEmpty().map { (u, s) -> ExpenseShareEntity(expenseId, u, s) }
        override suspend fun deleteShares(expenseId: String) { shares.remove(expenseId) }
        override suspend fun deleteExpense(id: String) { rows.remove(id) }
    }

    private class FakeGroupDao : GroupDao {
        val rows = mutableMapOf<String, GroupEntity>()
        val members = mutableListOf<GroupMemberEntity>()
        val deleted = mutableListOf<String>()
        override fun observeGroupsFor(userId: String): Flow<List<GroupEntity>> = flowOf(emptyList())
        override fun observe(id: String): Flow<GroupEntity?> = flowOf(null)
        override suspend fun get(id: String) = rows[id]
        override fun observeMembers(groupId: String): Flow<List<UserEntity>> = flowOf(emptyList())
        override fun observeAllMemberships(): Flow<List<GroupMemberEntity>> = flowOf(emptyList())
        override suspend fun memberIds(groupId: String) = members.filter { it.groupId == groupId }.map { it.userId }
        override suspend fun groupIdsFor(userId: String) = members.filter { it.userId == userId }.map { it.groupId }
        override suspend fun upsert(group: GroupEntity) { rows[group.id] = group }
        override suspend fun addMembers(members: List<GroupMemberEntity>) { this.members += members }
        override suspend fun clearMembers(groupId: String) { members.removeAll { it.groupId == groupId } }
        override suspend fun deleteSharesOfGroup(groupId: String) {}
        override suspend fun deleteExpensesOfGroup(groupId: String) {}
        override suspend fun deleteGroupRow(groupId: String) { rows.remove(groupId); deleted += groupId }
    }

    private class FakeUserDao : UserDao {
        val rows = mutableMapOf<String, UserEntity>()
        override fun observeAll(): Flow<List<UserEntity>> = flowOf(rows.values.toList())
        override fun observe(id: String): Flow<UserEntity?> = flowOf(rows[id])
        override suspend fun get(id: String) = rows[id]
        override suspend fun upsert(user: UserEntity) { rows[user.id] = user }
    }
}
