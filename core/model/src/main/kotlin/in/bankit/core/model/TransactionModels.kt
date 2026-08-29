package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
    CARD_PAYMENT,
    CASH_WITHDRAWAL,
}

@Serializable
enum class TransactionStatus {
    COMPLETED,
    PENDING,
    RECONCILED,
}

@Serializable
enum class LegDirection {
    DEBIT,
    CREDIT,
}

@Serializable
data class TransactionLeg(
    val id: String,
    val transactionId: String,
    val accountId: String,
    val amount: Money,
    val direction: LegDirection,
)

@Serializable
data class TransactionSplit(
    val id: String,
    val transactionId: String,
    val amount: Money,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val notes: String? = null,
    val goalId: String? = null,
)

@Serializable
enum class TransactionLinkType {
    REFUND_OF,
    REVERSAL_OF,
    TRANSFER_PAIR,
    CARD_PAYMENT_PAIR,
    WITHDRAWAL_CASH_PAIR,
    DUPLICATE_OF,
}

@Serializable
data class TransactionLink(
    val id: String,
    val sourceTransactionId: String,
    val targetTransactionId: String,
    val linkType: TransactionLinkType,
)

@Serializable
data class Transaction(
    val id: String,
    val timestampEpochMillis: Long,
    val description: String,
    val amount: Money,
    val type: TransactionType,
    val status: TransactionStatus = TransactionStatus.COMPLETED,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val notes: String? = null,
    val legs: List<TransactionLeg> = emptyList(),
    val splits: List<TransactionSplit> = emptyList(),
    val links: List<TransactionLink> = emptyList(),
)
