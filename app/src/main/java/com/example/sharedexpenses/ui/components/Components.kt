package com.example.sharedexpenses.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.example.sharedexpenses.R
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.domain.BalanceState
import com.example.sharedexpenses.ui.theme.SharedExpensesTheme
import com.example.sharedexpenses.ui.theme.Spacing

/**
 * Layout used by every screen (lo-fi): title bar with optional back arrow,
 * scrollable content, and an optional big button pinned to the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    bottomButton: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (bottomButton != null) {
                Column(Modifier.padding(Spacing.l)) { bottomButton() }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            content()
            Spacer(Modifier.height(Spacing.s))
        }
    }
}

/** The lo-fi's dark, full-width main button. 48 dp high (touch target), small rounded corners. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth().heightIn(min = Spacing.minTouch),
    ) { Text(text, textAlign = TextAlign.Center) }
}

/** The lo-fi's light grey button with a thin border, for less important actions. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        // Light border as in the lo-fi; the text label already identifies the button.
        border = BorderStroke(Spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().heightIn(min = Spacing.minTouch),
    ) { Text(text, textAlign = TextAlign.Center) }
}

/**
 * Text field with inline validation (S-02, S-03): when [error] is set the field turns red
 * and the message is shown right under it.
 */
@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        enabled = enabled,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Asks before something that is hard to undo (delete expense, remove member, record payment). */
@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Light blue card from the lo-fi ("Your balance", "Receipt", ...). */
@Composable
fun InfoCard(
    title: String? = null,
    isError: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = if (isError) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.error,
        )
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    Card(colors = colors, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.s).semantics { heading() },
    )
}

/** A text row with a value on the right, e.g. "Groceries ........ 150 DKK". */
@Composable
fun ValueRow(label: String, value: String, sub: String? = null, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) {
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(value, style = MaterialTheme.typography.bodyLarge, color = valueColor)
    }
}

/** NF04: tells the user if a request is pending, saved or failed. */
@Composable
fun syncStatusText(status: SyncStatus): String = when (status) {
    SyncStatus.PENDING -> stringResource(R.string.status_pending)
    SyncStatus.SYNCED -> stringResource(R.string.status_synced)
    SyncStatus.FAILED -> stringResource(R.string.status_failed)
}

@Composable
fun syncStatusColor(status: SyncStatus): Color = when (status) {
    SyncStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    SyncStatus.SYNCED -> MaterialTheme.colorScheme.secondary
    SyncStatus.FAILED -> MaterialTheme.colorScheme.error
}

/** NF04 in list rows: icon + word, so pending / saved / failed is never told by colour alone. */
@Composable
fun SyncStatusLabel(status: SyncStatus, modifier: Modifier = Modifier) {
    val color = syncStatusColor(status)
    val icon = when (status) {
        SyncStatus.PENDING -> Icons.Filled.Refresh
        SyncStatus.SYNCED -> Icons.Filled.Done
        SyncStatus.FAILED -> Icons.Filled.Warning
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(Spacing.l))
        Text(syncStatusText(status), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@PreviewLightDark
@Composable
private fun AppScreenPreview() {
    SharedExpensesTheme {
        AppScreen(
            title = "Weekend trip",
            onBack = {},
            bottomButton = { PrimaryButton(stringResource(R.string.add_expense_button), {}) },
        ) {
            BalanceCard(title = stringResource(R.string.your_balance), state = BalanceState.OWED) { BalanceText(120_00) }
            NavRow(stringResource(R.string.expenses), onClick = {})
            SectionLabel(stringResource(R.string.recent_expenses))
            ListRowCard("Dinner", "Alex paid · 3 people", onClick = {}, amount = "300 DKK")
            SecondaryButton(stringResource(R.string.banner_retry_now), {})
        }
    }
}
