package `in`.bankit.core.money

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceEngineTest {
    @Test
    fun computeSummary_calculatesAssetsLiabilitiesAndCashFlow() {
        val checking =
            Account(
                id = "acc_checking",
                name = "SBI Checking",
                type = AccountType.CHECKING,
                category = AccountCategory.ASSET,
                currency = CurrencyCode.INR,
                openingBalance = Money(50000_00L, CurrencyCode.INR), // ₹50,000.00
                currentBalance = Money(50000_00L, CurrencyCode.INR),
            )

        val creditCard =
            Account(
                id = "acc_cc",
                name = "HDFC Card",
                type = AccountType.CREDIT_CARD,
                category = AccountCategory.LIABILITY,
                currency = CurrencyCode.INR,
                openingBalance = Money(15000_00L, CurrencyCode.INR), // ₹15,000.00
                currentBalance = Money(15000_00L, CurrencyCode.INR),
            )

        val transactions =
            listOf(
                Transaction(
                    id = "tx_salary",
                    timestampEpochMillis = 1000L,
                    description = "Salary",
                    amount = Money(80000_00L, CurrencyCode.INR),
                    type = TransactionType.INCOME,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_rent",
                    timestampEpochMillis = 2000L,
                    description = "Rent Payment",
                    amount = Money(25000_00L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_transfer",
                    timestampEpochMillis = 3000L,
                    description = "Card Payoff",
                    amount = Money(10000_00L, CurrencyCode.INR),
                    type = TransactionType.CARD_PAYMENT,
                    status = TransactionStatus.COMPLETED,
                ),
            )

        val summary =
            FinanceEngine.computeSummary(
                accounts = listOf(checking, creditCard),
                transactions = transactions,
                periodStartEpochMillis = 0L,
                periodEndEpochMillis = 5000L,
                currency = CurrencyCode.INR,
            )

        assertEquals(50000_00L, summary.totalAssets.minorUnits)
        assertEquals(15000_00L, summary.totalLiabilities.minorUnits)
        assertEquals(35000_00L, summary.netWorth.minorUnits)
        assertEquals(80000_00L, summary.monthlyIncome.minorUnits)
        assertEquals(25000_00L, summary.monthlySpending.minorUnits)
        assertEquals(55000_00L, summary.netCashFlow.minorUnits)
        assertEquals(68.75, summary.savingsRatePercentage, 0.01)
    }

    @Test
    fun computeAccountBalance_updatesAssetAndLiabilityCorrectly() {
        val checking =
            Account(
                id = "acc_1",
                name = "Bank",
                type = AccountType.CHECKING,
                category = AccountCategory.ASSET,
                openingBalance = Money(1000_00L, CurrencyCode.INR),
            )

        val tx1 =
            Transaction(
                id = "tx1",
                timestampEpochMillis = 100L,
                description = "Expense",
                amount = Money(200_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                legs =
                    listOf(
                        TransactionLeg("leg1", "tx1", "acc_1", Money(200_00L, CurrencyCode.INR), LegDirection.DEBIT),
                    ),
            )

        val tx2 =
            Transaction(
                id = "tx2",
                timestampEpochMillis = 200L,
                description = "Income",
                amount = Money(500_00L, CurrencyCode.INR),
                type = TransactionType.INCOME,
                legs =
                    listOf(
                        TransactionLeg("leg2", "tx2", "acc_1", Money(500_00L, CurrencyCode.INR), LegDirection.CREDIT),
                    ),
            )

        val updatedBalance = FinanceEngine.computeAccountBalance(checking, listOf(tx1, tx2))
        assertEquals(1300_00L, updatedBalance.minorUnits)
    }

    @Test
    fun splitIntegrity_validatesExactSum() {
        val validTx =
            Transaction(
                id = "tx_split",
                timestampEpochMillis = 1000L,
                description = "Supermarket",
                amount = Money(100_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                splits =
                    listOf(
                        TransactionSplit("sp1", "tx_split", Money(60_00L, CurrencyCode.INR), "cat_groceries"),
                        TransactionSplit("sp2", "tx_split", Money(40_00L, CurrencyCode.INR), "cat_household"),
                    ),
            )
        assertTrue(FinanceEngine.validateSplitIntegrity(validTx))

        val invalidTx =
            validTx.copy(
                splits =
                    listOf(
                        TransactionSplit("sp1", "tx_split", Money(60_00L, CurrencyCode.INR), "cat_groceries"),
                        TransactionSplit("sp2", "tx_split", Money(30_00L, CurrencyCode.INR), "cat_household"),
                    ),
            )
        assertFalse(FinanceEngine.validateSplitIntegrity(invalidTx))
    }

    @Test
    fun categorySpending_allocatesSplitsCorrectly() {
        val tx =
            Transaction(
                id = "tx_split",
                timestampEpochMillis = 1000L,
                description = "Supermarket",
                amount = Money(100_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                splits =
                    listOf(
                        TransactionSplit("sp1", "tx_split", Money(70_00L, CurrencyCode.INR), "cat_food"),
                        TransactionSplit("sp2", "tx_split", Money(30_00L, CurrencyCode.INR), "cat_tech"),
                    ),
            )

        val spending = FinanceEngine.computeCategorySpending(listOf(tx), 0L, 2000L, CurrencyCode.INR)
        assertEquals(70_00L, spending["cat_food"]?.minorUnits)
        assertEquals(30_00L, spending["cat_tech"]?.minorUnits)
    }

    @Test
    fun refund_netsAgainstSpendingInReportingPeriod() {
        val expenseTx =
            Transaction(
                id = "tx_shoe",
                timestampEpochMillis = 1000L,
                description = "Running Shoes",
                amount = Money(5000_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
            )

        val refundTx =
            Transaction(
                id = "tx_shoe_refund",
                timestampEpochMillis = 2000L,
                description = "Partial Refund for Shoes",
                amount = Money(1500_00L, CurrencyCode.INR),
                type = TransactionType.INCOME,
                links =
                    listOf(
                        TransactionLink("link_ref", "tx_shoe_refund", "tx_shoe", TransactionLinkType.REFUND_OF),
                    ),
            )

        val summary =
            FinanceEngine.computeSummary(
                accounts = emptyList(),
                transactions = listOf(expenseTx, refundTx),
                periodStartEpochMillis = 0L,
                periodEndEpochMillis = 3000L,
                currency = CurrencyCode.INR,
            )

        // Spending should be 5000 - 1500 = 3500, income should be 0 (refund is not new income)
        assertEquals(3500_00L, summary.monthlySpending.minorUnits)
        assertEquals(0L, summary.monthlyIncome.minorUnits)
    }

    @Test
    fun reversal_omitsReversedTransactionFromSummary() {
        val badTx =
            Transaction(
                id = "tx_bad",
                timestampEpochMillis = 1000L,
                description = "Accidental charge",
                amount = Money(2000_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
            )

        val reversalTx =
            Transaction(
                id = "tx_reversal",
                timestampEpochMillis = 1500L,
                description = "Reversal of accidental charge",
                amount = Money(2000_00L, CurrencyCode.INR),
                type = TransactionType.INCOME,
                links =
                    listOf(
                        TransactionLink("link_rev", "tx_reversal", "tx_bad", TransactionLinkType.REVERSAL_OF),
                    ),
            )

        val summary =
            FinanceEngine.computeSummary(
                accounts = emptyList(),
                transactions = listOf(badTx, reversalTx),
                periodStartEpochMillis = 0L,
                periodEndEpochMillis = 2000L,
                currency = CurrencyCode.INR,
            )

        assertEquals(0L, summary.monthlySpending.minorUnits)
    }

    @Test
    fun computeBudgetProgress_computesSpentAndRemainingWithSplits() {
        val budget =
            Budget(
                id = "b_groceries",
                name = "Groceries Budget",
                amount = Money(10000_00L, CurrencyCode.INR),
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf("cat_groceries"),
            )

        val directExpense =
            Transaction(
                id = "tx_direct",
                timestampEpochMillis = 1000L,
                description = "Grocery store",
                amount = Money(3000_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                categoryId = "cat_groceries",
            )

        val splitExpense =
            Transaction(
                id = "tx_hypermarket",
                timestampEpochMillis = 2000L,
                description = "Hypermarket total",
                amount = Money(5000_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                splits =
                    listOf(
                        TransactionSplit("sp1", "tx_hypermarket", Money(2500_00L, CurrencyCode.INR), "cat_groceries"),
                        TransactionSplit("sp2", "tx_hypermarket", Money(2500_00L, CurrencyCode.INR), "cat_clothes"),
                    ),
            )

        val progress =
            FinanceEngine.computeBudgetProgress(
                budget = budget,
                transactions = listOf(directExpense, splitExpense),
                periodStartEpochMillis = 0L,
                periodEndEpochMillis = 5000L,
            )

        // 3000 + 2500 = 5500 spent
        assertEquals(5500_00L, progress.spentAmount.minorUnits)
        assertEquals(4500_00L, progress.remainingAmount.minorUnits)
        assertEquals(55.0, progress.percentUsed, 0.01)
        assertFalse(progress.isOverBudget)
        assertEquals(2, progress.contributingTransactionCount)
    }

    @Test
    fun computeGoalProgress_calculatesProgressAndMonthlyContribution() {
        val goal =
            Goal(
                id = "g_emergency",
                name = "Emergency Fund",
                targetAmount = Money(100000_00L, CurrencyCode.INR),
                currentAmount = Money(40000_00L, CurrencyCode.INR),
                targetDateEpochMillis = System.currentTimeMillis() + (90L * 24 * 60 * 60 * 1000), // ~3 months away
                status = GoalStatus.IN_PROGRESS,
            )

        val progress =
            FinanceEngine.computeGoalProgress(
                goal = goal,
                accounts = emptyList(),
                transactions = emptyList(),
            )

        assertEquals(40.0, progress.progressPercentage, 0.01)
        assertEquals(60000_00L, progress.remainingAmount.minorUnits)
        assertNotNull(progress.projectedMonthlyContributionNeeded)
        assertTrue(progress.projectedMonthlyContributionNeeded!!.minorUnits > 0)
    }

    @Test
    fun computeReconciliation_matchesOrDetectsDiscrepancy() {
        val account =
            Account(
                id = "acc_sbi",
                name = "SBI Savings",
                type = AccountType.SAVINGS,
                category = AccountCategory.ASSET,
                openingBalance = Money(10000_00L, CurrencyCode.INR),
            )

        val tx =
            Transaction(
                id = "tx1",
                timestampEpochMillis = 1000L,
                description = "Coffee",
                amount = Money(200_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                legs =
                    listOf(
                        TransactionLeg("leg1", "tx1", "acc_sbi", Money(200_00L, CurrencyCode.INR), LegDirection.DEBIT),
                    ),
            )

        // Snapshot matching calculated balance ₹9,800
        val matchSnapshot =
            BalanceSnapshot(
                id = "snap_1",
                accountId = "acc_sbi",
                timestampEpochMillis = 2000L,
                balance = Money(9800_00L, CurrencyCode.INR),
            )

        val reconMatch = FinanceEngine.computeReconciliation(account, listOf(tx), matchSnapshot)
        assertTrue(reconMatch.isReconciled)
        assertEquals(0L, reconMatch.discrepancy.minorUnits)

        // Snapshot with discrepancy ₹9,500 (difference of ₹300)
        val diffSnapshot = matchSnapshot.copy(balance = Money(9500_00L, CurrencyCode.INR))
        val reconDiff = FinanceEngine.computeReconciliation(account, listOf(tx), diffSnapshot)
        assertFalse(reconDiff.isReconciled)
        assertEquals(300_00L, reconDiff.discrepancy.minorUnits)
    }
}
