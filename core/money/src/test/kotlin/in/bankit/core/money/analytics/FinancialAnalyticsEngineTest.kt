package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FinancialAnalyticsEngineTest {
    private val dayMillis = 24 * 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    @Test
    fun computesMonthlyTrendsCorrectly() {
        val calendar =
            Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.DAY_OF_MONTH, 15)
            }
        val currentMonthTx =
            Transaction(
                id = "t_curr",
                timestampEpochMillis = calendar.timeInMillis,
                description = "Freelance Project",
                amount = Money(10000000L, CurrencyCode.INR), // 100k
                type = TransactionType.INCOME,
                status = TransactionStatus.COMPLETED,
            )

        val expenseTx =
            Transaction(
                id = "t_exp",
                timestampEpochMillis = calendar.timeInMillis + 1000,
                description = "Apartment Rent",
                amount = Money(3000000L, CurrencyCode.INR), // 30k
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
            )

        val trends =
            FinancialAnalyticsEngine.computeMonthlyTrends(
                transactions = listOf(currentMonthTx, expenseTx),
                monthsBack = 3,
                nowEpochMillis = calendar.timeInMillis,
            )

        assertEquals(3, trends.size)
        val currentTrend = trends.last()
        assertEquals(10000000L, currentTrend.totalIncome.minorUnits)
        assertEquals(3000000L, currentTrend.totalExpense.minorUnits)
        assertEquals(7000000L, currentTrend.netSavings.minorUnits)
        assertEquals(70.0, currentTrend.savingsRatePercentage, 0.01)
    }

    @Test
    fun computesBudgetPacingBurnRateAndOverspendProjection() {
        val calendar =
            Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 10) // 10th of month
            }
        val testNow = calendar.timeInMillis

        val budget =
            Budget(
                id = "b1",
                name = "Dining Out",
                amount = Money(1000000L, CurrencyCode.INR), // 10,000 INR
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf("cat_dining"),
            )

        // Spent 8,000 INR in 10 days -> 800 INR/day
        val tx =
            Transaction(
                id = "t_dining",
                timestampEpochMillis = testNow - (2 * dayMillis),
                description = "Dinner with friends",
                amount = Money(800000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
                categoryId = "cat_dining",
            )

        val pacings =
            FinancialAnalyticsEngine.computeBudgetPacings(
                budgets = listOf(budget),
                transactions = listOf(tx),
                currentEpochMillis = testNow,
            )

        assertEquals(1, pacings.size)
        val pacing = pacings[0]
        assertEquals(800000L, pacing.spentAmount.minorUnits)
        assertEquals(80.0, pacing.percentBudgetUsed, 0.1)
        assertTrue(pacing.isPacingAheadOfTarget)
        assertNotNull(pacing.projectedOverspendDayOfMonth)
        assertTrue(pacing.projectedOverspendDayOfMonth!! in 11..15)
    }

    @Test
    fun computesUpcomingPaymentsFromActiveSeriesAndSubscriptions() {
        val series =
            RecurringSeries(
                id = "rec_rent",
                name = "House Rent",
                expectedAmount = Money(2500000L, CurrencyCode.INR),
                nextExpectedDateEpochMillis = now + (3 * dayMillis),
                lastOccurredEpochMillis = now - (27 * dayMillis),
                status = RecurringStatus.ACTIVE,
            )

        val sub =
            Subscription(
                id = "sub_spotify",
                name = "Spotify Premium",
                amount = Money(11900L, CurrencyCode.INR),
                billingCycle = SubscriptionBillingCycle.MONTHLY,
                nextRenewalDateEpochMillis = now + (7 * dayMillis),
                status = SubscriptionStatus.ACTIVE,
            )

        val upcoming =
            FinancialAnalyticsEngine.computeUpcomingPayments(
                recurringSeries = listOf(series),
                subscriptions = listOf(sub),
                horizonDays = 14,
                currentEpochMillis = now,
            )

        assertEquals(2, upcoming.size)
        assertEquals("House Rent", upcoming[0].name)
        assertEquals("Spotify Premium", upcoming[1].name)
    }
}
