package com.example.sharedexpenses

import com.example.sharedexpenses.domain.BalanceState
import com.example.sharedexpenses.domain.DebtCalculator
import com.example.sharedexpenses.domain.ExpenseSplit
import com.example.sharedexpenses.domain.balanceStateOf
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceStateTest {

    @Test
    fun positiveBalance_isOwed() {
        assertEquals(BalanceState.OWED, balanceStateOf(120_00))
    }

    @Test
    fun negativeBalance_owes() {
        assertEquals(BalanceState.OWES, balanceStateOf(-70_00))
    }

    @Test
    fun zero_isSettled() {
        assertEquals(BalanceState.SETTLED, balanceStateOf(0))
    }

    @Test
    fun oneOreAboveZero_isOwed() {
        assertEquals(BalanceState.OWED, balanceStateOf(1))
    }

    @Test
    fun oneOreBelowZero_owes() {
        assertEquals(BalanceState.OWES, balanceStateOf(-1))
    }

    @Test
    fun matchesDebtCalculatorSignConvention() {
        // Alex paid 300 for three people: Alex +200, Sam -100, Mia -100.
        val net = DebtCalculator.netBalances(
            listOf(
                ExpenseSplit(
                    payerId = "alex",
                    amountOre = 300_00,
                    shares = mapOf("alex" to 100_00L, "sam" to 100_00L, "mia" to 100_00L),
                )
            )
        )
        assertEquals(BalanceState.OWED, balanceStateOf(net.getValue("alex")))
        assertEquals(BalanceState.OWES, balanceStateOf(net.getValue("sam")))
    }
}
