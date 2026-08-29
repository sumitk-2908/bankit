package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringDetectorTest {
    private val dayMillis = 24 * 60 * 60 * 1000L
    private val baseEpoch = 1756000000000L

    @Test
    fun detectsMonthlyCadenceAndSubscriptionCandidate() {
        val txs =
            listOf(
                Transaction(
                    id = "tx_1",
                    timestampEpochMillis = baseEpoch,
                    description = "Netflix Subscription IN",
                    amount = Money(64900L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_2",
                    timestampEpochMillis = baseEpoch + (30 * dayMillis),
                    description = "Netflix Subscription IN",
                    amount = Money(64900L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_3",
                    timestampEpochMillis = baseEpoch + (60 * dayMillis),
                    description = "Netflix Subscription IN",
                    amount = Money(64900L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
            )

        val candidates = RecurringDetector.detectRecurringCandidates(txs)
        assertEquals(1, candidates.size)
        val netflix = candidates[0]
        assertEquals(Cadence.MONTHLY, netflix.cadence)
        assertEquals(64900L, netflix.expectedAmount.minorUnits)
        assertTrue(netflix.confidenceScore > 0.85)

        val subs = RecurringDetector.detectSubscriptionCandidates(txs)
        assertEquals(1, subs.size)
        assertTrue(subs[0].name.contains("Netflix", ignoreCase = true))
    }

    @Test
    fun detectsWeeklyCadenceWithMinorAmountJitter() {
        val txs =
            listOf(
                Transaction(
                    id = "tx_w1",
                    timestampEpochMillis = baseEpoch,
                    description = "Organic Milk Delivery",
                    amount = Money(35000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_w2",
                    timestampEpochMillis = baseEpoch + (7 * dayMillis),
                    description = "Organic Milk Delivery",
                    amount = Money(36000L, CurrencyCode.INR), // small jitter
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_w3",
                    timestampEpochMillis = baseEpoch + (14 * dayMillis),
                    description = "Organic Milk Delivery",
                    amount = Money(35000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_w4",
                    timestampEpochMillis = baseEpoch + (21 * dayMillis),
                    description = "Organic Milk Delivery",
                    amount = Money(35000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
            )

        val candidates = RecurringDetector.detectRecurringCandidates(txs)
        assertEquals(1, candidates.size)
        val milk = candidates[0]
        assertEquals(Cadence.WEEKLY, milk.cadence)
        assertEquals(35000L, milk.expectedAmount.minorUnits)
        assertTrue(milk.confidenceScore >= 0.80)
    }

    @Test
    fun ignoresIrregularNonRecurringSpending() {
        val txs =
            listOf(
                Transaction(
                    id = "tx_irr1",
                    timestampEpochMillis = baseEpoch,
                    description = "Amazon Shopping",
                    amount = Money(150000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_irr2",
                    timestampEpochMillis = baseEpoch + (4 * dayMillis),
                    description = "Amazon Shopping",
                    amount = Money(45000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
                Transaction(
                    id = "tx_irr3",
                    timestampEpochMillis = baseEpoch + (45 * dayMillis),
                    description = "Amazon Shopping",
                    amount = Money(899000L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                ),
            )

        val candidates = RecurringDetector.detectRecurringCandidates(txs)
        assertTrue(candidates.isEmpty())
    }
}
