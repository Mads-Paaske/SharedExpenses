package com.example.sharedexpenses.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.example.sharedexpenses.R
import com.example.sharedexpenses.domain.BalanceState
import com.example.sharedexpenses.domain.balanceStateOf
import com.example.sharedexpenses.ui.formatDkk
import com.example.sharedexpenses.ui.theme.SharedExpensesTheme
import com.example.sharedexpenses.ui.theme.Spacing
import com.example.sharedexpenses.ui.theme.balanceColors
import com.example.sharedexpenses.ui.theme.containerFor
import com.example.sharedexpenses.ui.theme.textFor

/** "You are owed 120 DKK" / "You owe 20 DKK" / "You are settled up". */
@Composable
fun balanceText(balanceOre: Long): String = when (balanceStateOf(balanceOre)) {
    BalanceState.OWED -> stringResource(R.string.you_are_owed, formatDkk(balanceOre))
    BalanceState.OWES -> stringResource(R.string.you_owe, formatDkk(balanceOre))
    BalanceState.SETTLED -> stringResource(R.string.settled_up)
}

/**
 * Icon next to the words, so the state is never shown by colour alone:
 * arrow down = money is coming to you, arrow up = money goes out from you, tick = settled.
 */
fun balanceIcon(state: BalanceState): ImageVector = when (state) {
    BalanceState.OWED -> Icons.Filled.KeyboardArrowDown
    BalanceState.OWES -> Icons.Filled.KeyboardArrowUp
    BalanceState.SETTLED -> Icons.Filled.Check
}

/**
 * One coloured balance line with its icon. Use this when the words are not simply "my balance",
 * e.g. "You owe 0 DKK" on lo-fi 12 (state SETTLED, so it is neutral) or "Sam owes you 70 DKK".
 */
@Composable
fun BalanceLine(text: String, state: BalanceState, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge) {
    val color = MaterialTheme.balanceColors.textFor(state)
    // The icon follows the text size, so it grows with the user's font scale.
    val iconSize = with(LocalDensity.current) { style.fontSize.toDp() }
    // Top: when the text wraps (long names, large font) the icon stays next to the first line.
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // Decorative: the words already say it, so TalkBack does not read the icon.
        Icon(balanceIcon(state), contentDescription = null, tint = color, modifier = Modifier.size(iconSize * 1.2f))
        Text(text, style = style, color = color)
    }
}

/** The current user's balance, coloured by [balanceStateOf]. */
@Composable
fun BalanceText(balanceOre: Long, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge) {
    BalanceLine(balanceText(balanceOre), balanceStateOf(balanceOre), modifier, style)
}

/**
 * Card for "my balance" (lo-fi 04 "Across your groups", 06 "Your balance", 12 "Your position").
 * Replaces the light blue info card for balances only: green when owed, orange when I owe,
 * neutral grey when settled. Cards about anything else stay light blue ([InfoCard]).
 */
@Composable
fun BalanceCard(title: String, state: BalanceState, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.balanceColors.containerFor(state),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun BalanceCardSamples() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            listOf(120_00L, -70_00L, 0L).forEach { ore ->
                BalanceCard(title = stringResource(R.string.your_balance), state = balanceStateOf(ore)) { BalanceText(ore) }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun BalanceCardPreview() {
    SharedExpensesTheme { BalanceCardSamples() }
}

@Preview(name = "200 % font", fontScale = 2f, widthDp = 360)
@Composable
private fun BalanceCardLargeFontPreview() {
    SharedExpensesTheme { BalanceCardSamples() }
}
