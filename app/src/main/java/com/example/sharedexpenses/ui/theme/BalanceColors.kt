package com.example.sharedexpenses.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.sharedexpenses.domain.BalanceState

/**
 * Semantic colour tokens for the current user's balance. Material 3 has no slot for
 * "money owed to me" / "money I owe", so they live here and are provided by [SharedExpensesTheme],
 * with one set of values for light and one for dark. Screens never use the hex values directly.
 */
@Immutable
data class BalanceColors(
    val owedText: Color,
    val owedContainer: Color,
    val owesText: Color,
    val owesContainer: Color,
    val settledText: Color,
    val settledContainer: Color,
)

val LightBalanceColors = BalanceColors(
    owedText = OwedText,
    owedContainer = OwedContainer,
    owesText = OwesText,
    owesContainer = OwesContainer,
    settledText = Grey,
    settledContainer = NeutralContainer,
)

val DarkBalanceColors = BalanceColors(
    owedText = OwedTextDark,
    owedContainer = OwedContainerDark,
    owesText = OwesTextDark,
    owesContainer = OwesContainerDark,
    settledText = GreyDark,
    settledContainer = NeutralContainerDark,
)

/** Static: the values only change when the whole theme changes (light <-> dark). */
val LocalBalanceColors = staticCompositionLocalOf { LightBalanceColors }

/** Read as `MaterialTheme.balanceColors`, next to `MaterialTheme.colorScheme`. */
val MaterialTheme.balanceColors: BalanceColors
    @Composable @ReadOnlyComposable get() = LocalBalanceColors.current

fun BalanceColors.textFor(state: BalanceState): Color = when (state) {
    BalanceState.OWED -> owedText
    BalanceState.OWES -> owesText
    BalanceState.SETTLED -> settledText
}

fun BalanceColors.containerFor(state: BalanceState): Color = when (state) {
    BalanceState.OWED -> owedContainer
    BalanceState.OWES -> owesContainer
    BalanceState.SETTLED -> settledContainer
}
