package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupKdfParams(
    val saltBase64: String,
    val memoryCostKb: Int = 65536, // 64 MB
    val iterations: Int = 3,
    val parallelism: Int = 4,
)

@Serializable
data class BackupEnvelope(
    val version: Int = 1,
    val kdfParams: BackupKdfParams,
    val ivBase64: String,
    val ciphertextBase64: String,
    val authTagBase64: String,
)

@Serializable
data class BackupPayload(
    val exportedAtEpochMillis: Long,
    val schemaVersion: Int,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val merchants: List<Merchant> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val balanceSnapshots: List<BalanceSnapshot> = emptyList(),
    val transactionLinks: List<TransactionLink> = emptyList(),
    val rules: List<Rule> = emptyList(),
    val recurringSeries: List<RecurringSeries> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val insights: List<FinancialInsight> = emptyList(),
)
