package `in`.bankit.app

import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.InsightBasis
import `in`.bankit.core.model.InsightSeverity
import `in`.bankit.core.model.InsightType
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.analytics.FinancialAnalyticsEngine
import `in`.bankit.core.money.analytics.RecurringDetector
import `in`.bankit.core.money.analytics.UnusualSpendDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AnalyticsIntegrationTest {
    @Test
    fun `test recurring cadence discovery on simulated periodic bills`() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        // Create 4 monthly broadband bills spaced ~30 days apart
        val transactions =
            listOf(
                createExpenseTx("tx1", "Airtel Broadband", 119900L, now - (90 * dayMillis)),
                createExpenseTx("tx2", "Airtel Broadband", 119900L, now - (60 * dayMillis)),
                createExpenseTx("tx3", "Airtel Broadband", 119900L, now - (30 * dayMillis)),
                createExpenseTx("tx4", "Airtel Broadband", 119900L, now),
            )

        val candidates =
            RecurringDetector.detectRecurringCandidates(
                transactions = transactions,
                existingSeries = emptyList(),
            )

        assertEquals(1, candidates.size)
        val candidate = candidates.first()
        assertEquals(Cadence.MONTHLY, candidate.cadence)
        assertEquals(119900L, candidate.expectedAmount.minorUnits)
        assertTrue(candidate.confidenceScore >= 0.8)
    }

    @Test
    fun `test unusual spend anomaly detection outputs transparent mathematical basis`() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        // 6 baseline Uber rides at ~300 Rs
        val history =
            listOf(
                createExpenseTx("u1", "Uber", 28000L, now - (40 * dayMillis), merchantId = "Uber"),
                createExpenseTx("u2", "Uber", 31000L, now - (32 * dayMillis), merchantId = "Uber"),
                createExpenseTx("u3", "Uber", 29500L, now - (25 * dayMillis), merchantId = "Uber"),
                createExpenseTx("u4", "Uber", 30500L, now - (18 * dayMillis), merchantId = "Uber"),
                createExpenseTx("u5", "Uber", 32000L, now - (10 * dayMillis), merchantId = "Uber"),
                createExpenseTx("u6", "Uber", 29000L, now - (5 * dayMillis), merchantId = "Uber"),
            )

        // Anomaly ride: 1,850 Rs
        val anomalyRide = createExpenseTx("u7", "Uber", 185000L, now, merchantId = "Uber")
        val allRides = history + anomalyRide

        val insights = UnusualSpendDetector.detectUnusualSpend(allRides)
        assertEquals(1, insights.size)

        val insight = insights.first()
        assertEquals(InsightType.UNUSUAL_SPEND, insight.type)

        // Check explainability basis
        assertNotNull(insight.basis)
        assertEquals("Median Absolute Deviation (MAD)", insight.basis.metricName)
        assertTrue(insight.basis.formulaDescription.contains("Robust Z-score"))
        assertEquals(6, insight.basis.sampleSize)
        assertTrue(insight.basis.contributingTransactionIds.contains("u7"))
    }

    @Test
    fun `test multi-month trends and budget pacing calculations`() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        val calendar =
            Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 15) // Mid month
            }
        val midMonth = calendar.timeInMillis

        val txs =
            listOf(
                createIncomeTx("inc1", "Salary", 10000000L, midMonth - (10 * dayMillis)), // 100,000 Rs
                createExpenseTx("exp1", "Groceries", 2500000L, midMonth - (5 * dayMillis), categoryId = "cat_groceries"), // 25,000 Rs
                createExpenseTx("exp2", "Dining", 500000L, midMonth - (2 * dayMillis), categoryId = "cat_dining"), // 5,000 Rs
            )

        val trends = FinancialAnalyticsEngine.computeMonthlyTrends(txs, monthsBack = 2, nowEpochMillis = midMonth)
        assertTrue(trends.isNotEmpty())
        val currentTrend = trends.last()
        assertEquals(10000000L, currentTrend.totalIncome.minorUnits)
        assertEquals(3000000L, currentTrend.totalExpense.minorUnits)
        assertEquals(7000000L, currentTrend.netSavings.minorUnits)
        assertEquals(70.0, currentTrend.savingsRatePercentage, 0.01)

        // Test budget pacing
        val budget =
            Budget(
                id = "b1",
                name = "Groceries Budget",
                amount = Money(4000000L, CurrencyCode.INR), // 40,000 Rs
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf("cat_groceries"),
                rolloverEnabled = false,
            )

        val pacings = FinancialAnalyticsEngine.computeBudgetPacings(listOf(budget), txs, currentEpochMillis = midMonth)
        assertEquals(1, pacings.size)
        val pacing = pacings.first()
        assertEquals("b1", pacing.budgetId)
        assertEquals(2500000L, pacing.spentAmount.minorUnits)
        assertTrue(pacing.burnRatePerDay.minorUnits > 0)
    }

    @Test
    fun `test encrypted backup preserves recurring series, subscriptions and insights`() {
        val crypto = BackupCryptoService()
        val passphrase = "test-secret-vault-passphrase"

        val series =
            RecurringSeries(
                id = "rec_1",
                name = "Rent Payment",
                cadence = Cadence.MONTHLY,
                expectedAmount = Money(2500000L, CurrencyCode.INR),
                nextExpectedDateEpochMillis = 1700000000000L,
                lastOccurredEpochMillis = 1697400000000L,
                status = RecurringStatus.ACTIVE,
                intervalDays = 30,
            )

        val subscription =
            Subscription(
                id = "sub_1",
                name = "Spotify Premium",
                billingCycle = SubscriptionBillingCycle.MONTHLY,
                amount = Money(11900L, CurrencyCode.INR),
                nextRenewalDateEpochMillis = 1700000000000L,
                status = SubscriptionStatus.ACTIVE,
                reminderDaysBefore = 3,
            )

        val insight =
            FinancialInsight(
                id = "ins_1",
                type = InsightType.SUBSCRIPTION_CANDIDATE,
                title = "New Subscription",
                message = "Spotify discovered",
                explanation = "Recurring monthly payments",
                basis = InsightBasis("RecurringDetector", "Interval analysis"),
                severity = InsightSeverity.INFO,
                confidenceScore = 0.95,
                isDismissed = false,
                createdAtEpochMillis = 1700000000000L,
            )

        val payload =
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = 6,
                recurringSeries = listOf(series),
                subscriptions = listOf(subscription),
                insights = listOf(insight),
            )

        val encryptedEnvelope = crypto.encrypt(payload, passphrase)
        val decryptedPayload = crypto.decrypt(encryptedEnvelope, passphrase)

        assertEquals(1, decryptedPayload.recurringSeries.size)
        assertEquals("Rent Payment", decryptedPayload.recurringSeries.first().name)
        assertEquals(Cadence.MONTHLY, decryptedPayload.recurringSeries.first().cadence)

        assertEquals(1, decryptedPayload.subscriptions.size)
        assertEquals("Spotify Premium", decryptedPayload.subscriptions.first().name)
        assertEquals(
            11900L,
            decryptedPayload.subscriptions
                .first()
                .amount.minorUnits,
        )

        assertEquals(1, decryptedPayload.insights.size)
        assertEquals("ins_1", decryptedPayload.insights.first().id)
        assertEquals(
            "RecurringDetector",
            decryptedPayload.insights
                .first()
                .basis.metricName,
        )
    }

    private fun createExpenseTx(
        id: String,
        desc: String,
        minor: Long,
        timestamp: Long,
        categoryId: String? = null,
        merchantId: String? = null,
    ): Transaction =
        Transaction(
            id = id,
            description = desc,
            amount = Money(minor, CurrencyCode.INR),
            type = TransactionType.EXPENSE,
            categoryId = categoryId,
            merchantId = merchantId,
            timestampEpochMillis = timestamp,
            status = TransactionStatus.COMPLETED,
            legs =
                listOf(
                    TransactionLeg("leg_$id", id, "acc_primary", Money(minor, CurrencyCode.INR), LegDirection.DEBIT),
                ),
        )

    private fun createIncomeTx(
        id: String,
        desc: String,
        minor: Long,
        timestamp: Long,
    ): Transaction =
        Transaction(
            id = id,
            description = desc,
            amount = Money(minor, CurrencyCode.INR),
            type = TransactionType.INCOME,
            timestampEpochMillis = timestamp,
            status = TransactionStatus.COMPLETED,
            legs =
                listOf(
                    TransactionLeg("leg_$id", id, "acc_primary", Money(minor, CurrencyCode.INR), LegDirection.CREDIT),
                ),
        )
}
