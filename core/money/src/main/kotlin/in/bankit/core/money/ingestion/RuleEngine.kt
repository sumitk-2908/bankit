package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.ImportCandidate
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.RuleActionType
import `in`.bankit.core.model.RuleCondition
import `in`.bankit.core.model.RuleConditionType
import `in`.bankit.core.model.TransactionType

object RuleEngine {
    fun applyRules(
        candidate: ImportCandidate,
        rules: List<Rule>,
        targetAccountId: String,
    ): ImportCandidate {
        val enabledRules = rules.filter { it.isEnabled }.sortedByDescending { it.priority }

        var currentCandidate = candidate

        for (rule in enabledRules) {
            if (matchesAllConditions(rule.conditions, currentCandidate.parsedRecord, targetAccountId)) {
                currentCandidate = executeActions(rule, currentCandidate)
            }
        }

        return currentCandidate
    }

    fun matchesAllConditions(
        conditions: List<RuleCondition>,
        record: ParsedRecord,
        targetAccountId: String,
    ): Boolean {
        if (conditions.isEmpty()) return false

        for (condition in conditions) {
            val matches =
                when (condition.type) {
                    RuleConditionType.DESCRIPTION_CONTAINS -> {
                        record.description.contains(condition.value, ignoreCase = true)
                    }
                    RuleConditionType.DESCRIPTION_EQUALS -> {
                        record.description.equals(condition.value, ignoreCase = true)
                    }
                    RuleConditionType.DESCRIPTION_REGEX -> {
                        try {
                            Regex(condition.value, RegexOption.IGNORE_CASE).containsMatchIn(record.description)
                        } catch (_: Exception) {
                            false
                        }
                    }
                    RuleConditionType.AMOUNT_EQUALS -> {
                        val targetMinor = condition.value.toLongOrNull()
                        targetMinor != null && record.amount.minorUnits == targetMinor
                    }
                    RuleConditionType.AMOUNT_BETWEEN -> {
                        val minMinor = condition.value.toLongOrNull() ?: 0L
                        val maxMinor = condition.secondaryValue?.toLongOrNull() ?: Long.MAX_VALUE
                        record.amount.minorUnits in minMinor..maxMinor
                    }
                    RuleConditionType.SOURCE_ACCOUNT_EQUALS -> {
                        targetAccountId == condition.value
                    }
                }

            if (!matches) {
                return false
            }
        }

        return true
    }

    private fun executeActions(
        rule: Rule,
        candidate: ImportCandidate,
    ): ImportCandidate {
        var updatedCandidate = candidate

        for (action in rule.actions) {
            when (action.type) {
                RuleActionType.SET_CATEGORY -> {
                    updatedCandidate = updatedCandidate.copy(suggestedCategoryId = action.targetIdOrValue)
                }
                RuleActionType.SET_MERCHANT -> {
                    updatedCandidate = updatedCandidate.copy(suggestedMerchantId = action.targetIdOrValue)
                }
                RuleActionType.SET_TRANSACTION_TYPE -> {
                    try {
                        val newType = TransactionType.valueOf(action.targetIdOrValue)
                        val updatedRecord = updatedCandidate.parsedRecord.copy(type = newType)
                        updatedCandidate = updatedCandidate.copy(parsedRecord = updatedRecord)
                    } catch (_: Exception) {
                    }
                }
                RuleActionType.APPEND_NOTES -> {
                    val existingNotes = updatedCandidate.notes.orEmpty()
                    val newNotes = if (existingNotes.isBlank()) action.targetIdOrValue else "$existingNotes | ${action.targetIdOrValue}"
                    updatedCandidate = updatedCandidate.copy(notes = newNotes)
                }
            }
        }

        return updatedCandidate
    }
}
