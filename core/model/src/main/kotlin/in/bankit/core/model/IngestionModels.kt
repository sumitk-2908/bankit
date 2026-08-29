package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ImportSourceType {
    CSV_FILE,
    NOTIFICATION,
    STATEMENT_PDF,
    MANUAL,
}

@Serializable
data class ImportSource(
    val id: String,
    val name: String,
    val type: ImportSourceType,
    val institutionName: String? = null,
    val accountNumberMasked: String? = null,
    val configJson: String? = null,
    val isEnabled: Boolean = true,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
)

@Serializable
enum class ImportSessionStatus {
    IN_PROGRESS,
    COMPLETED,
    ROLLED_BACK,
    FAILED,
}

@Serializable
data class ImportSession(
    val id: String,
    val sourceId: String,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long? = null,
    val status: ImportSessionStatus,
    val fileHash: String? = null,
    val totalRecords: Int = 0,
    val importedCount: Int = 0,
    val duplicateCount: Int = 0,
    val errorCount: Int = 0,
    val parserVersion: Int = 1,
    val errorMessage: String? = null,
)

@Serializable
enum class ImportRecordStatus {
    IMPORTED,
    SKIPPED_DUPLICATE,
    RESOLVED_MERGED,
    FAILED,
}

@Serializable
data class ImportRecord(
    val id: String,
    val sessionId: String,
    val rawRecordId: String,
    val canonicalTransactionId: String? = null,
    val status: ImportRecordStatus,
    val matchReason: String? = null,
    val matchScore: Double = 0.0,
    val fingerprint: String,
)

@Serializable
data class RawRecord(
    val id: String,
    val sessionId: String,
    val sourceType: ImportSourceType,
    val sourceReference: String? = null,
    val rawPayload: String,
    val parserVersion: Int = 1,
    val fingerprint: String,
    val timestampEpochMillis: Long = System.currentTimeMillis(),
)

@Serializable
enum class RuleConditionType {
    DESCRIPTION_CONTAINS,
    DESCRIPTION_EQUALS,
    DESCRIPTION_REGEX,
    AMOUNT_EQUALS,
    AMOUNT_BETWEEN,
    SOURCE_ACCOUNT_EQUALS,
}

@Serializable
data class RuleCondition(
    val type: RuleConditionType,
    val value: String,
    val secondaryValue: String? = null,
)

@Serializable
enum class RuleActionType {
    SET_CATEGORY,
    SET_MERCHANT,
    SET_TRANSACTION_TYPE,
    APPEND_NOTES,
}

@Serializable
data class RuleAction(
    val type: RuleActionType,
    val targetIdOrValue: String,
)

@Serializable
data class Rule(
    val id: String,
    val name: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val conditions: List<RuleCondition> = emptyList(),
    val actions: List<RuleAction> = emptyList(),
)

@Serializable
data class ParsedRecord(
    val rawIndex: Int = 0,
    val timestampEpochMillis: Long,
    val description: String,
    val amount: Money,
    val type: TransactionType,
    val referenceNumber: String? = null,
    val merchantRaw: String? = null,
    val categoryRaw: String? = null,
    val balanceRaw: Money? = null,
    val rawContent: String = "",
)


@Serializable
enum class DuplicateMatchStatus {
    UNIQUE,
    EXACT_MATCH,
    STRONG_FINGERPRINT_MATCH,
    FUZZY_CANDIDATE,
}

@Serializable
data class DuplicateMatchResult(
    val status: DuplicateMatchStatus,
    val matchedTransactionId: String? = null,
    val score: Double = 0.0,
    val reason: String = "",
)

@Serializable
data class ImportCandidate(
    val parsedRecord: ParsedRecord,
    val fingerprint: String,
    val duplicateMatch: DuplicateMatchResult,
    val suggestedCategoryId: String? = null,
    val suggestedMerchantId: String? = null,
    val isSelected: Boolean = true,
    val notes: String? = null,
)

@Serializable
data class CsvColumnMapping(
    val dateColumn: String = "Date",
    val dateFormat: String = "dd/MM/yyyy",
    val descriptionColumn: String = "Narration",
    val amountColumn: String? = null,
    val debitColumn: String? = "Withdrawal Amt.",
    val creditColumn: String? = "Deposit Amt.",
    val referenceColumn: String? = "Chq./Ref.No.",
    val balanceColumn: String? = "Closing Balance",
    val skipHeaderRows: Int = 0,
)
