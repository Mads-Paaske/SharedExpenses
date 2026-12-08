package com.example.sharedexpenses.domain

/**
 * How the current user stands, seen from their side. Every screen that shows "my" balance
 * picks its colour, icon and words from this one value, so the rule lives in one place.
 */
enum class BalanceState {
    /** Others owe me money. */
    OWED,

    /** I owe others money. */
    OWES,

    /** Nobody owes anybody. */
    SETTLED,
}

/**
 * The rule: positive = owed, negative = owes, zero = settled.
 * Same sign convention as [DebtCalculator.netBalances]. Money is whole øre, so 1 øre already counts.
 */
fun balanceStateOf(balanceOre: Long): BalanceState = when {
    balanceOre > 0 -> BalanceState.OWED
    balanceOre < 0 -> BalanceState.OWES
    else -> BalanceState.SETTLED
}
