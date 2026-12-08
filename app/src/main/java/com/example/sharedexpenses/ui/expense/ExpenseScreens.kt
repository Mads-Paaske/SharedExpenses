package com.example.sharedexpenses.ui.expense

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sharedexpenses.R
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.ui.AppViewModelProvider
import com.example.sharedexpenses.ui.components.AppScreen
import com.example.sharedexpenses.ui.components.CheckboxRow
import com.example.sharedexpenses.ui.components.ConfirmDialog
import com.example.sharedexpenses.ui.components.InfoCard
import com.example.sharedexpenses.ui.components.NavRow
import com.example.sharedexpenses.ui.components.PrimaryButton
import com.example.sharedexpenses.ui.components.RadioRow
import com.example.sharedexpenses.ui.components.ReceiptImage
import com.example.sharedexpenses.ui.components.SecondaryButton
import com.example.sharedexpenses.ui.components.SyncStatusLabel
import com.example.sharedexpenses.ui.components.ValueRow
import com.example.sharedexpenses.ui.formatDkk
import com.example.sharedexpenses.ui.formatTime

/** Lo-fi 09 / 26 / 27 - Add expense (F07), also used to edit one (F10). The ViewModel comes from the nested nav graph. */
@Composable
fun AddExpenseScreen(
    addExpenseViewModel: AddExpenseViewModel,
    onBack: () -> Unit,
    onChoosePayer: () -> Unit,
    onSplit: () -> Unit,
    onAttachReceipt: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val state by addExpenseViewModel.uiState.collectAsStateWithLifecycle()

    AppScreen(
        title = stringResource(if (state.isEditing) R.string.edit_expense else R.string.add_expense),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(
                stringResource(if (state.isEditing) R.string.save_changes else R.string.save_expense),
                { addExpenseViewModel.save(onSaved) },
            )
        },
    ) {
        OutlinedTextField(
            state.title, addExpenseViewModel::setTitle,
            label = { Text(stringResource(R.string.field_expense_name)) },
            isError = state.showErrors && state.title.isBlank(),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            state.amountText, addExpenseViewModel::setAmount,
            label = { Text(stringResource(R.string.field_amount)) },
            isError = state.showErrors && state.amountOre == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        // These three rows open another screen, so they are navigation rows (chevron), as on lo-fi 06.
        NavRow(stringResource(R.string.paid_by, state.payerName), onChoosePayer)
        NavRow(
            if (state.splitAll) {
                stringResource(R.string.split_all, state.members.size)
            } else {
                stringResource(R.string.split_selected, state.participants.size)
            },
            onSplit,
        )
        NavRow(
            if (state.receiptPath != null) stringResource(R.string.receipt_attached) else stringResource(R.string.attach_receipt_optional),
            onAttachReceipt,
        )
        val amount = state.amountOre
        if (amount != null && state.participants.isNotEmpty()) {
            Text(stringResource(R.string.equal_share, formatDkk(amount / state.participants.size)))
        }
        if (state.showErrors && !state.canSave) {
            Text(stringResource(R.string.error_expense_form), color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Lo-fi 20 - Choose payer. */
@Composable
fun ChoosePayerScreen(addExpenseViewModel: AddExpenseViewModel, onBack: () -> Unit) {
    val state by addExpenseViewModel.uiState.collectAsStateWithLifecycle()
    AppScreen(
        title = stringResource(R.string.choose_payer),
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.done), onBack) },
    ) {
        Text(stringResource(R.string.who_paid, state.title.ifBlank { stringResource(R.string.this_expense) }))
        // selectableGroup: TalkBack announces the rows as one group of options ("1 of 3").
        Column(Modifier.selectableGroup()) {
            state.members.forEach { member ->
                RadioRow(member.name, selected = state.payerId == member.id, onClick = { addExpenseViewModel.setPayer(member.id) })
            }
        }
    }
}

/** Lo-fi 10 - Select participants / split expense (F09). */
@Composable
fun SplitScreen(addExpenseViewModel: AddExpenseViewModel, onBack: () -> Unit) {
    val state by addExpenseViewModel.uiState.collectAsStateWithLifecycle()
    AppScreen(
        title = stringResource(R.string.split_expense),
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.apply_split), onBack, enabled = state.participants.isNotEmpty()) },
    ) {
        state.amountOre?.let { Text(stringResource(R.string.title_amount, state.title, formatDkk(it))) }
        Column(Modifier.selectableGroup()) {
            RadioRow(
                pluralStringResource(R.plurals.all_members_people, state.members.size, state.members.size),
                selected = state.splitAll,
                onClick = { addExpenseViewModel.setSplitAll(true) },
            )
            RadioRow(
                stringResource(R.string.selected_members),
                selected = !state.splitAll,
                onClick = { addExpenseViewModel.setSplitAll(false) },
            )
        }
        if (!state.splitAll) {
            // Shares are parts of a price, not debts, so they stay neutral in the light blue card.
            InfoCard {
                state.members.forEach { member ->
                    CheckboxRow(
                        text = member.name,
                        checked = member.id in state.selectedIds,
                        onCheckedChange = { addExpenseViewModel.toggleSelected(member.id) },
                        trailing = formatDkk(state.shares[member.id] ?: 0),
                    )
                }
            }
        }
        if (state.participants.isEmpty()) {
            Text(stringResource(R.string.select_one_participant), color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Lo-fi 21 - Attach receipt (F08). Uses the Android photo picker - no storage permission needed. */
@Composable
fun AttachReceiptScreen(addExpenseViewModel: AddExpenseViewModel, onBack: () -> Unit) {
    val state by addExpenseViewModel.uiState.collectAsStateWithLifecycle()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) addExpenseViewModel.attachReceipt(uri)
    }
    val openPicker = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    AppScreen(
        title = stringResource(R.string.attach_receipt),
        onBack = onBack,
        bottomButton = {
            if (state.receiptPath != null) {
                PrimaryButton(stringResource(R.string.confirm_receipt), onBack, enabled = !state.loadingReceipt)
            } else {
                PrimaryButton(stringResource(R.string.choose_photo), openPicker, enabled = !state.loadingReceipt)
            }
        },
    ) {
        InfoCard(title = stringResource(R.string.receipt_preview)) {
            val path = state.receiptPath
            when {
                state.loadingReceipt -> Text(stringResource(R.string.loading_receipt))
                path != null -> ReceiptImage(path)
                else -> Text(stringResource(R.string.no_receipt))
            }
        }
        if (state.receiptPath != null) {
            SecondaryButton(stringResource(R.string.choose_other_photo), openPicker)
            SecondaryButton(stringResource(R.string.remove_receipt), addExpenseViewModel::removeReceipt)
        }
        Text(stringResource(R.string.receipt_stored_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Lo-fi 11 - Expense details, with edit and delete (F10). Payments only have delete. */
@Composable
fun ExpenseDetailsScreen(
    onBack: () -> Unit,
    onEdit: (groupId: String, expenseId: String) -> Unit,
    expenseViewModel: ExpenseViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val expense by expenseViewModel.expense.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val item = expense ?: return

    AppScreen(
        title = stringResource(if (item.isPayment) R.string.payment_details else R.string.expense_details),
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.back_to_history), onBack) },
    ) {
        if (item.isPayment) {
            Text(formatDkk(item.amountOre), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(
                    R.string.payment_label, item.payer?.name ?: "?",
                    item.receiverId?.let { item.shareNames[it] } ?: "?",
                )
            )
            Text(formatTime(item.createdAt), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(stringResource(R.string.title_amount, item.title, formatDkk(item.amountOre)), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.paid_by_on, item.payer?.name ?: "?", formatTime(item.createdAt)))
            InfoCard(title = stringResource(R.string.split_title)) {
                item.shares.forEach { (userId, share) ->
                    ValueRow(item.shareNames[userId] ?: "?", formatDkk(share))
                }
            }
            InfoCard(title = stringResource(R.string.receipt)) {
                val path = item.receiptPath
                if (path != null) ReceiptImage(path) else Text(stringResource(R.string.no_receipt))
            }
        }
        if (item.syncStatus == SyncStatus.SYNCED) {
            Text(stringResource(R.string.saved_members_notified), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            SyncStatusLabel(item.syncStatus)
        }
        if (!item.isPayment) SecondaryButton(stringResource(R.string.edit_expense), { onEdit(item.groupId, item.id) })
        SecondaryButton(
            stringResource(if (item.isPayment) R.string.delete_payment else R.string.delete_expense),
            { confirmDelete = true },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(if (item.isPayment) R.string.delete_payment_q else R.string.delete_expense_q),
            text = stringResource(R.string.delete_expense_body, if (item.isPayment) formatDkk(item.amountOre) else item.title),
            confirmText = stringResource(R.string.delete),
            onConfirm = { confirmDelete = false; expenseViewModel.delete(onBack) },
            onDismiss = { confirmDelete = false },
        )
    }
}

/**
 * Lo-fi 19, 23, 24, 25 - one screen that follows the saved expense live (NF04):
 * pending -> failed (retry queued, keeps working offline) -> saved ("back online").
 */
@Composable
fun ExpenseStatusScreen(
    onContinue: (groupId: String) -> Unit,
    expenseViewModel: ExpenseViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val expense by expenseViewModel.expense.collectAsStateWithLifecycle()
    val simulatedOffline by expenseViewModel.simulatedOffline.collectAsStateWithLifecycle()
    val online by expenseViewModel.online.collectAsStateWithLifecycle()
    val hadFailure by expenseViewModel.hadFailure.collectAsStateWithLifecycle()
    val item = expense ?: return
    val amount = formatDkk(item.amountOre)

    when (item.syncStatus) {
        SyncStatus.PENDING -> AppScreen(
            title = if (online) stringResource(R.string.expense_pending) else stringResource(R.string.offline_retry_queued),
            bottomButton = { PrimaryButton(stringResource(R.string.continue_to_group), { onContinue(item.groupId) }) },
        ) {
            // Really offline: WorkManager waits for a connection before it tries (NetworkType.CONNECTED).
            if (!online) {
                InfoCard(title = stringResource(R.string.offline_showing_saved)) {
                    Text(stringResource(R.string.offline_saved_body))
                    Text(stringResource(R.string.queued_until_online))
                }
            }
            InfoCard(title = stringResource(R.string.saving_expense)) {
                Text(stringResource(R.string.title_amount, item.title, amount))
                Text(stringResource(R.string.pending_keep_using))
            }
            SecondaryButton(stringResource(R.string.demo_simulate_failure), expenseViewModel::simulateNetworkFailure, enabled = !simulatedOffline)
        }

        SyncStatus.FAILED -> AppScreen(
            title = if (online) stringResource(R.string.background_retry) else stringResource(R.string.offline_retry_queued),
            bottomButton = { PrimaryButton(stringResource(R.string.browse_saved_history), { onContinue(item.groupId) }) },
        ) {
            if (!online) {
                InfoCard(title = stringResource(R.string.offline_showing_saved)) {
                    Text(stringResource(R.string.offline_saved_body))
                }
            }
            InfoCard(title = stringResource(R.string.could_not_sync), isError = true) {
                Text(stringResource(R.string.title_amount, item.title, amount))
                Text(stringResource(R.string.could_not_sync_body))
            }
            if (simulatedOffline) {
                SecondaryButton(stringResource(R.string.demo_connection_restored), expenseViewModel::restoreConnection)
            } else {
                Text(stringResource(R.string.reconnecting_body, item.title))
            }
        }

        SyncStatus.SYNCED -> AppScreen(
            title = stringResource(R.string.expense_saved),
            bottomButton = { PrimaryButton(stringResource(R.string.view_expenses), { onContinue(item.groupId) }) },
        ) {
            InfoCard(title = if (hadFailure) stringResource(R.string.back_online_saved) else stringResource(R.string.expense_saved)) {
                Text(
                    if (hadFailure) stringResource(R.string.previously_failed_synced, item.title, amount)
                    else stringResource(R.string.title_amount, item.title, amount)
                )
                Text(stringResource(R.string.balances_updated))
            }
        }
    }
}
