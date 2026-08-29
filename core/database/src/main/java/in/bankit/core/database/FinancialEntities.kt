package `in`.bankit.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["name"])],
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val category: String,
    val currency: String,
    val openingBalanceMinor: Long,
    val currentBalanceMinor: Long,
    val isArchived: Boolean = false,
    val institutionName: String? = null,
    val colorHex: String? = null,
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"])],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val icon: String,
    val colorHex: String,
    val isSystem: Boolean = false,
    val parentCategoryId: String? = null,
)

@Entity(
    tableName = "merchants",
    indices = [Index(value = ["canonicalName"])],
)
data class MerchantEntity(
    @PrimaryKey val id: String,
    val canonicalName: String,
    val defaultCategoryId: String? = null,
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestampEpochMillis"]),
        Index(value = ["categoryId"]),
        Index(value = ["merchantId"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val timestampEpochMillis: Long,
    val description: String,
    val amountMinor: Long,
    val currency: String,
    val type: String,
    val status: String,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val notes: String? = null,
)

@Entity(
    tableName = "transaction_legs",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["accountId"]),
    ],
)
data class TransactionLegEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val accountId: String,
    val amountMinor: Long,
    val currency: String,
    val direction: String,
)

@Entity(
    tableName = "transaction_splits",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["categoryId"]),
    ],
)
data class TransactionSplitEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val notes: String? = null,
    val goalId: String? = null,
)

@Entity(
    tableName = "transaction_links",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceTransactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetTransactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sourceTransactionId"]),
        Index(value = ["targetTransactionId"]),
    ],
)
data class TransactionLinkEntity(
    @PrimaryKey val id: String,
    val sourceTransactionId: String,
    val targetTransactionId: String,
    val linkType: String,
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["name"])],
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val period: String,
    val categoryIdsJson: String,
    val accountIdsJson: String,
    val startDateEpochMillis: Long? = null,
    val endDateEpochMillis: Long? = null,
    val rolloverEnabled: Boolean = false,
)

@Entity(
    tableName = "goals",
    indices = [Index(value = ["name"])],
)
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmountMinor: Long,
    val currentAmountMinor: Long,
    val currency: String,
    val targetDateEpochMillis: Long? = null,
    val linkedAccountId: String? = null,
    val linkedCategoryId: String? = null,
    val status: String,
    val notes: String? = null,
)

@Entity(
    tableName = "balance_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["timestampEpochMillis"]),
    ],
)
data class BalanceSnapshotEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val timestampEpochMillis: Long,
    val balanceMinor: Long,
    val currency: String,
    val notes: String? = null,
    val source: String = "MANUAL",
)

@Entity(
    tableName = "import_sources",
    indices = [Index(value = ["name"])],
)
data class ImportSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val institutionName: String? = null,
    val accountNumberMasked: String? = null,
    val configJson: String? = null,
    val isEnabled: Boolean = true,
    val createdAtEpochMillis: Long,
)

@Entity(
    tableName = "import_sessions",
    indices = [
        Index(value = ["startedAtEpochMillis"]),
        Index(value = ["sourceId"]),
    ],
)
data class ImportSessionEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long? = null,
    val status: String,
    val fileHash: String? = null,
    val totalRecords: Int = 0,
    val importedCount: Int = 0,
    val duplicateCount: Int = 0,
    val errorCount: Int = 0,
    val parserVersion: Int = 1,
    val errorMessage: String? = null,
)

@Entity(
    tableName = "raw_records",
    foreignKeys = [
        ForeignKey(
            entity = ImportSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["fingerprint"]),
    ],
)
data class RawRecordEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val sourceType: String,
    val sourceReference: String? = null,
    val rawPayload: String,
    val parserVersion: Int = 1,
    val fingerprint: String,
    val timestampEpochMillis: Long,
)

@Entity(
    tableName = "import_records",
    foreignKeys = [
        ForeignKey(
            entity = ImportSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["fingerprint"]),
        Index(value = ["canonicalTransactionId"]),
    ],
)
data class ImportRecordEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val rawRecordId: String,
    val canonicalTransactionId: String? = null,
    val status: String,
    val matchReason: String? = null,
    val matchScore: Double = 0.0,
    val fingerprint: String,
)

@Entity(
    tableName = "rules",
    indices = [Index(value = ["priority"])],
)
data class RuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val conditionsJson: String,
    val actionsJson: String,
)

@Entity(
    tableName = "recurring_series",
    indices = [
        Index(value = ["name"]),
        Index(value = ["status"]),
        Index(value = ["nextExpectedDateEpochMillis"]),
    ],
)
data class RecurringSeriesEntity(
    @PrimaryKey val id: String,
    val name: String,
    val cadence: String,
    val expectedAmountMinor: Long,
    val currency: String,
    val toleranceDays: Int = 3,
    val toleranceMinor: Long = 0L,
    val nextExpectedDateEpochMillis: Long,
    val lastOccurredEpochMillis: Long,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val accountId: String? = null,
    val status: String,
    val confidenceScore: Double = 0.8,
    val notes: String? = null,
    val intervalDays: Int = 30,
    val occurrenceCount: Int = 2,
)

@Entity(
    tableName = "subscriptions",
    indices = [
        Index(value = ["name"]),
        Index(value = ["status"]),
        Index(value = ["nextRenewalDateEpochMillis"]),
    ],
)
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val merchantId: String? = null,
    val accountId: String? = null,
    val categoryId: String? = null,
    val billingCycle: String,
    val amountMinor: Long,
    val currency: String,
    val nextRenewalDateEpochMillis: Long,
    val status: String,
    val confidenceScore: Double = 0.9,
    val reminderDaysBefore: Int = 2,
    val notes: String? = null,
)

@Entity(
    tableName = "insight_states",
    indices = [
        Index(value = ["type"]),
        Index(value = ["isDismissed"]),
        Index(value = ["createdAtEpochMillis"]),
    ],
)
data class InsightStateEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val message: String,
    val explanation: String,
    val basisJson: String,
    val severity: String,
    val confidenceScore: Double,
    val isDismissed: Boolean = false,
    val isActioned: Boolean = false,
    val createdAtEpochMillis: Long,
    val targetEntityId: String? = null,
    val actionLabel: String? = null,
)

@Entity(
    tableName = "analytics_cache",
    indices = [
        Index(value = ["periodKey"]),
        Index(value = ["currency"]),
    ],
)
data class AnalyticsCacheEntity(
    @PrimaryKey val cacheKey: String, // e.g. "monthly_2026_08_INR"
    val periodKey: String,
    val currency: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netSavingsMinor: Long,
    val savingsRate: Double,
    val categoryTotalsJson: String,
    val merchantTotalsJson: String,
    val transactionCount: Int,
    val calculatedAtEpochMillis: Long,
)

@Entity(
    tableName = "consent_artifacts",
    indices = [
        Index(value = ["consentHandle"]),
        Index(value = ["status"]),
        Index(value = ["fipId"]),
    ],
)
data class ConsentArtifactEntity(
    @PrimaryKey val id: String,
    val consentHandle: String,
    val providerId: String,
    val fipId: String,
    val institutionName: String,
    val accountNumberMasked: String? = null,
    val status: String,
    val dataRangeStartEpochMillis: Long,
    val dataRangeEndEpochMillis: Long,
    val expireEpochMillis: Long,
    val frequencyUnit: String,
    val frequencyValue: Int,
    val purposeText: String,
    val fetchType: String,
    val createdAtEpochMillis: Long,
    val revokedAtEpochMillis: Long? = null,
    val signature: String? = null,
)

@Entity(
    tableName = "sync_devices",
    indices = [
        Index(value = ["publicKeyHex"]),
        Index(value = ["isRevoked"]),
    ],
)
data class SyncDeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val publicKeyHex: String,
    val enrolledAtEpochMillis: Long,
    val lastSeenEpochMillis: Long,
    val isRevoked: Boolean = false,
    val trustState: String = "TRUSTED",
)

@Entity(
    tableName = "sync_changes",
    indices = [
        Index(value = ["changeSeq"]),
        Index(value = ["entityType", "entityId"]),
        Index(value = ["isAcknowledged"]),
    ],
)
data class SyncChangeEntity(
    @PrimaryKey val id: String,
    val changeSeq: Long,
    val entityType: String,
    val entityId: String,
    val operationType: String,
    val encryptedPayload: String,
    val nonceHex: String,
    val authTagHex: String,
    val deviceId: String,
    val createdEpochMillis: Long,
    val isAcknowledged: Boolean = false,
)

@Entity(
    tableName = "sync_tombstones",
    indices = [
        Index(value = ["entityType", "entityId"]),
        Index(value = ["syncSeq"]),
    ],
)
data class SyncTombstoneEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val deletedAtEpochMillis: Long,
    val deviceId: String,
    val syncSeq: Long,
)

@Entity(
    tableName = "sync_conflicts",
    indices = [
        Index(value = ["status"]),
        Index(value = ["entityType", "entityId"]),
        Index(value = ["detectedAtEpochMillis"]),
    ],
)
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val localChangeId: String,
    val remoteChangeId: String,
    val conflictType: String,
    val localStateJson: String,
    val remoteStateJson: String,
    val status: String = "PENDING",
    val detectedAtEpochMillis: Long,
    val resolvedAtEpochMillis: Long? = null,
    val resolutionChoice: String? = null,
)

