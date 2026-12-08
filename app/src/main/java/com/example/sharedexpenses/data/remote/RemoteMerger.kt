package com.example.sharedexpenses.data.remote

import com.example.sharedexpenses.data.local.ExpenseDao
import com.example.sharedexpenses.data.local.ExpenseEntity
import com.example.sharedexpenses.data.local.ExpenseShareEntity
import com.example.sharedexpenses.data.local.GroupDao
import com.example.sharedexpenses.data.local.GroupEntity
import com.example.sharedexpenses.data.local.OutboxDao
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.data.local.UserDao
import com.example.sharedexpenses.data.local.UserEntity

/** A group as it is stored in Firestore. */
data class RemoteGroup(
    val id: String,
    val name: String,
    val description: String,
    val createdAt: Long,
    val memberIds: List<String>,
)

/** An expense (or payment) as it is stored in Firestore. */
data class RemoteExpense(
    val id: String,
    val title: String,
    val amountOre: Long,
    val payerId: String,
    val createdAt: Long,
    val isPayment: Boolean,
    val shares: Map<String, Long>,
)

/**
 * Copies what other members changed on the server into Room (the screens only read Room).
 * Rule: a local change that is still in the outbox wins - it has not reached the server yet,
 * so the server copy is older than what the user sees.
 * No Firebase classes here, so it can be unit tested with fake DAOs.
 */
class RemoteMerger(
    private val groupDao: GroupDao,
    private val expenseDao: ExpenseDao,
    private val userDao: UserDao,
    private val outboxDao: OutboxDao,
) {
    suspend fun saveUsers(users: List<UserEntity>) {
        for (user in users) {
            if (outboxDao.hasUnsent(user.id)) continue
            userDao.upsert(user)
        }
    }

    /** [groups] = every group on the server that has [userId] as a member. */
    suspend fun saveGroups(userId: String, groups: List<RemoteGroup>) {
        for (group in groups) {
            if (outboxDao.hasUnsent(group.id)) continue
            groupDao.upsert(GroupEntity(group.id, group.name, group.description, group.createdAt))
            groupDao.replaceMembers(group.id, group.memberIds)
        }
        val onServer = groups.map { it.id }.toSet()
        for (groupId in groupDao.groupIdsFor(userId)) {
            // Not on the server any more and not waiting to be created there: we were removed from it.
            if (groupId !in onServer && !outboxDao.hasUnsent(groupId)) groupDao.deleteGroup(groupId)
        }
    }

    suspend fun saveExpenses(groupId: String, expenses: List<RemoteExpense>) {
        val local = expenseDao.getForGroup(groupId).associateBy { it.id }
        for (remote in expenses) {
            val mine = local[remote.id]
            if (mine != null && mine.syncStatus != SyncStatus.SYNCED) continue
            if (outboxDao.hasUnsent(remote.id)) continue // e.g. deleted here, delete not sent yet
            expenseDao.replaceWithShares(
                ExpenseEntity(
                    id = remote.id, groupId = groupId, title = remote.title, amountOre = remote.amountOre,
                    payerId = remote.payerId,
                    receiptPath = mine?.receiptPath, // the photo only exists on the phone that added it
                    createdAt = remote.createdAt, syncStatus = SyncStatus.SYNCED, isPayment = remote.isPayment,
                ),
                remote.shares.map { (userId, share) -> ExpenseShareEntity(remote.id, userId, share) },
            )
        }
        val onServer = expenses.map { it.id }.toSet()
        for (expense in local.values) {
            // Was on the server before (SYNCED) but is gone now: another member deleted it.
            if (expense.syncStatus == SyncStatus.SYNCED && expense.id !in onServer && !outboxDao.hasUnsent(expense.id)) {
                expenseDao.delete(expense.id)
            }
        }
    }
}
