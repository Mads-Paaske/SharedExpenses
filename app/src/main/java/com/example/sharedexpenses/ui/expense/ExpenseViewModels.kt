package com.example.sharedexpenses.ui.expense

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sharedexpenses.data.files.ReceiptStorage
import com.example.sharedexpenses.data.local.UserEntity
import com.example.sharedexpenses.data.repository.GroupRepository
import com.example.sharedexpenses.data.repository.SyncRepository
import com.example.sharedexpenses.data.repository.UserRepository
import com.example.sharedexpenses.domain.DebtCalculator
import com.example.sharedexpenses.domain.ExpenseItem
import com.example.sharedexpenses.ui.navigation.Routes
import com.example.sharedexpenses.ui.formatAmountInput
import com.example.sharedexpenses.ui.parseDkk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddExpenseUiState(
    val title: String = "",
    val amountText: String = "",
    val payerId: String? = null,
    val splitAll: Boolean = true,
    val selectedIds: Set<String> = emptySet(),
    /** Receipt photo copied into app storage (F08). */
    val receiptPath: String? = null,
    val members: List<UserEntity> = emptyList(),
    val showErrors: Boolean = false,
    /** Set when editing an existing expense instead of adding a new one (F10). */
    val editingId: String? = null,
    val loadingReceipt: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
    val amountOre: Long? get() = parseDkk(amountText)
    val participants: List<String> get() = if (splitAll) members.map { it.id } else members.map { it.id }.filter { it in selectedIds }
    val shares: Map<String, Long> get() {
        val amount = amountOre ?: return emptyMap()
        return if (participants.isEmpty()) emptyMap() else DebtCalculator.splitEvenly(amount, participants)
    }
    val payerName: String get() = members.firstOrNull { it.id == payerId }?.name ?: ""
    val canSave: Boolean get() = title.isNotBlank() && amountOre != null && payerId != null && participants.isNotEmpty()
}

/**
 * Shared by the whole add-expense flow (add, choose payer, split, receipt).
 * Scoped to the nested nav graph, so the form survives moving between those screens.
 * With an expenseId argument the same flow edits an existing expense (F10).
 */
class AddExpenseViewModel(
    savedStateHandle: SavedStateHandle,
    private val groupRepository: GroupRepository,
    private val userRepository: UserRepository,
    private val receiptStorage: ReceiptStorage,
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[Routes.ARG_GROUP_ID])
    private val editingId: String? = savedStateHandle[Routes.ARG_EXPENSE_ID]

    private val _uiState = MutableStateFlow(AddExpenseUiState(editingId = editingId))
    val uiState: StateFlow<AddExpenseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val members = groupRepository.observeGroup(groupId).filterNotNull().first().members
            val me = userRepository.currentUserId.first()
            val existing = editingId?.let { groupRepository.observeExpense(it).first() }
            _uiState.update {
                if (existing == null) {
                    it.copy(members = members, payerId = it.payerId ?: me, selectedIds = members.map { m -> m.id }.toSet())
                } else {
                    val memberIds = members.map { m -> m.id }.toSet()
                    it.copy(
                        members = members,
                        title = existing.title,
                        amountText = formatAmountInput(existing.amountOre),
                        payerId = existing.payerId,
                        splitAll = existing.shares.keys == memberIds,
                        selectedIds = existing.shares.keys,
                        receiptPath = existing.receiptPath,
                    )
                }
            }
        }
    }

    fun setTitle(value: String) = _uiState.update { it.copy(title = value) }
    fun setAmount(value: String) = _uiState.update { it.copy(amountText = value) }
    fun setPayer(id: String) = _uiState.update { it.copy(payerId = id) }
    fun setSplitAll(all: Boolean) = _uiState.update { it.copy(splitAll = all) }
    fun toggleSelected(id: String) = _uiState.update {
        it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id)
    }

    /** F08: copy the picked photo into app storage so it is still there offline. */
    fun attachReceipt(uri: Uri) {
        _uiState.update { it.copy(loadingReceipt = true) }
        viewModelScope.launch {
            val path = receiptStorage.save(uri)
            _uiState.update { it.copy(receiptPath = path ?: it.receiptPath, loadingReceipt = false) }
        }
    }

    fun removeReceipt() = _uiState.update { it.copy(receiptPath = null) }

    fun save(onSaved: (String) -> Unit) {
        val state = _uiState.value
        if (!state.canSave) {
            _uiState.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            val me = userRepository.currentUser.filterNotNull().first()
            val id = state.editingId
            if (id != null) {
                groupRepository.updateExpense(
                    expenseId = id, title = state.title.trim(), amountOre = state.amountOre!!,
                    payerId = state.payerId!!, shares = state.shares, receiptPath = state.receiptPath, actor = me,
                )
                onSaved(id)
            } else {
                onSaved(
                    groupRepository.addExpense(
                        groupId = groupId, title = state.title.trim(), amountOre = state.amountOre!!,
                        payerId = state.payerId!!, shares = state.shares, receiptPath = state.receiptPath, actor = me,
                    )
                )
            }
        }
    }
}

/** Expense details (lo-fi 11) and the save status screen (lo-fi 19, 23, 24, 25). */
class ExpenseViewModel(
    savedStateHandle: SavedStateHandle,
    private val groupRepository: GroupRepository,
    private val userRepository: UserRepository,
    private val syncRepository: SyncRepository,
) : ViewModel() {
    private val expenseId: String = checkNotNull(savedStateHandle[Routes.ARG_EXPENSE_ID])

    val expense: StateFlow<ExpenseItem?> = groupRepository.observeExpense(expenseId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val online: StateFlow<Boolean> = syncRepository.online
    val simulatedOffline: StateFlow<Boolean> = syncRepository.simulatedOffline

    /** True once this expense has failed at least once - so "Back online" text can be shown (lo-fi 25). */
    val hadFailure: StateFlow<Boolean> = syncRepository.requests
        .map { list -> list.any { it.refId == expenseId && it.attempts > 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** F10: delete, then leave the screen. Balances are recalculated automatically from Room. */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val me = userRepository.currentUser.filterNotNull().first()
            // Delete first: leaving the screen clears this ViewModel and would cancel the work.
            groupRepository.deleteExpense(expenseId, me)
            onDeleted()
        }
    }

    fun simulateNetworkFailure() = syncRepository.simulateNetworkFailure()
    fun restoreConnection() = syncRepository.restoreConnection()
}
