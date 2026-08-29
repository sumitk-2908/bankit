package `in`.bankit.app

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.RuleAction
import `in`.bankit.core.model.RuleActionType
import `in`.bankit.core.model.RuleCondition
import `in`.bankit.core.model.RuleConditionType
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.money.ingestion.BankitCsvParser
import `in`.bankit.core.money.ingestion.CsvAdapterRegistry
import `in`.bankit.core.money.ingestion.DeduplicationEngine
import `in`.bankit.core.money.ingestion.RuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IngestionIntegrationTest {
    private val testAccount =
        Account(
            id = "acc_salary_001",
            name = "HDFC Salary Account",
            type = AccountType.CHECKING,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money(5000000L, CurrencyCode.INR), // ₹50,000
            currentBalance = Money(5000000L, CurrencyCode.INR),
        )

    private val foodRule =
        Rule(
            id = "rule_swiggy",
            name = "Swiggy Categorization",
            priority = 1,
            isEnabled = true,
            conditions =
                listOf(
                    RuleCondition(type = RuleConditionType.DESCRIPTION_CONTAINS, value = "SWIGGY"),
                ),
            actions =
                listOf(
                    RuleAction(type = RuleActionType.SET_CATEGORY, targetIdOrValue = "cat_food"),
                    RuleAction(type = RuleActionType.SET_MERCHANT, targetIdOrValue = "Swiggy"),
                ),
        )

    @Test
    fun fullCsvIngestionPipelineWithRulesAndDeduplication() {
        val rawCsv =
            """
            Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
            25/08/2026,UPI-SWIGGY-423456789012,423456789012,25/08/2026,450.00,,45200.00
            26/08/2026,SALARY CREDIT FROM ACME CORP,SAL987654,26/08/2026,,75000.00,120200.00
            """.trimIndent()

        // 1. Safe parsing
        val rows = BankitCsvParser.parse(rawCsv)
        assertEquals(3, rows.size)

        // 2. Adapter selection & normalization
        val adapter = CsvAdapterRegistry.detectAdapter(rows)
        val parsedRecords = adapter.parse(rows, testAccount)
        assertEquals(2, parsedRecords.size)

        // 3. Deduplication against empty state
        val existingFingerprints = emptySet<String>()
        val existingTransactions = emptyList<Transaction>()

        val candidate1 =
            DeduplicationEngine.evaluateRecord(
                parsed = parsedRecords[0],
                targetAccountId = testAccount.id,
                existingTransactions = existingTransactions,
                existingFingerprints = existingFingerprints,
            )
        val candidate2 =
            DeduplicationEngine.evaluateRecord(
                parsed = parsedRecords[1],
                targetAccountId = testAccount.id,
                existingTransactions = existingTransactions,
                existingFingerprints = existingFingerprints,
            )

        assertEquals(DuplicateMatchStatus.UNIQUE, candidate1.duplicateMatch.status)
        assertEquals(DuplicateMatchStatus.UNIQUE, candidate2.duplicateMatch.status)
        assertTrue(candidate1.isSelected)
        assertTrue(candidate2.isSelected)

        // 4. Rule Engine application
        val enriched1 = RuleEngine.applyRules(candidate1, listOf(foodRule), testAccount.id)
        val enriched2 = RuleEngine.applyRules(candidate2, listOf(foodRule), testAccount.id)

        assertEquals("cat_food", enriched1.suggestedCategoryId)
        assertEquals("Swiggy", enriched1.suggestedMerchantId)
        assertEquals(null, enriched2.suggestedCategoryId)

        // 5. Ingestion to Canonical Transaction conversion
        val tx1 =
            Transaction(
                id = "tx_001",
                timestampEpochMillis = enriched1.parsedRecord.timestampEpochMillis,
                description = enriched1.parsedRecord.description,
                amount = enriched1.parsedRecord.amount,
                type = enriched1.parsedRecord.type,
                status = TransactionStatus.COMPLETED,
                categoryId = enriched1.suggestedCategoryId,
                merchantId = enriched1.suggestedMerchantId,
                legs =
                    listOf(
                        TransactionLeg(
                            id = "leg_001",
                            transactionId = "tx_001",
                            accountId = testAccount.id,
                            amount = enriched1.parsedRecord.amount,
                            direction = LegDirection.DEBIT,
                        ),
                    ),
            )

        assertEquals(45000L, tx1.amount.minorUnits)
        assertEquals(LegDirection.DEBIT, tx1.legs.first().direction)

        // 6. Deduplication on Second Pass with existing tx1
        val secondPassCandidate1 =
            DeduplicationEngine.evaluateRecord(
                parsed = parsedRecords[0],
                targetAccountId = testAccount.id,
                existingTransactions = listOf(tx1),
                existingFingerprints = setOf(enriched1.fingerprint),
            )

        assertEquals(DuplicateMatchStatus.STRONG_FINGERPRINT_MATCH, secondPassCandidate1.duplicateMatch.status)
        assertFalse(secondPassCandidate1.isSelected)
    }
}
