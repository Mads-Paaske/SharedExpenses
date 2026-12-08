package com.example.sharedexpenses.ui.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sharedexpenses.R
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.data.local.UserEntity
import com.example.sharedexpenses.domain.BalanceState
import com.example.sharedexpenses.domain.ExpenseItem
import com.example.sharedexpenses.domain.Settlement
import com.example.sharedexpenses.domain.balanceStateOf
import com.example.sharedexpenses.ui.AppViewModelProvider
import com.example.sharedexpenses.ui.components.AppScreen
import com.example.sharedexpenses.ui.components.BalanceCard
import com.example.sharedexpenses.ui.components.BalanceLine
import com.example.sharedexpenses.ui.components.BalanceText
import com.example.sharedexpenses.ui.components.ConfirmDialog
import com.example.sharedexpenses.ui.components.InfoCard
import com.example.sharedexpenses.ui.components.ListRowCard
import com.example.sharedexpenses.ui.components.NavRow
import com.example.sharedexpenses.ui.components.PlainCard
import com.example.sharedexpenses.ui.components.PrimaryButton
import com.example.sharedexpenses.ui.components.SecondaryButton
import com.example.sharedexpenses.ui.components.SectionLabel
import com.example.sharedexpenses.ui.components.SyncBanner
import com.example.sharedexpenses.ui.components.SyncStatusLabel
import com.example.sharedexpenses.ui.components.syncStatusColor
import com.example.sharedexpenses.ui.components.syncStatusText
import com.example.sharedexpenses.ui.formatDkk
import com.example.sharedexpenses.ui.theme.SharedExpensesTheme
import com.example.sharedexpenses.ui.theme.Spacing

/** Lo-fi 06 - group overview. */
@Composable
fun GroupOverviewScreen(
    onBack: () -> Unit,
    onExpenses: () -> Unit,
    onBalances: () -> Unit,
    onMembers: () -> Unit,
    onEditGroup: () -> Unit,
    onAddExpense: () -> Unit,
    onExpenseClick: (String) -> Unit,
    groupViewModel: GroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val detail by groupViewModel.group.collectAsStateWithLifecycle()
    val me by groupViewModel.currentUserId.collectAsStateWithLifecycle()
    val requests by groupViewModel.requests.collectAsStateWithLifecycle()
    val online by groupViewModel.online.collectAsStateWithLifecycle()
    val group = detail ?: return
    val myBalance = group.netBalances[me] ?: 0L

    AppScreen(
        title = group.group.name,
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.add_expense_button), onAddExpense) },
    ) {
        // Description and members: plain text under the title, as in the lo-fi.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            if (group.group.description.isNotBlank()) Text(group.group.description)
            Text(group.members.joinToString { it.name }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BalanceCard(title = stringResource(R.string.your_balance), state = balanceStateOf(myBalance)) {
            BalanceText(myBalance)
        }
        SyncBanner(online = online, requests = requests, onRetry = groupViewModel::retryNow)
        // Same four rows in the same order as the lo-fi, now styled as navigation.
        NavRow(stringResource(R.string.expenses), onExpenses)
        NavRow(stringResource(R.string.balances), onBalances) {
            BalanceText(myBalance, style = MaterialTheme.typography.bodyMedium)
        }
        NavRow(pluralStringResource(R.plurals.members_count, group.members.size, group.members.size), onMembers)
        NavRow(stringResource(R.string.group_settings), onEditGroup)
        SectionLabel(stringResource(R.string.recent_expenses))
        if (group.expenses.isEmpty()) {
            Text(stringResource(R.string.no_expenses), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        group.expenses.take(5).forEach { expense -> ExpenseRow(expense, onExpenseClick) }
    }
}

/** Lo-fi 08 - Expense list / transaction history, with payments in their own section. */
@Composable
fun ExpensesScreen(
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onExpenseClick: (String) -> Unit,
    groupViewModel: GroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val detail by groupViewModel.group.collectAsStateWithLifecycle()
    val group = detail ?: return
    val (payments, expenses) = group.expenses.partition { it.isPayment }

    AppScreen(
        title = stringResource(R.string.expenses_history),
        onBack = onBack,
        bottomButton = { PrimaryButton(stringResource(R.string.add_expense_button), onAddExpense) },
    ) {
        Text(stringResource(R.string.all_activity_in, group.group.name), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (expenses.isEmpty()) Text(stringResource(R.string.no_expenses))
        expenses.forEach { ExpenseListItem(it, onExpenseClick) }
        SectionLabel(stringResource(R.string.payment_activity))
        if (payments.isEmpty()) Text(stringResource(R.string.no_payments))
        payments.forEach { ExpenseListItem(it, onExpenseClick) }
    }
}

@Composable
private fun ExpenseListItem(expense: ExpenseItem, onClick: (String) -> Unit) {
    SecondaryButton(
        text = if (expense.isPayment) {
            stringResource(R.string.title_amount, expenseLabel(expense), formatDkk(expense.amountOre))
        } else {
            stringResource(R.string.title_amount, expense.title, formatDkk(expense.amountOre))
        },
        onClick = { onClick(expense.id) },
    )
    Text(expenseSub(expense), color = syncStatusColor(expense.syncStatus))
}

/**
 * One expense or payment as a list row (lo-fi 06 "Recent expenses"). The amount stays neutral:
 * an expense total is a price, not a debt. The sync status is always shown (NF04).
 */
@Composable
private fun ExpenseRow(expense: ExpenseItem, onClick: (String) -> Unit) {
    ListRowCard(
        title = expenseLabel(expense),
        subtitle = if (expense.isPayment) {
            stringResource(R.string.payment_row_sub)
        } else {
            stringResource(
                R.string.expense_row_sub,
                expense.payer?.name ?: "?",
                pluralStringResource(R.plurals.people_count, expense.shares.size, expense.shares.size),
            )
        },
        amount = formatDkk(expense.amountOre),
        onClick = { onClick(expense.id) },
    ) {
        SyncStatusLabel(expense.syncStatus)
    }
}

/** "Dinner" for an expense, "Sam paid Alex" for a payment. */
@Composable
private fun expenseLabel(expense: ExpenseItem): String =
    if (expense.isPayment) {
        stringResource(R.string.payment_label, expense.payer?.name ?: "?", expense.receiverId?.let { expense.shareNames[it] } ?: "?")
    } else expense.title

@Composable
private fun expenseSub(expense: ExpenseItem): String =
    if (expense.isPayment) {
        stringResource(R.string.payment_sub, syncStatusText(expense.syncStatus))
    } else {
        stringResource(
            R.string.expense_sub,
            expense.payer?.name ?: "?",
            pluralStringResource(R.plurals.people_count, expense.shares.size, expense.shares.size),
            syncStatusText(expense.syncStatus),
        )
    }

/** Lo-fi 12 - Balances & debts (F11). */
@Composable
fun BalancesScreen(
    onBack: () -> Unit,
    onRemind: (String) -> Unit,
    groupViewModel: GroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val detail by groupViewModel.group.collectAsStateWithLifecycle()
    val me by groupViewModel.currentUserId.collectAsStateWithLifecycle()
    val group = detail ?: return
    val owedToMe = group.settlements.filter { it.toId == me }.sumOf { it.amountOre }
    val iOwe = group.settlements.filter { it.fromId == me }.sumOf { it.amountOre }
    val myBalance = group.netBalances[me] ?: 0L
    val unsynced = group.expenses.count { it.syncStatus != SyncStatus.SYNCED }
    // The settlement the user is about to mark as paid (confirmation dialog).
    var confirmPayment by remember { mutableStateOf<Settlement?>(null) }

    AppScreen(title = stringResource(R.string.balances_debts), onBack = onBack) {
        // Both lines from the lo-fi, each in its own colour. A line at 0 DKK is SETTLED, so neutral.
        BalanceCard(title = stringResource(R.string.your_position), state = balanceStateOf(myBalance)) {
            BalanceLine(stringResource(R.string.you_are_owed, formatDkk(owedToMe)), balanceStateOf(owedToMe))
            BalanceLine(stringResource(R.string.you_owe, formatDkk(iOwe)), balanceStateOf(-iOwe))
        }
        if (unsynced > 0) {
            Text(
                pluralStringResource(R.plurals.excluded_unsynced, unsynced, unsynced),
                color = MaterialTheme.colorScheme.error,
            )
        }
        SectionLabel(stringResource(R.string.suggested_settlements))
        if (group.settlements.isEmpty()) Text(stringResource(R.string.everyone_settled))
        group.settlements.forEach { s ->
            SettlementCard(
                settlement = s,
                me = me,
                fromName = group.memberName(s.fromId),
                toName = group.memberName(s.toId),
                onRemind = { onRemind(s.fromId) },
                onMarkPaid = { confirmPayment = s },
            )
        }
        InfoCard(title = stringResource(R.string.how_calculated)) {
            Text(stringResource(R.string.how_calculated_body))
            group.members.forEach { member ->
                val net = group.netBalances[member.id] ?: 0L
                Text(
                    when {
                        net > 0 -> stringResource(R.string.net_plus, member.name, formatDkk(net))
                        net < 0 -> stringResource(R.string.net_minus, member.name, formatDkk(net))
                        else -> stringResource(R.string.net_zero, member.name)
                    }
                )
            }
        }
    }

    confirmPayment?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.record_payment_q),
            text = stringResource(
                R.string.record_payment_body, group.memberName(s.fromId), group.memberName(s.toId), formatDkk(s.amountOre),
            ),
            confirmText = stringResource(R.string.record_payment),
            onConfirm = {
                groupViewModel.recordPayment(s.fromId, s.toId, s.amountOre)
                confirmPayment = null
            },
            onDismiss = { confirmPayment = null },
        )
    }
}

/**
 * One suggested settlement with its own actions (lo-fi 12), so it is clear which button belongs
 * to which debt:
 * - owed to me: green line + "Remind" + "Mark as received"
 * - I owe: orange line + "Mark as paid"
 * - between two other people: neutral line, no actions
 */
@Composable
private fun SettlementCard(
    settlement: Settlement,
    me: String?,
    fromName: String,
    toName: String,
    onRemind: () -> Unit,
    onMarkPaid: () -> Unit,
) {
    val amount = formatDkk(settlement.amountOre)
    PlainCard {
        when (me) {
            settlement.toId -> {
                BalanceLine(stringResource(R.string.owes_you, fromName, amount), BalanceState.OWED)
                val remindCd = stringResource(R.string.remind_cd, fromName, amount)
                val receivedCd = stringResource(R.string.mark_received_cd, fromName, amount)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    SecondaryButton(
                        stringResource(R.string.remind), onRemind,
                        modifier = Modifier.weight(1f).semantics { contentDescription = remindCd },
                    )
                    SecondaryButton(
                        stringResource(R.string.mark_received), onMarkPaid,
                        modifier = Modifier.weight(1f).semantics { contentDescription = receivedCd },
                    )
                }
            }
            settlement.fromId -> {
                BalanceLine(stringResource(R.string.you_owe_person, toName, amount), BalanceState.OWES)
                val paidCd = stringResource(R.string.mark_paid_cd, toName, amount)
                SecondaryButton(
                    stringResource(R.string.mark_paid), onMarkPaid,
                    modifier = Modifier.semantics { contentDescription = paidCd },
                )
            }
            else -> Text(
                stringResource(R.string.person_owes_person, fromName, toName, amount),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SettlementCardPreview() {
    SharedExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SettlementCard(Settlement("sam", "me", 70_00), "me", "Sam", "Alex", {}, {})
                SettlementCard(Settlement("me", "mia", 20_00), "me", "Alex", "Mia", {}, {})
                SettlementCard(Settlement("sam", "mia", 50_00), "me", "Sam", "Mia", {}, {})
            }
        }
    }
}

@Preview(name = "200 % font", fontScale = 2f, widthDp = 360)
@Composable
private fun SettlementCardLargeFontPreview() {
    SharedExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SettlementCard(Settlement("sam", "me", 1_234_50), "me", "Maximilian Christoffersen", "Alex", {}, {})
                SettlementCard(Settlement("me", "mia", 20_00), "me", "Alex", "Mia", {}, {})
            }
        }
    }
}

/** Lo-fi 13 + 22 - Send payment reminder, then "Sent". */
@Composable
fun ReminderScreen(
    onBack: () -> Unit,
    reminderViewModel: ReminderViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by reminderViewModel.uiState.collectAsStateWithLifecycle()
    val sent by reminderViewModel.sentStatus.collectAsStateWithLifecycle()
    val name = state.to?.name ?: ""

    if (sent == null) {
        AppScreen(
            title = stringResource(R.string.send_reminder),
            onBack = onBack,
            bottomButton = { PrimaryButton(stringResource(R.string.send_reminder), reminderViewModel::send, enabled = state.to != null) },
        ) {
            Text(stringResource(R.string.reminder_to, name, state.groupName))
            Text(stringResource(R.string.outstanding, formatDkk(state.amountOre)), style = MaterialTheme.typography.headlineSmall)
            InfoCard(title = stringResource(R.string.message_preview)) {
                Text(stringResource(R.string.reminder_message, name.substringBefore(' '), state.me?.name?.substringBefore(' ') ?: "", formatDkk(state.amountOre), state.groupName))
            }
        }
    } else {
        AppScreen(
            title = stringResource(R.string.reminder_sent_title),
            onBack = onBack,
            bottomButton = { PrimaryButton(stringResource(R.string.back_to_balances), onBack) },
        ) {
            InfoCard(
                title = when (sent) {
                    SyncStatus.SYNCED -> stringResource(R.string.reminder_sent_title)
                    SyncStatus.FAILED -> stringResource(R.string.reminder_queued_title)
                    else -> stringResource(R.string.reminder_sending_title)
                },
                isError = sent == SyncStatus.FAILED,
            ) {
                Text(
                    when (sent) {
                        SyncStatus.SYNCED -> stringResource(R.string.reminder_sent_body, name, formatDkk(state.amountOre))
                        SyncStatus.FAILED -> stringResource(R.string.reminder_queued_body)
                        else -> stringResource(R.string.reminder_sending_body)
                    }
                )
            }
        }
    }
}

/** Lo-fi 05 - Create group. */
@Composable
fun CreateGroupScreen(
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
    createGroupViewModel: CreateGroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val users by createGroupViewModel.allUsers.collectAsStateWithLifecycle()
    val me by createGroupViewModel.currentUserId.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }

    AppScreen(
        title = stringResource(R.string.create_group),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(
                stringResource(R.string.create_group),
                onClick = { createGroupViewModel.create(name, description, selected, onCreated) },
                enabled = name.isNotBlank(),
            )
        },
    ) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_group_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, modifier = Modifier.fillMaxWidth())
        MemberPicker(users = users, me = me, selected = selected, onChange = { selected = it })
    }
}

/** Lo-fi 07 - Group members (F05 add / remove). */
@Composable
fun MembersScreen(
    onBack: () -> Unit,
    groupViewModel: GroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val detail by groupViewModel.group.collectAsStateWithLifecycle()
    val users by groupViewModel.allUsers.collectAsStateWithLifecycle()
    val me by groupViewModel.currentUserId.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<List<String>?>(null) }
    // Start from the current members once they are loaded.
    LaunchedEffect(detail) {
        if (selected == null && detail != null) selected = detail!!.members.map { it.id }
    }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val current = selected ?: return
    val group = detail ?: return
    // S-07: removing members needs a confirmation; only adding does not.
    val removed = group.members.filter { it.id != me && it.id !in current }

    AppScreen(
        title = stringResource(R.string.group_members),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(stringResource(R.string.save_members), {
                if (removed.isEmpty()) groupViewModel.saveMembers(current, onBack) else confirmRemove = true
            })
        },
    ) {
        MemberPicker(users = users, me = me, selected = current, onChange = { selected = it })
        Text(stringResource(R.string.remove_member_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = pluralStringResource(R.plurals.remove_members_q, removed.size, removed.size),
            text = stringResource(R.string.remove_members_body, removed.joinToString { it.name }),
            confirmText = stringResource(R.string.remove),
            onConfirm = {
                confirmRemove = false
                groupViewModel.saveMembers(current, onBack)
            },
            onDismiss = { confirmRemove = false },
        )
    }
}

/** Lo-fi 18 - Edit group (F06 name + description). */
@Composable
fun EditGroupScreen(
    onBack: () -> Unit,
    groupViewModel: GroupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val detail by groupViewModel.group.collectAsStateWithLifecycle()
    val group = detail?.group ?: return
    var name by rememberSaveable { mutableStateOf(group.name) }
    var description by rememberSaveable { mutableStateOf(group.description) }

    AppScreen(
        title = stringResource(R.string.edit_group),
        onBack = onBack,
        bottomButton = {
            PrimaryButton(stringResource(R.string.save_changes), { groupViewModel.updateGroup(name, description, onBack) }, enabled = name.isNotBlank())
        },
    ) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_group_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, modifier = Modifier.fillMaxWidth())
    }
}

/** Search + checkbox list of people. The current user is always in the group. */
@Composable
private fun MemberPicker(users: List<UserEntity>, me: String?, selected: List<String>, onChange: (List<String>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        query, { query = it },
        label = { Text(stringResource(R.string.find_people)) },
        placeholder = { Text(stringResource(R.string.search_name_email)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    SectionLabel(stringResource(R.string.selected_members))
    users
        .filter { query.isBlank() || it.name.contains(query, true) || it.email.contains(query, true) }
        .forEach { user ->
            val isMe = user.id == me
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = isMe || user.id in selected,
                    enabled = !isMe,
                    onCheckedChange = { checked -> onChange(if (checked) selected + user.id else selected - user.id) },
                )
                Text(if (isMe) stringResource(R.string.name_you, user.name) else user.name)
            }
        }
}
