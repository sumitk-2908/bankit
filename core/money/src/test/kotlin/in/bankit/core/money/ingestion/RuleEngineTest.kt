package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.DuplicateMatchResult
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.ImportCandidate
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.RuleAction
import `in`.bankit.core.model.RuleActionType
import `in`.bankit.core.model.RuleCondition
import `in`.bankit.core.model.RuleConditionType
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleEngineTest {
    @Test
    fun appliesMatchingCategoryRule() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = 1756200000000L,
                description = "UPI-SWIGGY-12345 BANGALORE",
                amount = Money(45000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = null,
                rawContent = "UPI-SWIGGY-12345 BANGALORE",
            )

        val candidate =
            ImportCandidate(
                parsedRecord = parsed,
                fingerprint = "fp_123",
                duplicateMatch = DuplicateMatchResult(DuplicateMatchStatus.UNIQUE, reason = "Unique"),
                isSelected = true,
            )

        val rule =
            Rule(
                id = "rule_swiggy",
                name = "Swiggy Rule",
                priority = 10,
                isEnabled = true,
                conditions =
                    listOf(
                        RuleCondition(type = RuleConditionType.DESCRIPTION_CONTAINS, value = "SWIGGY"),
                    ),
                actions =
                    listOf(
                        RuleAction(type = RuleActionType.SET_CATEGORY, targetIdOrValue = "cat_food_dining"),
                        RuleAction(type = RuleActionType.SET_MERCHANT, targetIdOrValue = "Swiggy"),
                    ),
            )

        val enriched = RuleEngine.applyRules(candidate, listOf(rule), "acc_1")

        assertEquals("cat_food_dining", enriched.suggestedCategoryId)
        assertEquals("Swiggy", enriched.suggestedMerchantId)
    }

    @Test
    fun ignoresDisabledRules() {
        val parsed =
            ParsedRecord(
                timestampEpochMillis = 1756200000000L,
                description = "UBER RIDE 987",
                amount = Money(25000L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                referenceNumber = null,
                rawContent = "UBER RIDE 987",
            )

        val candidate =
            ImportCandidate(
                parsedRecord = parsed,
                fingerprint = "fp_456",
                duplicateMatch = DuplicateMatchResult(DuplicateMatchStatus.UNIQUE, reason = "Unique"),
                isSelected = true,
            )

        val disabledRule =
            Rule(
                id = "rule_uber",
                name = "Uber Rule",
                priority = 10,
                isEnabled = false,
                conditions =
                    listOf(
                        RuleCondition(type = RuleConditionType.DESCRIPTION_CONTAINS, value = "UBER"),
                    ),
                actions =
                    listOf(
                        RuleAction(type = RuleActionType.SET_CATEGORY, targetIdOrValue = "cat_transport"),
                    ),
            )

        val enriched = RuleEngine.applyRules(candidate, listOf(disabledRule), "acc_1")

        assertEquals(null, enriched.suggestedCategoryId)
    }
}
