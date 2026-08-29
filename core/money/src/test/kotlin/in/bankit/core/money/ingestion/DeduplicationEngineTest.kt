package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeduplicationEngineTest {
    private val now = 1756200000000L // arbitrary fixed epoch

    @Test
    fun detectsExistingFingerprintDuplicate() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = now,
                description = "UPI-SWIGGY-12345",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = "12345",
                rawContent = "25/08/2026,UPI-SWIGGY-12345,12345,450.00",
            )

        val fp =
            TransactionFingerprinter.computeFingerprint(
                accountId = "acc_1",
                timestampEpochMillis = now,
                amountMinor = 45000L,
                currencyCode = "INR",
                type = "EXPENSE",
                referenceNumber = "12345",
                description = "UPI-SWIGGY-12345",
            )

        val candidate =
            DeduplicationEngine.evaluateRecord(
                parsed = parsed,
                targetAccountId = "acc_1",
                existingTransactions = emptyList(),
                existingFingerprints = setOf(fp),
            )

        assertEquals(DuplicateMatchStatus.STRONG_FINGERPRINT_MATCH, candidate.duplicateMatch.status)
        assertFalse(candidate.isSelected)
    }

    @Test
    fun detectsExactTransactionDuplicate() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = now,
                description = "SWIGGY BANGALORE",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = null,
                rawContent = "25/08/2026,SWIGGY BANGALORE,450.00",
            )

        val existingTx =
            Transaction(
                id = "tx_123",
                timestampEpochMillis = now,
                description = "SWIGGY BANGALORE",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
            )

        val candidate =
            DeduplicationEngine.evaluateRecord(
                parsed = parsed,
                targetAccountId = "acc_1",
                existingTransactions = listOf(existingTx),
                existingFingerprints = emptySet(),
            )

        assertEquals(DuplicateMatchStatus.STRONG_FINGERPRINT_MATCH, candidate.duplicateMatch.status)
        assertFalse(candidate.isSelected)
    }

    @Test
    fun detectsFuzzyCandidateWithinTwoDays() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = now + (3600 * 1000L * 12), // 12 hours later
                description = "SWIGGY FOOD DELIVERY ONLINE",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = null,
                rawContent = "SWIGGY FOOD DELIVERY ONLINE",
            )

        val existingTx =
            Transaction(
                id = "tx_456",
                timestampEpochMillis = now,
                description = "SWIGGY FOOD DELIVERY",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
            )

        val candidate =
            DeduplicationEngine.evaluateRecord(
                parsed = parsed,
                targetAccountId = "acc_1",
                existingTransactions = listOf(existingTx),
                existingFingerprints = emptySet(),
            )

        assertEquals(DuplicateMatchStatus.FUZZY_CANDIDATE, candidate.duplicateMatch.status)
        assertTrue(candidate.duplicateMatch.score > 0.70)
        assertFalse(candidate.isSelected)
    }

    @Test
    fun marksUniqueTransactionAsSelected() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = now,
                description = "UBER TRIP BLR",
                amount = Money(25000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = null,
                rawContent = "UBER TRIP BLR",
            )

        val candidate =
            DeduplicationEngine.evaluateRecord(
                parsed = parsed,
                targetAccountId = "acc_1",
                existingTransactions = emptyList(),
                existingFingerprints = emptySet(),
            )

        assertEquals(DuplicateMatchStatus.UNIQUE, candidate.duplicateMatch.status)
        assertTrue(candidate.isSelected)
    }
}
