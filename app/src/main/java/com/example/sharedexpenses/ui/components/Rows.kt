package com.example.sharedexpenses.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.example.sharedexpenses.R
import com.example.sharedexpenses.data.local.SyncStatus
import com.example.sharedexpenses.domain.BalanceState
import com.example.sharedexpenses.ui.theme.SharedExpensesTheme
import com.example.sharedexpenses.ui.theme.Spacing

/**
 * The list row from lo-fi 06 "Recent expenses": white card, bold title, small grey subtitle,
 * bold amount on the right. Used for groups (04), recent expenses (06) and the expense list (08).
 * The whole card is one button; TalkBack reads its texts together.
 *
 * @param onClick null for a row that only shows information (e.g. an activity item, lo-fi 14).
 * @param amount neutral text on the right (an expense total is a price, not a debt). Null = none.
 * @param supporting extra line under the subtitle, e.g. a coloured balance or the sync status.
 */
@Composable
fun ListRowCard(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    amount: String? = null,
    supporting: (@Composable ColumnScope.() -> Unit)? = null,
) {
    RowSurface(onClick, modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = Spacing.minTouch)
                .padding(horizontal = Spacing.m, vertical = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            // weight(1f): the title column takes the free space and wraps, so a long name or
            // 200 % font size pushes text onto more lines instead of squeezing the amount.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                supporting?.invoke(this)
            }
            if (amount != null) Text(amount, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** White card with a thin border; a button only when [onClick] is set. */
@Composable
private fun RowSurface(onClick: (() -> Unit)?, modifier: Modifier, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val color = MaterialTheme.colorScheme.surfaceContainer
    val border = BorderStroke(Spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, border = border, modifier = modifier.fillMaxWidth(), content = content)
    } else {
        Surface(shape = shape, color = color, border = border, modifier = modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Same white card as [ListRowCard], but not clickable: for content that has its own buttons
 * inside, e.g. a settlement with "Remind" and "Mark as received" (lo-fi 12).
 */
@Composable
fun PlainCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(Spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s), content = content)
    }
}

/**
 * Lo-fi 06 navigation rows ("Expenses ›", "3 members ›"): left-aligned text with the chevron on
 * the right, so they read as navigation and not as four competing buttons.
 * [value] is shown under the label (e.g. the coloured balance on the Balances row).
 */
@Composable
fun NavRow(label: String, onClick: () -> Unit, value: (@Composable () -> Unit)? = null) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(Spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = Spacing.minTouch)
                .padding(start = Spacing.l, end = Spacing.s, top = Spacing.m, bottom = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                value?.invoke()
            }
            // Decorative: the row is already announced as a button with its label.
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A radio option where the whole row is the touch target (at least 48 dp high).
 * The RadioButton has onClick = null so the row is one control for TalkBack, with Role.RadioButton.
 * Put the rows inside a parent with Modifier.selectableGroup().
 */
@Composable
fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.minTouch)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Same idea as [RadioRow] for a checkbox. [trailing] is e.g. the person's share "75 DKK". */
@Composable
fun CheckboxRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.minTouch)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyLarge)
    }
}

@PreviewLightDark
@Composable
private fun RowsPreview() {
    SharedExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                ListRowCard("Weekend trip", pluralStringResource(R.plurals.members_count, 3, 3), onClick = {}) { BalanceText(120_00) }
                ListRowCard("Dinner", "Alex paid · 3 people", onClick = {}, amount = "300 DKK") {
                    SyncStatusLabel(SyncStatus.PENDING)
                }
                NavRow(stringResource(R.string.balances_debts), onClick = {}) { BalanceText(-70_00, style = MaterialTheme.typography.bodyMedium) }
                NavRow(stringResource(R.string.group_settings), onClick = {})
                RadioRow("Alex (you)", selected = true, onClick = {})
                CheckboxRow("Sam Lee", checked = true, onCheckedChange = {}, trailing = "75 DKK")
            }
        }
    }
}

@Preview(name = "200 % font, long names", fontScale = 2f, widthDp = 360)
@Composable
private fun RowsLargeFontPreview() {
    SharedExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                ListRowCard(
                    "Summer house in Skagen with the whole extended family",
                    "Maximilian Christoffersen-Johansen paid · 12 people",
                    onClick = {},
                    amount = "12.345,50 DKK",
                ) { SyncStatusLabel(SyncStatus.FAILED) }
                NavRow(stringResource(R.string.balances_debts), onClick = {}) { BalanceLine("You owe 1.234,50 DKK", BalanceState.OWES) }
                CheckboxRow("Maximilian Christoffersen-Johansen", checked = false, onCheckedChange = {}, trailing = "0 DKK")
            }
        }
    }
}
