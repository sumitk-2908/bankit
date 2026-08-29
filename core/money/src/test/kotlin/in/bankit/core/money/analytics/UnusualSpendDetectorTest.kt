package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.InsightType
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnusualSpendDetectorTest {
    private val dayMillis = 24 * 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    @Test
    fun flagsUnusualMerchantExpenseOutlier() {
        val history =
            listOf(
                Transaction(
                    "t1",
                    now - 20 * dayMillis,
                    "Starbucks Coffee",
                    Money(35000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Starbucks",
                ),
                Transaction(
                    "t2",
                    now - 15 * dayMillis,
                    "Starbucks Coffee",
                    Money(38000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Starbucks",
                ),
                Transaction(
                    "t3",
                    now - 10 * dayMillis,
                    "Starbucks Coffee",
                    Money(34000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Starbucks",
                ),
                Transaction(
                    "t4",
                    now - 5 * dayMillis,
                    "Starbucks Coffee",
                    Money(36000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Starbucks",
                ),
            )

        // Unusual huge transaction: 3500 INR vs normal 350 INR
        val outlierTx =
            Transaction(
                "t_outlier",
                now - 1 * dayMillis,
                "Starbucks Coffee",
                Money(350000L, CurrencyCode.INR),
                TransactionType.EXPENSE,
                TransactionStatus.COMPLETED,
                merchantId = "Starbucks",
            )

        val insights =
            UnusualSpendDetector.detectUnusualSpend(
                transactions = history + outlierTx,
                recentPeriodStartEpochMillis = now - (7 * dayMillis),
            )

        assertEquals(1, insights.size)
        val insight = insights[0]
        assertEquals(InsightType.UNUSUAL_SPEND, insight.type)
        assertEquals("t_outlier", insight.targetEntityId)
        assertTrue(insight.message.contains("higher than your typical"))
        assertTrue(insight.basis.deviationMultiplier >= 8.0)
    }

    @Test
    fun doesNotFlagNormalVarianceWithinTolerance() {
        val txs =
            listOf(
                Transaction(
                    "t1",
                    now - 20 * dayMillis,
                    "Groceries Mart",
                    Money(150000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Groceries",
                ),
                Transaction(
                    "t2",
                    now - 15 * dayMillis,
                    "Groceries Mart",
                    Money(180000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Groceries",
                ),
                Transaction(
                    "t3",
                    now - 10 * dayMillis,
                    "Groceries Mart",
                    Money(160000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Groceries",
                ),
                Transaction(
                    "t4",
                    now - 1 * dayMillis,
                    "Groceries Mart",
                    Money(175000L, CurrencyCode.INR),
                    TransactionType.EXPENSE,
                    TransactionStatus.COMPLETED,
                    merchantId = "Groceries",
                ),
            )

        val insights =
            UnusualSpendDetector.detectUnusualSpend(
                transactions = txs,
                recentPeriodStartEpochMillis = now - (7 * dayMillis),
            )

        assertTrue(insights.isEmpty())
    }
}
