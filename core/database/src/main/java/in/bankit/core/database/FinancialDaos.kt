package `in`.bankit.core.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId",
    )
    val legs: List<TransactionLegEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId",
    )
    val splits: List<TransactionSplitEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "sourceTransactionId",
    )
    val links: List<TransactionLinkEntity>,
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY name ASC")
    fun getActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY name ASC")
    fun getAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY name ASC")
    suspend fun getActiveAccountsSync(): List<AccountEntity>

    @Query("SELECT * FROM accounts ORDER BY name ASC")
    suspend fun getAllAccountsSync(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccountById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET currentBalanceMinor = :newBalanceMinor WHERE id = :id")
    suspend fun updateBalance(
        id: String,
        newBalanceMinor: Long,
    )

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id AND isSystem = 0")
    suspend fun delete(id: String)
}

@Dao
interface MerchantDao {
    @Query("SELECT * FROM merchants ORDER BY canonicalName ASC")
    fun getAllMerchants(): Flow<List<MerchantEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(merchant: MerchantEntity)
}

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestampEpochMillis DESC")
    fun getTransactionsWithDetails(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query(
        "SELECT * FROM transactions WHERE timestampEpochMillis BETWEEN :startEpochMillis AND :endEpochMillis " +
            "ORDER BY timestampEpochMillis DESC",
    )
    fun getTransactionsInRange(
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query(
        "SELECT * FROM transactions WHERE description LIKE '%' || :query || '%' " +
            "OR notes LIKE '%' || :query || '%' ORDER BY timestampEpochMillis DESC",
    )
    fun searchTransactions(query: String): Flow<List<TransactionWithDetails>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLegs(legs: List<TransactionLegEntity>)

    @Query("SELECT * FROM transaction_legs WHERE transactionId = :transactionId")
    suspend fun getLegsForTransaction(transactionId: String): List<TransactionLegEntity>

    @Query("DELETE FROM transaction_legs WHERE transactionId = :transactionId")
    suspend fun deleteLegsForTransaction(transactionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<TransactionSplitEntity>)

    @Query("DELETE FROM transaction_splits WHERE transactionId = :transactionId")
    suspend fun deleteSplitsForTransaction(transactionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<TransactionLinkEntity>)

    @Query("DELETE FROM transaction_links WHERE sourceTransactionId = :transactionId")
    suspend fun deleteLinksForTransaction(transactionId: String)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Transaction
    suspend fun insertTransactionWithDetails(
        tx: TransactionEntity,
        legs: List<TransactionLegEntity>,
        splits: List<TransactionSplitEntity> = emptyList(),
        links: List<TransactionLinkEntity> = emptyList(),
    ) {
        insertTransaction(tx)
        deleteLegsForTransaction(tx.id)
        if (legs.isNotEmpty()) {
            insertLegs(legs)
        }
        deleteSplitsForTransaction(tx.id)
        if (splits.isNotEmpty()) {
            insertSplits(splits)
        }
        deleteLinksForTransaction(tx.id)
        if (links.isNotEmpty()) {
            insertLinks(links)
        }
    }
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY name ASC")
    fun getAllBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getBudgetById(id: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity)

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY name ASC")
    fun getAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getGoalById(id: String): GoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity)

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("UPDATE goals SET currentAmountMinor = :currentAmountMinor WHERE id = :id")
    suspend fun updateCurrentAmount(
        id: String,
        currentAmountMinor: Long,
    )

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface BalanceSnapshotDao {
    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId ORDER BY timestampEpochMillis DESC")
    fun getSnapshotsForAccount(accountId: String): Flow<List<BalanceSnapshotEntity>>

    @Query("SELECT * FROM balance_snapshots ORDER BY timestampEpochMillis DESC")
    fun getAllSnapshots(): Flow<List<BalanceSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: BalanceSnapshotEntity)

    @Query("DELETE FROM balance_snapshots WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TransactionLinkDao {
    @Query("SELECT * FROM transaction_links WHERE sourceTransactionId = :txId OR targetTransactionId = :txId")
    fun getLinksForTransaction(txId: String): Flow<List<TransactionLinkEntity>>

    @Query("SELECT * FROM transaction_links")
    fun getAllLinks(): Flow<List<TransactionLinkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(link: TransactionLinkEntity)

    @Query("DELETE FROM transaction_links WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ImportDao {
    @Query("SELECT * FROM import_sources ORDER BY name ASC")
    fun getAllSources(): Flow<List<ImportSourceEntity>>

    @Query("SELECT * FROM import_sources ORDER BY name ASC")
    suspend fun getAllSourcesSync(): List<ImportSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: ImportSourceEntity)

    @Query("SELECT * FROM import_sessions ORDER BY startedAtEpochMillis DESC")
    fun getAllSessions(): Flow<List<ImportSessionEntity>>

    @Query("SELECT * FROM import_sessions WHERE id = :id")
    suspend fun getSessionById(id: String): ImportSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ImportSessionEntity)

    @Update
    suspend fun updateSession(session: ImportSessionEntity)

    @Query("DELETE FROM import_sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawRecord(record: RawRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawRecords(records: List<RawRecordEntity>)

    @Query("SELECT * FROM raw_records WHERE sessionId = :sessionId")
    suspend fun getRawRecordsForSession(sessionId: String): List<RawRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: ImportRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportRecords(records: List<ImportRecordEntity>)

    @Query("SELECT * FROM import_records WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun getRecordByFingerprint(fingerprint: String): ImportRecordEntity?

    @Query("SELECT * FROM import_records WHERE sessionId = :sessionId")
    suspend fun getImportRecordsForSession(sessionId: String): List<ImportRecordEntity>

    @Query("SELECT * FROM import_records WHERE sessionId = :sessionId")
    fun getImportRecordsBySessionFlow(sessionId: String): Flow<List<ImportRecordEntity>>

    @Query("SELECT fingerprint FROM import_records")
    suspend fun getAllImportFingerprints(): List<String>

    @Query("DELETE FROM import_records WHERE sessionId = :sessionId")
    suspend fun deleteImportRecordsForSession(sessionId: String)

    @Query("DELETE FROM raw_records WHERE sessionId = :sessionId")
    suspend fun deleteRawRecordsForSession(sessionId: String)
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY priority DESC, name ASC")
    fun getAllRules(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules WHERE isEnabled = 1 ORDER BY priority DESC")
    suspend fun getActiveRulesList(): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE id = :id")
    suspend fun getRuleById(id: String): RuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RuleEntity)

    @Update
    suspend fun update(rule: RuleEntity)

    @Query("DELETE FROM rules WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface RecurringSeriesDao {
    @Query("SELECT * FROM recurring_series ORDER BY status ASC, name ASC")
    fun getAllSeries(): Flow<List<RecurringSeriesEntity>>

    @Query("SELECT * FROM recurring_series WHERE status = 'ACTIVE' ORDER BY nextExpectedDateEpochMillis ASC")
    fun getActiveSeries(): Flow<List<RecurringSeriesEntity>>

    @Query("SELECT * FROM recurring_series WHERE status = 'CANDIDATE' ORDER BY confidenceScore DESC")
    fun getCandidateSeries(): Flow<List<RecurringSeriesEntity>>

    @Query("SELECT * FROM recurring_series WHERE id = :id")
    suspend fun getSeriesById(id: String): RecurringSeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(series: RecurringSeriesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(seriesList: List<RecurringSeriesEntity>)

    @Update
    suspend fun update(series: RecurringSeriesEntity)

    @Query("UPDATE recurring_series SET status = :status WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
    )

    @Query("DELETE FROM recurring_series WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY status ASC, name ASC")
    fun getAllSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE status = 'ACTIVE' ORDER BY nextRenewalDateEpochMillis ASC")
    fun getActiveSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE status = 'CANDIDATE' ORDER BY confidenceScore DESC")
    fun getCandidateSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getSubscriptionById(id: String): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sub: SubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(subs: List<SubscriptionEntity>)

    @Update
    suspend fun update(sub: SubscriptionEntity)

    @Query("UPDATE subscriptions SET status = :status WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
    )

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface InsightDao {
    @Query("SELECT * FROM insight_states WHERE isDismissed = 0 ORDER BY createdAtEpochMillis DESC")
    fun getActiveInsights(): Flow<List<InsightStateEntity>>

    @Query("SELECT * FROM insight_states ORDER BY createdAtEpochMillis DESC")
    fun getAllInsights(): Flow<List<InsightStateEntity>>

    @Query("SELECT id FROM insight_states WHERE isDismissed = 1")
    suspend fun getDismissedInsightIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(insight: InsightStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(insights: List<InsightStateEntity>)

    @Query("UPDATE insight_states SET isDismissed = 1 WHERE id = :id")
    suspend fun dismissInsight(id: String)

    @Query("UPDATE insight_states SET isActioned = 1 WHERE id = :id")
    suspend fun markInsightActioned(id: String)

    @Query("DELETE FROM insight_states WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AnalyticsCacheDao {
    @Query("SELECT * FROM analytics_cache WHERE cacheKey = :cacheKey")
    suspend fun getCache(cacheKey: String): AnalyticsCacheEntity?

    @Query("SELECT * FROM analytics_cache WHERE periodKey = :periodKey AND currency = :currency")
    suspend fun getCacheByPeriod(
        periodKey: String,
        currency: String,
    ): AnalyticsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(cache: AnalyticsCacheEntity)

    @Query("DELETE FROM analytics_cache WHERE cacheKey = :cacheKey")
    suspend fun deleteCache(cacheKey: String)

    @Query("DELETE FROM analytics_cache")
    suspend fun clearAllCache()
}

@Dao
interface ConsentArtifactDao {
    @Query("SELECT * FROM consent_artifacts ORDER BY createdAtEpochMillis DESC")
    fun getAllConsents(): Flow<List<ConsentArtifactEntity>>

    @Query("SELECT * FROM consent_artifacts WHERE status = 'ACTIVE' ORDER BY createdAtEpochMillis DESC")
    fun getActiveConsents(): Flow<List<ConsentArtifactEntity>>

    @Query("SELECT * FROM consent_artifacts WHERE id = :id")
    suspend fun getConsentById(id: String): ConsentArtifactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(consent: ConsentArtifactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(consents: List<ConsentArtifactEntity>)

    @Update
    suspend fun update(consent: ConsentArtifactEntity)

    @Query("UPDATE consent_artifacts SET status = 'REVOKED', revokedAtEpochMillis = :revokedAtEpochMillis WHERE id = :id")
    suspend fun revokeConsent(
        id: String,
        revokedAtEpochMillis: Long,
    )

    @Query("UPDATE consent_artifacts SET status = :status WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
    )

    @Query("DELETE FROM consent_artifacts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SyncDeviceDao {
    @Query("SELECT * FROM sync_devices ORDER BY enrolledAtEpochMillis DESC")
    fun getAllDevices(): Flow<List<SyncDeviceEntity>>

    @Query("SELECT * FROM sync_devices WHERE isRevoked = 0 ORDER BY lastSeenEpochMillis DESC")
    fun getActiveDevices(): Flow<List<SyncDeviceEntity>>

    @Query("SELECT * FROM sync_devices WHERE deviceId = :deviceId")
    suspend fun getDeviceById(deviceId: String): SyncDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: SyncDeviceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(devices: List<SyncDeviceEntity>)

    @Update
    suspend fun update(device: SyncDeviceEntity)

    @Query("UPDATE sync_devices SET lastSeenEpochMillis = :lastSeenEpochMillis WHERE deviceId = :deviceId")
    suspend fun updateLastSeen(
        deviceId: String,
        lastSeenEpochMillis: Long,
    )

    @Query("UPDATE sync_devices SET isRevoked = 1, trustState = 'UNTRUSTED' WHERE deviceId = :deviceId")
    suspend fun revokeDevice(deviceId: String)

    @Query("DELETE FROM sync_devices WHERE deviceId = :deviceId")
    suspend fun delete(deviceId: String)
}

@Dao
interface SyncChangeDao {
    @Query("SELECT * FROM sync_changes WHERE isAcknowledged = 0 ORDER BY changeSeq ASC")
    fun getUnacknowledgedChanges(): Flow<List<SyncChangeEntity>>

    @Query("SELECT * FROM sync_changes WHERE changeSeq > :changeSeq ORDER BY changeSeq ASC")
    suspend fun getChangesAfterSeq(changeSeq: Long): List<SyncChangeEntity>

    @Query("SELECT MAX(changeSeq) FROM sync_changes")
    suspend fun getLatestChangeSeq(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(change: SyncChangeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(changes: List<SyncChangeEntity>)

    @Query("UPDATE sync_changes SET isAcknowledged = 1 WHERE id IN (:ids)")
    suspend fun acknowledgeChanges(ids: List<String>)

    @Query("DELETE FROM sync_changes WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM sync_changes WHERE isAcknowledged = 1 AND createdEpochMillis < :beforeEpochMillis")
    suspend fun clearAcknowledgedChanges(beforeEpochMillis: Long)
}

@Dao
interface SyncTombstoneDao {
    @Query("SELECT * FROM sync_tombstones ORDER BY syncSeq ASC")
    fun getAllTombstones(): Flow<List<SyncTombstoneEntity>>

    @Query("SELECT * FROM sync_tombstones WHERE syncSeq > :syncSeq ORDER BY syncSeq ASC")
    suspend fun getTombstonesAfterSeq(syncSeq: Long): List<SyncTombstoneEntity>

    @Query("SELECT MAX(syncSeq) FROM sync_tombstones")
    suspend fun getLatestTombstoneSeq(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tombstone: SyncTombstoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tombstones: List<SyncTombstoneEntity>)

    @Query("SELECT COUNT(*) FROM sync_tombstones WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun isTombstoned(
        entityType: String,
        entityId: String,
    ): Int

    @Query("DELETE FROM sync_tombstones WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts WHERE status = 'PENDING' ORDER BY detectedAtEpochMillis DESC")
    fun getPendingConflicts(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts ORDER BY detectedAtEpochMillis DESC")
    fun getAllConflicts(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id")
    suspend fun getConflictById(id: String): SyncConflictEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conflict: SyncConflictEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(conflicts: List<SyncConflictEntity>)

    @Query(
        "UPDATE sync_conflicts SET status = :status, resolvedAtEpochMillis = :resolvedAtEpochMillis, " +
            "resolutionChoice = :resolutionChoice WHERE id = :id",
    )
    suspend fun resolveConflict(
        id: String,
        status: String,
        resolvedAtEpochMillis: Long,
        resolutionChoice: String,
    )

    @Query("DELETE FROM sync_conflicts WHERE id = :id")
    suspend fun delete(id: String)
}
