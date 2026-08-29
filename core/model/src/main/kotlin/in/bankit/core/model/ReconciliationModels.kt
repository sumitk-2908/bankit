package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class BalanceSnapshot(
    val id: String,
    val accountId: String,
    val timestampEpochMillis: Long,
    val balance: Money,
    val notes: String? = null,
    val source: String = "MANUAL",
)

@Serializable
enum class ReconciliationStatus {
    RECONCILED,
    DISCREPANCY,
}

@Serializable
data class ReconciliationSummary(
    val accountId: String,
    val calculatedLedgerBalance: Money,
    val snapshotBalance: Money,
    val discrepancy: Money,
    val isReconciled: Boolean,
    val snapshotTimestampEpochMillis: Long,
)
