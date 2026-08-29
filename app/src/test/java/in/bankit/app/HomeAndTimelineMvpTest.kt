package `in`.bankit.app

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.FinanceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAndTimelineMvpTest {
    private val now = System.currentTimeMillis()
    private val dayMillis = 86_400_000L

    private val checking =
        Account(
            id = "acc_chk",
            name = "Salary Account",
            type = AccountType.CHECKING,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money(80_000_00L, CurrencyCode.INR),
            currentBalance = Money(80_000_00L, CurrencyCode.INR),
        )

    private val creditCard =
        Account(
            id = "acc_card",
            name = "Shopping Credit Card",
            type = AccountType.CREDIT_CARD,
            category = AccountCategory.LIABILITY,
            currency = CurrencyCode.INR,
            openingBalance = Money(12_000_00L, CurrencyCode.INR),
            currentBalance = Money(12_000_00L, CurrencyCode.INR),
        )

    private val foodCategory =
        Category(
            id = "cat_food",
            name = "Food & Dining",
            type = CategoryType.EXPENSE,
            icon = "🍔",
            colorHex = "#FF5722",
        )

    private val utilitiesCategory =
        Category(
            id = "cat_util",
            name = "Utilities & Bills",
            type = CategoryType.EXPENSE,
            icon = "💡",
            colorHex = "#2196F3",
        )

    private val salaryCategory =
        Category(
            id = "cat_salary",
            name = "Salary",
            type = CategoryType.INCOME,
            icon = "💼",
            colorHex = "#4CAF50",
        )

    @Test
    fun `home summary correctly aggregates 30-day window and calculates net worth`() {
        val tx1 = createExpense("tx1", "Swiggy Order", 500_00L, now - 2 * dayMillis, foodCategory.id, checking.id)
        val tx2 = createExpense("tx2", "Electricity Bill", 2_500_00L, now - 10 * dayMillis, utilitiesCategory.id, checking.id)
        val tx3 = createIncome("tx3", "August Salary", 75_000_00L, now - 15 * dayMillis, salaryCategory.id, checking.id)
        // Transaction older than 30 days — MUST be excluded from 30-day cashflow totals
        val oldTx = createExpense("tx_old", "Old Purchase", 1_000_00L, now - 45 * dayMillis, foodCategory.id, checking.id)

        val accounts = listOf(checking, creditCard)
        val transactions = listOf(tx1, tx2, tx3, oldTx)

        val summary =
            FinanceEngine.computeSummary(
                accounts = accounts,
                transactions = transactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        // Net Worth = Assets (80k) - Liabilities (12k) = 68k
        assertEquals(68_000_00L, summary.netWorth.minorUnits)
        assertEquals(80_000_00L, summary.totalAssets.minorUnits)
        assertEquals(12_000_00L, summary.totalLiabilities.minorUnits)

        // Monthly Spending = tx1 (500) + tx2 (2500) = 3000 (oldTx excluded)
        assertEquals(3_000_00L, summary.monthlySpending.minorUnits)
        // Monthly Income = tx3 (75000)
        assertEquals(75_000_00L, summary.monthlyIncome.minorUnits)
        // Net Cash Flow = 75k - 3k = 72k
        assertEquals(72_000_00L, summary.netCashFlow.minorUnits)
    }

    @Test
    fun `timeline search query filters across description and notes`() {
        val tx1 =
            createExpense(
                "tx1",
                "Starbucks Coffee",
                350_00L,
                now,
                foodCategory.id,
                checking.id,
                notes = "Meeting with Ravi",
            )
        val tx2 =
            createExpense(
                "tx2",
                "Amazon Prime",
                1_499_00L,
                now,
                utilitiesCategory.id,
                creditCard.id,
                notes = "Annual subscription",
            )
        val tx3 =
            createExpense(
                "tx3",
                "Swiggy Dinner",
                600_00L,
                now,
                foodCategory.id,
                checking.id,
            )

        val list = listOf(tx1, tx2, tx3)

        // Search by description "Starbucks"
        val query1 = "starbucks"
        val results1 =
            list.filter {
                it.description.contains(query1, ignoreCase = true) ||
                    it.notes?.contains(query1, ignoreCase = true) == true
            }
        assertEquals(1, results1.size)
        assertEquals("tx1", results1.first().id)

        // Search by notes "subscription"
        val query2 = "subscription"
        val results2 =
            list.filter {
                it.description.contains(query2, ignoreCase = true) ||
                    it.notes?.contains(query2, ignoreCase = true) == true
            }
        assertEquals(1, results2.size)
        assertEquals("tx2", results2.first().id)

        // Search by non-matching query
        val query3 = "Netflix"
        val results3 =
            list.filter {
                it.description.contains(query3, ignoreCase = true) ||
                    it.notes?.contains(query3, ignoreCase = true) == true
            }
        assertTrue(results3.isEmpty())
    }

    @Test
    fun `timeline category and account filters work independently and combined`() {
        val tx1 = createExpense("tx1", "Swiggy Lunch", 400_00L, now, foodCategory.id, checking.id)
        val tx2 = createExpense("tx2", "Dinner at Social", 1_800_00L, now, foodCategory.id, creditCard.id)
        val tx3 = createExpense("tx3", "Broadband Bill", 1_199_00L, now, utilitiesCategory.id, checking.id)

        val list = listOf(tx1, tx2, tx3)

        // Filter by Category "Food" -> returns tx1, tx2
        val foodResults =
            list.filter {
                it.categoryId == foodCategory.id ||
                    it.splits.any { s -> s.categoryId == foodCategory.id }
            }
        assertEquals(2, foodResults.size)

        // Filter by Account "Credit Card" -> returns tx2
        val cardResults =
            list.filter {
                it.legs.any { leg -> leg.accountId == creditCard.id }
            }
        assertEquals(1, cardResults.size)
        assertEquals("tx2", cardResults.first().id)

        // Filter by BOTH Category "Food" AND Account "Checking" -> returns tx1
        val combined =
            list.filter {
                val matchesCat =
                    it.categoryId == foodCategory.id ||
                        it.splits.any { s -> s.categoryId == foodCategory.id }
                val matchesAcc =
                    it.legs.any { leg -> leg.accountId == checking.id }
                matchesCat && matchesAcc
            }
        assertEquals(1, combined.size)
        assertEquals("tx1", combined.first().id)
    }

    @Test
    fun `budget pacing and progress calculation reflects exact spending against limit`() {
        val budget =
            Budget(
                id = "b_food",
                name = "Monthly Food Budget",
                amount = Money(10_000_00L, CurrencyCode.INR),
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf(foodCategory.id),
            )

        val tx1 =
            createExpense(
                "tx1",
                "Groceries",
                4_000_00L,
                now - 5 * dayMillis,
                foodCategory.id,
                checking.id,
            )
        val tx2 =
            createExpense(
                "tx2",
                "Restaurant",
                3_500_00L,
                now - 2 * dayMillis,
                foodCategory.id,
                checking.id,
            )
        val tx3 =
            createExpense(
                "tx3",
                "Electricity",
                2_000_00L,
                now - 1 * dayMillis,
                utilitiesCategory.id,
                checking.id,
            )

        val progress =
            FinanceEngine.computeBudgetProgress(
                budget = budget,
                transactions = listOf(tx1, tx2, tx3),
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        // Spent = 4,000 + 3,500 = ₹7,500
        assertEquals(7_500_00L, progress.spentAmount.minorUnits)
        // Remaining = 10,000 - 7,500 = ₹2,500
        assertEquals(2_500_00L, progress.remainingAmount.minorUnits)
        // Percentage = 75.0%
        assertEquals(75.0, progress.percentUsed, 0.001)
    }

    @Test
    fun `goal progress calculation measures linked account balance against target`() {
        val goal =
            Goal(
                id = "g_emergency",
                name = "Emergency Fund",
                targetAmount = Money(200_000_00L, CurrencyCode.INR), // ₹2,00,000 target
                currentAmount = Money.zero(CurrencyCode.INR),
                linkedAccountId = checking.id,
                status = GoalStatus.IN_PROGRESS,
            )

        val progress =
            FinanceEngine.computeGoalProgress(
                goal = goal,
                accounts = listOf(checking),
                transactions = emptyList(),
            )

        // Remaining = ₹1,20,000 (Checking balance is ₹80,000)
        assertEquals(120_000_00L, progress.remainingAmount.minorUnits)
        // Percentage = 40.0%
        assertEquals(40.0, progress.progressPercentage, 0.001)
    }

    private fun createExpense(
        id: String,
        desc: String,
        amountMinor: Long,
        timestamp: Long,
        categoryId: String,
        accountId: String,
        notes: String? = null,
    ): Transaction {
        val money = Money(amountMinor, CurrencyCode.INR)
        return Transaction(
            id = id,
            timestampEpochMillis = timestamp,
            description = desc,
            amount = money,
            type = TransactionType.EXPENSE,
            status = TransactionStatus.COMPLETED,
            categoryId = categoryId,
            notes = notes,
            legs =
                listOf(
                    TransactionLeg(
                        id = "leg_$id",
                        transactionId = id,
                        accountId = accountId,
                        amount = money,
                        direction = LegDirection.DEBIT,
                    ),
                ),
        )
    }

    private fun createIncome(
        id: String,
        desc: String,
        amountMinor: Long,
        timestamp: Long,
        categoryId: String,
        accountId: String,
    ): Transaction {
        val money = Money(amountMinor, CurrencyCode.INR)
        return Transaction(
            id = id,
            timestampEpochMillis = timestamp,
            description = desc,
            amount = money,
            type = TransactionType.INCOME,
            status = TransactionStatus.COMPLETED,
            categoryId = categoryId,
            legs =
                listOf(
                    TransactionLeg(
                        id = "leg_$id",
                        transactionId = id,
                        accountId = accountId,
                        amount = money,
                        direction = LegDirection.CREDIT,
                    ),
                ),
        )
    }
}
