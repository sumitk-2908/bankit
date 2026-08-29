package `in`.bankit.core.database

import androidx.room.withTransaction
import `in`.bankit.core.model.AaFetchResponse
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.ImportRecord
import `in`.bankit.core.model.ImportRecordStatus
import `in`.bankit.core.model.ImportSession
import `in`.bankit.core.model.ImportSessionStatus
import `in`.bankit.core.model.ImportSourceType
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Merchant
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RawRecord
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.SyncChange
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import `in`.bankit.core.model.SyncTombstone
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class FinanceRepository(
    private val databaseProvider: () -> BankitDatabase?,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun requireDb(): BankitDatabase =
        databaseProvider()
            ?: error("Vault database is locked or not available")

    fun getActiveAccounts(): Flow<List<Account>> =
        requireDb()
            .accountDao()
            .getActiveAccounts()
            .map { list -> list.map { it.toDomain() } }

    fun getAllAccounts(): Flow<List<Account>> =
        requireDb()
            .accountDao()
            .getAllAccounts()
            .map { list -> list.map { it.toDomain() } }

    suspend fun getAccount(id: String): Account? =
        requireDb()
            .accountDao()
            .getAccountById(id)
            ?.toDomain()

    suspend fun createAccount(account: Account) {
        val db = requireDb()
        db.accountDao().insert(account.toEntity())
    }

    suspend fun updateAccount(account: Account) {
        val db = requireDb()
        db.accountDao().update(account.toEntity())
    }

    suspend fun deleteAccount(id: String) {
        val db = requireDb()
        db.accountDao().delete(id)
    }

    fun getCategories(): Flow<List<Category>> =
        requireDb()
            .categoryDao()
            .getAllCategories()
            .map { list -> list.map { it.toDomain() } }

    suspend fun createCategory(category: Category) {
        val db = requireDb()
        db.categoryDao().insert(category.toEntity())
    }

    suspend fun deleteCategory(id: String) {
        val db = requireDb()
        db.categoryDao().delete(id)
    }

    fun getMerchants(): Flow<List<Merchant>> =
        requireDb()
            .merchantDao()
            .getAllMerchants()
            .map { list -> list.map { it.toDomain() } }

    suspend fun createMerchant(merchant: Merchant) {
        val db = requireDb()
        db.merchantDao().insert(merchant.toEntity())
    }

    fun getTransactions(): Flow<List<Transaction>> =
        requireDb()
            .transactionDao()
            .getTransactionsWithDetails()
            .map { list -> list.map { it.toDomain() } }

    fun getTransactionsInRange(
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): Flow<List<Transaction>> =
        requireDb()
            .transactionDao()
            .getTransactionsInRange(startEpochMillis, endEpochMillis)
            .map { list -> list.map { it.toDomain() } }

    fun searchTransactions(query: String): Flow<List<Transaction>> =
        requireDb()
            .transactionDao()
            .searchTransactions(query)
            .map { list -> list.map { it.toDomain() } }

    suspend fun addTransaction(transaction: Transaction) {
        val db = requireDb()
        db.withTransaction {
            val txEntity = transaction.toEntity()
            val legsEntities = transaction.legs.map { it.toEntity() }
            val splitsEntities = transaction.splits.map { it.toEntity() }
            val linksEntities = transaction.links.map { it.toEntity() }

            db.transactionDao().insertTransactionWithDetails(
                tx = txEntity,
                legs = legsEntities,
                splits = splitsEntities,
                links = linksEntities,
            )
            db.analyticsCacheDao().clearAllCache()

            // Update affected account balances
            for (leg in transaction.legs) {
                val acc = db.accountDao().getAccountById(leg.accountId)
                if (acc != null) {
                    val currentBal = acc.currentBalanceMinor
                    val newBal =
                        when (AccountCategory.valueOf(acc.category)) {
                            AccountCategory.ASSET -> {
                                if (leg.direction == LegDirection.DEBIT) {
                                    currentBal - leg.amount.minorUnits
                                } else {
                                    currentBal + leg.amount.minorUnits
                                }
                            }
                            AccountCategory.LIABILITY -> {
                                if (leg.direction == LegDirection.DEBIT) {
                                    currentBal + leg.amount.minorUnits
                                } else {
                                    currentBal - leg.amount.minorUnits
                                }
                            }
                        }
                    db.accountDao().updateBalance(acc.id, newBal)
                }
            }
        }
    }

    suspend fun deleteTransaction(id: String) {
        val db = requireDb()
        db.withTransaction {
            val tx = db.transactionDao().getTransactionById(id)
            if (tx != null) {
                val legs = db.transactionDao().getLegsForTransaction(id)
                for (leg in legs) {
                    val acc = db.accountDao().getAccountById(leg.accountId)
                    if (acc != null) {
                        val currentBal = acc.currentBalanceMinor
                        val isDebit = leg.direction == LegDirection.DEBIT.name
                        val newBal =
                            when (AccountCategory.valueOf(acc.category)) {
                                AccountCategory.ASSET -> {
                                    if (isDebit) {
                                        currentBal + leg.amountMinor
                                    } else {
                                        currentBal - leg.amountMinor
                                    }
                                }
                                AccountCategory.LIABILITY -> {
                                    if (isDebit) {
                                        currentBal - leg.amountMinor
                                    } else {
                                        currentBal + leg.amountMinor
                                    }
                                }
                            }
                        db.accountDao().updateBalance(acc.id, newBal)
                    }
                }
                db.transactionDao().deleteTransaction(id)
                db.analyticsCacheDao().clearAllCache()
            }
        }
    }

    // Budgets CRUD
    fun getBudgets(): Flow<List<Budget>> =
        requireDb()
            .budgetDao()
            .getAllBudgets()
            .map { list -> list.map { it.toDomain() } }

    suspend fun createBudget(budget: Budget) {
        val db = requireDb()
        db.budgetDao().insert(budget.toEntity())
    }

    suspend fun updateBudget(budget: Budget) {
        val db = requireDb()
        db.budgetDao().update(budget.toEntity())
    }

    suspend fun deleteBudget(id: String) {
        val db = requireDb()
        db.budgetDao().delete(id)
    }

    // Goals CRUD
    fun getGoals(): Flow<List<Goal>> =
        requireDb()
            .goalDao()
            .getAllGoals()
            .map { list -> list.map { it.toDomain() } }

    suspend fun createGoal(goal: Goal) {
        val db = requireDb()
        db.goalDao().insert(goal.toEntity())
    }

    suspend fun updateGoal(goal: Goal) {
        val db = requireDb()
        db.goalDao().update(goal.toEntity())
    }

    suspend fun updateGoalAmount(
        id: String,
        amountMinor: Long,
    ) {
        val db = requireDb()
        db.goalDao().updateCurrentAmount(id, amountMinor)
    }

    suspend fun deleteGoal(id: String) {
        val db = requireDb()
        db.goalDao().delete(id)
    }

    // Balance Snapshots & Reconciliation
    fun getBalanceSnapshots(accountId: String): Flow<List<BalanceSnapshot>> =
        requireDb()
            .balanceSnapshotDao()
            .getSnapshotsForAccount(accountId)
            .map { list -> list.map { it.toDomain() } }

    fun getAllBalanceSnapshots(): Flow<List<BalanceSnapshot>> =
        requireDb()
            .balanceSnapshotDao()
            .getAllSnapshots()
            .map { list -> list.map { it.toDomain() } }

    suspend fun recordReconciliation(
        accountId: String,
        statementBalance: Money,
        statementEpochMillis: Long,
        notes: String? = null,
    ): BalanceSnapshot {
        val db = requireDb()
        return db.withTransaction {
            val allTxs = queryTransactions(db)
            val snapshot =
                BalanceSnapshot(
                    id = "snap_${UUID.randomUUID()}",
                    accountId = accountId,
                    timestampEpochMillis = statementEpochMillis,
                    balance = statementBalance,
                    notes = notes,
                    source = "STATEMENT_RECONCILIATION",
                )
            db.balanceSnapshotDao().insert(snapshot.toEntity())

            // Mark transactions on this account up to the timestamp as RECONCILED
            for (tx in allTxs) {
                if (tx.timestampEpochMillis <= statementEpochMillis && tx.legs.any { it.accountId == accountId }) {
                    val updated = tx.copy(status = TransactionStatus.RECONCILED)
                    db.transactionDao().insertTransaction(updated.toEntity())
                }
            }

            snapshot
        }
    }

    // Ingestion & Session Management
    fun getImportSessions(): Flow<List<ImportSession>> =
        requireDb()
            .importDao()
            .getAllSessions()
            .map { list -> list.map { it.toDomain() } }

    suspend fun getImportSession(id: String): ImportSession? =
        requireDb()
            .importDao()
            .getSessionById(id)
            ?.toDomain()

    suspend fun getExistingImportFingerprints(): Set<String> =
        requireDb()
            .importDao()
            .getAllImportFingerprints()
            .toSet()

    fun getImportRecordsForSession(sessionId: String): Flow<List<ImportRecord>> =
        requireDb()
            .importDao()
            .getImportRecordsBySessionFlow(sessionId)
            .map { list -> list.map { it.toDomain() } }

    suspend fun commitImportSession(
        session: ImportSession,
        rawRecords: List<RawRecord>,
        importRecords: List<ImportRecord>,
        transactions: List<Transaction>,
    ) {
        val db = requireDb()
        db.withTransaction {
            db.importDao().insertSession(session.toEntity())
            if (rawRecords.isNotEmpty()) {
                db.importDao().insertRawRecords(rawRecords.map { it.toEntity() })
            }
            if (importRecords.isNotEmpty()) {
                db.importDao().insertImportRecords(importRecords.map { it.toEntity() })
            }
            for (tx in transactions) {
                addTransaction(tx)
            }
        }
    }

    suspend fun rollbackImportSession(sessionId: String) {
        val db = requireDb()
        db.withTransaction {
            val session = db.importDao().getSessionById(sessionId) ?: return@withTransaction
            val importRecords = db.importDao().getImportRecordsForSession(sessionId)

            for (record in importRecords) {
                val txId = record.canonicalTransactionId ?: continue
                val tx = db.transactionDao().getTransactionById(txId) ?: continue
                val legsCursor =
                    db.openHelper.readableDatabase.query(
                        "SELECT * FROM transaction_legs WHERE transactionId = ?",
                        arrayOf(txId),
                    )
                while (legsCursor.moveToNext()) {
                    val accId = legsCursor.getString(legsCursor.getColumnIndexOrThrow("accountId"))
                    val amountMinor = legsCursor.getLong(legsCursor.getColumnIndexOrThrow("amountMinor"))
                    val dir = LegDirection.valueOf(legsCursor.getString(legsCursor.getColumnIndexOrThrow("direction")))
                    val acc = db.accountDao().getAccountById(accId)
                    if (acc != null) {
                        val currentBal = acc.currentBalanceMinor
                        val revertedBal =
                            when (AccountCategory.valueOf(acc.category)) {
                                AccountCategory.ASSET -> {
                                    if (dir == LegDirection.DEBIT) currentBal + amountMinor else currentBal - amountMinor
                                }
                                AccountCategory.LIABILITY -> {
                                    if (dir == LegDirection.DEBIT) currentBal - amountMinor else currentBal + amountMinor
                                }
                            }
                        db.accountDao().updateBalance(acc.id, revertedBal)
                    }
                }
                legsCursor.close()
                db.transactionDao().deleteTransaction(txId)
            }

            db.importDao().updateSession(session.copy(status = ImportSessionStatus.ROLLED_BACK.name))
        }
    }

    // Rules CRUD
    fun getRules(): Flow<List<Rule>> =
        requireDb()
            .ruleDao()
            .getAllRules()
            .map { list -> list.map { it.toDomain() } }

    suspend fun getActiveRules(): List<Rule> =
        requireDb()
            .ruleDao()
            .getActiveRulesList()
            .map { it.toDomain() }

    suspend fun saveRule(rule: Rule) {
        val db = requireDb()
        db.ruleDao().insert(rule.toEntity())
    }

    suspend fun deleteRule(id: String) {
        val db = requireDb()
        db.ruleDao().delete(id)
    }

    // Phase 4: Recurring Series
    fun getAllRecurringSeries(): Flow<List<RecurringSeries>> =
        requireDb().recurringSeriesDao().getAllSeries().map { list -> list.map { it.toDomain() } }

    fun getActiveRecurringSeries(): Flow<List<RecurringSeries>> =
        requireDb().recurringSeriesDao().getActiveSeries().map { list -> list.map { it.toDomain() } }

    fun getCandidateRecurringSeries(): Flow<List<RecurringSeries>> =
        requireDb().recurringSeriesDao().getCandidateSeries().map { list -> list.map { it.toDomain() } }

    suspend fun saveRecurringSeries(series: RecurringSeries) {
        val db = requireDb()
        db.recurringSeriesDao().insert(series.toEntity())
    }

    suspend fun updateRecurringSeriesStatus(
        id: String,
        status: RecurringStatus,
    ) {
        val db = requireDb()
        db.recurringSeriesDao().updateStatus(id, status.name)
    }

    suspend fun deleteRecurringSeries(id: String) {
        val db = requireDb()
        db.recurringSeriesDao().delete(id)
    }

    // Phase 4: Subscriptions
    fun getAllSubscriptions(): Flow<List<Subscription>> =
        requireDb().subscriptionDao().getAllSubscriptions().map { list -> list.map { it.toDomain() } }

    fun getActiveSubscriptions(): Flow<List<Subscription>> =
        requireDb().subscriptionDao().getActiveSubscriptions().map { list -> list.map { it.toDomain() } }

    fun getCandidateSubscriptions(): Flow<List<Subscription>> =
        requireDb().subscriptionDao().getCandidateSubscriptions().map { list -> list.map { it.toDomain() } }

    suspend fun saveSubscription(subscription: Subscription) {
        val db = requireDb()
        db.subscriptionDao().insert(subscription.toEntity())
    }

    suspend fun updateSubscriptionStatus(
        id: String,
        status: SubscriptionStatus,
    ) {
        val db = requireDb()
        db.subscriptionDao().updateStatus(id, status.name)
    }

    suspend fun deleteSubscription(id: String) {
        val db = requireDb()
        db.subscriptionDao().delete(id)
    }

    // Phase 4: Insights
    fun getActiveInsights(): Flow<List<FinancialInsight>> =
        requireDb().insightDao().getActiveInsights().map { list -> list.map { it.toDomain() } }

    fun getAllInsights(): Flow<List<FinancialInsight>> =
        requireDb().insightDao().getAllInsights().map { list -> list.map { it.toDomain() } }

    suspend fun getDismissedInsightIds(): Set<String> = requireDb().insightDao().getDismissedInsightIds().toSet()

    suspend fun saveInsight(insight: FinancialInsight) {
        val db = requireDb()
        db.insightDao().insert(insight.toEntity())
    }

    suspend fun dismissInsight(id: String) {
        val db = requireDb()
        db.insightDao().dismissInsight(id)
    }

    suspend fun markInsightActioned(id: String) {
        val db = requireDb()
        db.insightDao().markInsightActioned(id)
    }

    suspend fun invalidateAnalyticsCache() {
        val db = requireDb()
        db.analyticsCacheDao().clearAllCache()
    }

    suspend fun exportPayload(): BackupPayload {
        val db = requireDb()
        return db.withTransaction {
            val meta = checkNotNull(db.vaultMetadataDao().get())
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = meta.schemaVersion,
                accounts = queryAccounts(db),
                categories = queryCategories(db),
                merchants = queryMerchants(db),
                transactions = queryTransactions(db),
                budgets = queryBudgets(db),
                goals = queryGoals(db),
                balanceSnapshots = querySnapshots(db),
                transactionLinks = queryLinks(db),
                rules = queryRules(db),
                recurringSeries = queryRecurringSeries(db),
                subscriptions = querySubscriptions(db),
                insights = queryInsights(db),
            )
        }
    }

    suspend fun importPayload(payload: BackupPayload) {
        val db = requireDb()
        db.withTransaction {
            db.openHelper.writableDatabase.execSQL("DELETE FROM insight_states")
            db.openHelper.writableDatabase.execSQL("DELETE FROM subscriptions")
            db.openHelper.writableDatabase.execSQL("DELETE FROM recurring_series")
            db.openHelper.writableDatabase.execSQL("DELETE FROM rules")
            db.openHelper.writableDatabase.execSQL("DELETE FROM balance_snapshots")
            db.openHelper.writableDatabase.execSQL("DELETE FROM goals")
            db.openHelper.writableDatabase.execSQL("DELETE FROM budgets")
            db.openHelper.writableDatabase.execSQL("DELETE FROM transaction_splits")
            db.openHelper.writableDatabase.execSQL("DELETE FROM transaction_links")
            db.openHelper.writableDatabase.execSQL("DELETE FROM transaction_legs")
            db.openHelper.writableDatabase.execSQL("DELETE FROM transactions")
            db.openHelper.writableDatabase.execSQL("DELETE FROM accounts")
            db.openHelper.writableDatabase.execSQL("DELETE FROM merchants")
            db.openHelper.writableDatabase.execSQL("DELETE FROM categories")
            db.openHelper.writableDatabase.execSQL("DELETE FROM analytics_cache")

            for (cat in payload.categories) {
                db.categoryDao().insert(cat.toEntity())
            }
            for (m in payload.merchants) {
                db.merchantDao().insert(m.toEntity())
            }
            for (acc in payload.accounts) {
                db.accountDao().insert(acc.toEntity())
            }
            for (tx in payload.transactions) {
                val txEntity = tx.toEntity()
                val legsEntities = tx.legs.map { it.toEntity() }
                val splitsEntities = tx.splits.map { it.toEntity() }
                val linksEntities = tx.links.map { it.toEntity() }
                db.transactionDao().insertTransactionWithDetails(
                    tx = txEntity,
                    legs = legsEntities,
                    splits = splitsEntities,
                    links = linksEntities,
                )
            }
            for (b in payload.budgets) {
                db.budgetDao().insert(b.toEntity())
            }
            for (g in payload.goals) {
                db.goalDao().insert(g.toEntity())
            }
            for (snap in payload.balanceSnapshots) {
                db.balanceSnapshotDao().insert(snap.toEntity())
            }
            for (r in payload.rules) {
                db.ruleDao().insert(r.toEntity())
            }
            for (rs in payload.recurringSeries) {
                db.recurringSeriesDao().insert(rs.toEntity())
            }
            for (s in payload.subscriptions) {
                db.subscriptionDao().insert(s.toEntity())
            }
            for (ins in payload.insights) {
                db.insightDao().insert(ins.toEntity())
            }
        }
    }

    private fun queryAccounts(db: BankitDatabase): List<Account> {
        val list = mutableListOf<Account>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM accounts")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val type = AccountType.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("type")))
            val category = AccountCategory.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("category")))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val opening = Money(cursor.getLong(cursor.getColumnIndexOrThrow("openingBalanceMinor")), curr)
            val current = Money(cursor.getLong(cursor.getColumnIndexOrThrow("currentBalanceMinor")), curr)
            val isArchived = cursor.getInt(cursor.getColumnIndexOrThrow("isArchived")) != 0
            val inst =
                if (cursor.isNull(cursor.getColumnIndexOrThrow("institutionName"))) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("institutionName"))
                }
            val col =
                if (cursor.isNull(cursor.getColumnIndexOrThrow("colorHex"))) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("colorHex"))
                }
            list.add(Account(id, name, type, category, curr, opening, current, isArchived, inst, col))
        }
        cursor.close()
        return list
    }

    private fun queryCategories(db: BankitDatabase): List<Category> {
        val list = mutableListOf<Category>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM categories")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val type = CategoryType.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("type")))
            val icon = cursor.getString(cursor.getColumnIndexOrThrow("icon"))
            val color = cursor.getString(cursor.getColumnIndexOrThrow("colorHex"))
            val isSys = cursor.getInt(cursor.getColumnIndexOrThrow("isSystem")) != 0
            val parent =
                if (cursor.isNull(cursor.getColumnIndexOrThrow("parentCategoryId"))) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("parentCategoryId"))
                }
            list.add(Category(id, name, type, icon, color, isSys, parent))
        }
        cursor.close()
        return list
    }

    private fun queryMerchants(db: BankitDatabase): List<Merchant> {
        val list = mutableListOf<Merchant>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM merchants")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("canonicalName"))
            val defaultCat =
                if (cursor.isNull(cursor.getColumnIndexOrThrow("defaultCategoryId"))) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("defaultCategoryId"))
                }
            list.add(Merchant(id, name, defaultCat))
        }
        cursor.close()
        return list
    }

    private fun queryTransactions(db: BankitDatabase): List<Transaction> {
        val legsByTx = mutableMapOf<String, MutableList<TransactionLeg>>()
        val legsCursor = db.openHelper.readableDatabase.query("SELECT * FROM transaction_legs")
        while (legsCursor.moveToNext()) {
            val id = legsCursor.getString(legsCursor.getColumnIndexOrThrow("id"))
            val txId = legsCursor.getString(legsCursor.getColumnIndexOrThrow("transactionId"))
            val accId = legsCursor.getString(legsCursor.getColumnIndexOrThrow("accountId"))
            val curr = CurrencyCode.of(legsCursor.getString(legsCursor.getColumnIndexOrThrow("currency")))
            val amt = Money(legsCursor.getLong(legsCursor.getColumnIndexOrThrow("amountMinor")), curr)
            val dir = LegDirection.valueOf(legsCursor.getString(legsCursor.getColumnIndexOrThrow("direction")))
            legsByTx.getOrPut(txId) { mutableListOf() }.add(TransactionLeg(id, txId, accId, amt, dir))
        }
        legsCursor.close()

        val splitsByTx = mutableMapOf<String, MutableList<TransactionSplit>>()
        val splitsCursor = db.openHelper.readableDatabase.query("SELECT * FROM transaction_splits")
        while (splitsCursor.moveToNext()) {
            val id = splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("id"))
            val txId = splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("transactionId"))
            val curr = CurrencyCode.of(splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("currency")))
            val amt = Money(splitsCursor.getLong(splitsCursor.getColumnIndexOrThrow("amountMinor")), curr)
            val catId =
                if (splitsCursor.isNull(splitsCursor.getColumnIndexOrThrow("categoryId"))) {
                    null
                } else {
                    splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("categoryId"))
                }
            val merchId =
                if (splitsCursor.isNull(splitsCursor.getColumnIndexOrThrow("merchantId"))) {
                    null
                } else {
                    splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("merchantId"))
                }
            val notes =
                if (splitsCursor.isNull(splitsCursor.getColumnIndexOrThrow("notes"))) {
                    null
                } else {
                    splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("notes"))
                }
            val goalId =
                if (splitsCursor.isNull(splitsCursor.getColumnIndexOrThrow("goalId"))) {
                    null
                } else {
                    splitsCursor.getString(splitsCursor.getColumnIndexOrThrow("goalId"))
                }
            splitsByTx.getOrPut(txId) { mutableListOf() }.add(TransactionSplit(id, txId, amt, catId, merchId, notes, goalId))
        }
        splitsCursor.close()

        val linksByTx = mutableMapOf<String, MutableList<TransactionLink>>()
        val linksCursor = db.openHelper.readableDatabase.query("SELECT * FROM transaction_links")
        while (linksCursor.moveToNext()) {
            val id = linksCursor.getString(linksCursor.getColumnIndexOrThrow("id"))
            val srcTxId = linksCursor.getString(linksCursor.getColumnIndexOrThrow("sourceTransactionId"))
            val tgtTxId = linksCursor.getString(linksCursor.getColumnIndexOrThrow("targetTransactionId"))
            val linkType = TransactionLinkType.valueOf(linksCursor.getString(linksCursor.getColumnIndexOrThrow("linkType")))
            linksByTx.getOrPut(srcTxId) { mutableListOf() }.add(TransactionLink(id, srcTxId, tgtTxId, linkType))
        }
        linksCursor.close()

        val list = mutableListOf<Transaction>()
        val txCursor = db.openHelper.readableDatabase.query("SELECT * FROM transactions")
        while (txCursor.moveToNext()) {
            val id = txCursor.getString(txCursor.getColumnIndexOrThrow("id"))
            val ts = txCursor.getLong(txCursor.getColumnIndexOrThrow("timestampEpochMillis"))
            val desc = txCursor.getString(txCursor.getColumnIndexOrThrow("description"))
            val curr = CurrencyCode.of(txCursor.getString(txCursor.getColumnIndexOrThrow("currency")))
            val amt = Money(txCursor.getLong(txCursor.getColumnIndexOrThrow("amountMinor")), curr)
            val type = TransactionType.valueOf(txCursor.getString(txCursor.getColumnIndexOrThrow("type")))
            val status = TransactionStatus.valueOf(txCursor.getString(txCursor.getColumnIndexOrThrow("status")))
            val catId =
                if (txCursor.isNull(txCursor.getColumnIndexOrThrow("categoryId"))) {
                    null
                } else {
                    txCursor.getString(txCursor.getColumnIndexOrThrow("categoryId"))
                }
            val merchId =
                if (txCursor.isNull(txCursor.getColumnIndexOrThrow("merchantId"))) {
                    null
                } else {
                    txCursor.getString(txCursor.getColumnIndexOrThrow("merchantId"))
                }
            val notes =
                if (txCursor.isNull(txCursor.getColumnIndexOrThrow("notes"))) {
                    null
                } else {
                    txCursor.getString(txCursor.getColumnIndexOrThrow("notes"))
                }
            val legs = legsByTx[id] ?: emptyList()
            val splits = splitsByTx[id] ?: emptyList()
            val links = linksByTx[id] ?: emptyList()
            list.add(Transaction(id, ts, desc, amt, type, status, catId, merchId, notes, legs, splits, links))
        }
        txCursor.close()
        return list
    }

    private fun queryBudgets(db: BankitDatabase): List<Budget> {
        val list = mutableListOf<Budget>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM budgets")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val amt = Money(cursor.getLong(cursor.getColumnIndexOrThrow("amountMinor")), curr)
            val period = BudgetPeriod.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("period")))
            val catJson = cursor.getString(cursor.getColumnIndexOrThrow("categoryIdsJson"))
            val accJson = cursor.getString(cursor.getColumnIndexOrThrow("accountIdsJson"))
            val catIds = runCatching { json.decodeFromString<List<String>>(catJson) }.getOrDefault(emptyList())
            val accIds = runCatching { json.decodeFromString<List<String>>(accJson) }.getOrDefault(emptyList())
            val start =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("startDateEpochMillis"),
                    )
                ) {
                    null
                } else {
                    cursor.getLong(cursor.getColumnIndexOrThrow("startDateEpochMillis"))
                }
            val end =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("endDateEpochMillis"),
                    )
                ) {
                    null
                } else {
                    cursor.getLong(cursor.getColumnIndexOrThrow("endDateEpochMillis"))
                }
            val rollover = cursor.getInt(cursor.getColumnIndexOrThrow("rolloverEnabled")) != 0
            list.add(Budget(id, name, amt, period, catIds, accIds, start, end, rollover))
        }
        cursor.close()
        return list
    }

    private fun queryGoals(db: BankitDatabase): List<Goal> {
        val list = mutableListOf<Goal>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM goals")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val targetAmt = Money(cursor.getLong(cursor.getColumnIndexOrThrow("targetAmountMinor")), curr)
            val currentAmt = Money(cursor.getLong(cursor.getColumnIndexOrThrow("currentAmountMinor")), curr)
            val targetDate =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("targetDateEpochMillis"),
                    )
                ) {
                    null
                } else {
                    cursor.getLong(cursor.getColumnIndexOrThrow("targetDateEpochMillis"))
                }
            val linkedAcc =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("linkedAccountId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("linkedAccountId"))
                }
            val linkedCat =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("linkedCategoryId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("linkedCategoryId"))
                }
            val status = GoalStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status")))
            val notes =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("notes"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("notes"))
                }
            list.add(Goal(id, name, targetAmt, currentAmt, targetDate, linkedAcc, linkedCat, status, notes))
        }
        cursor.close()
        return list
    }

    private fun querySnapshots(db: BankitDatabase): List<BalanceSnapshot> {
        val list = mutableListOf<BalanceSnapshot>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM balance_snapshots")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val accId = cursor.getString(cursor.getColumnIndexOrThrow("accountId"))
            val ts = cursor.getLong(cursor.getColumnIndexOrThrow("timestampEpochMillis"))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val bal = Money(cursor.getLong(cursor.getColumnIndexOrThrow("balanceMinor")), curr)
            val notes =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("notes"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("notes"))
                }
            val source = cursor.getString(cursor.getColumnIndexOrThrow("source"))
            list.add(BalanceSnapshot(id, accId, ts, bal, notes, source))
        }
        cursor.close()
        return list
    }

    private fun queryLinks(db: BankitDatabase): List<TransactionLink> {
        val list = mutableListOf<TransactionLink>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM transaction_links")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val srcId = cursor.getString(cursor.getColumnIndexOrThrow("sourceTransactionId"))
            val tgtId = cursor.getString(cursor.getColumnIndexOrThrow("targetTransactionId"))
            val linkType = TransactionLinkType.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("linkType")))
            list.add(TransactionLink(id, srcId, tgtId, linkType))
        }
        cursor.close()
        return list
    }

    private fun queryRules(db: BankitDatabase): List<Rule> {
        val list = mutableListOf<Rule>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM rules")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val priority = cursor.getInt(cursor.getColumnIndexOrThrow("priority"))
            val isEnabled = cursor.getInt(cursor.getColumnIndexOrThrow("isEnabled")) != 0
            val condJson = cursor.getString(cursor.getColumnIndexOrThrow("conditionsJson"))
            val actJson = cursor.getString(cursor.getColumnIndexOrThrow("actionsJson"))
            val conds =
                runCatching {
                    json.decodeFromString<List<`in`.bankit.core.model.RuleCondition>>(
                        condJson,
                    )
                }.getOrDefault(emptyList())
            val acts = runCatching { json.decodeFromString<List<`in`.bankit.core.model.RuleAction>>(actJson) }.getOrDefault(emptyList())
            list.add(Rule(id, name, priority, isEnabled, conds, acts))
        }
        cursor.close()
        return list
    }

    private fun queryRecurringSeries(db: BankitDatabase): List<RecurringSeries> {
        val list = mutableListOf<RecurringSeries>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM recurring_series")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val cadence = Cadence.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("cadence")))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val expAmt = Money(cursor.getLong(cursor.getColumnIndexOrThrow("expectedAmountMinor")), curr)
            val tolDays = cursor.getInt(cursor.getColumnIndexOrThrow("toleranceDays"))
            val tolMinor = cursor.getLong(cursor.getColumnIndexOrThrow("toleranceMinor"))
            val nextDate = cursor.getLong(cursor.getColumnIndexOrThrow("nextExpectedDateEpochMillis"))
            val lastOcc = cursor.getLong(cursor.getColumnIndexOrThrow("lastOccurredEpochMillis"))
            val catId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("categoryId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("categoryId"))
                }
            val merchId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("merchantId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("merchantId"))
                }
            val accId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("accountId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("accountId"))
                }
            val status = RecurringStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status")))
            val conf = cursor.getDouble(cursor.getColumnIndexOrThrow("confidenceScore"))
            val notes =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("notes"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("notes"))
                }
            val intervalDays = cursor.getInt(cursor.getColumnIndexOrThrow("intervalDays"))
            val occCount = cursor.getInt(cursor.getColumnIndexOrThrow("occurrenceCount"))
            list.add(
                RecurringSeries(
                    id,
                    name,
                    cadence,
                    expAmt,
                    tolDays,
                    tolMinor,
                    nextDate,
                    lastOcc,
                    catId,
                    merchId,
                    accId,
                    status,
                    conf,
                    notes,
                    intervalDays,
                    occCount,
                ),
            )
        }
        cursor.close()
        return list
    }

    private fun querySubscriptions(db: BankitDatabase): List<Subscription> {
        val list = mutableListOf<Subscription>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM subscriptions")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val name = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val merchId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("merchantId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("merchantId"))
                }
            val accId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("accountId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("accountId"))
                }
            val catId =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("categoryId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("categoryId"))
                }
            val cycle = SubscriptionBillingCycle.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("billingCycle")))
            val curr = CurrencyCode.of(cursor.getString(cursor.getColumnIndexOrThrow("currency")))
            val amt = Money(cursor.getLong(cursor.getColumnIndexOrThrow("amountMinor")), curr)
            val nextDate = cursor.getLong(cursor.getColumnIndexOrThrow("nextRenewalDateEpochMillis"))
            val status = SubscriptionStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status")))
            val conf = cursor.getDouble(cursor.getColumnIndexOrThrow("confidenceScore"))
            val remDays = cursor.getInt(cursor.getColumnIndexOrThrow("reminderDaysBefore"))
            val notes =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("notes"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("notes"))
                }
            list.add(Subscription(id, name, merchId, accId, catId, cycle, amt, nextDate, status, conf, remDays, notes))
        }
        cursor.close()
        return list
    }

    private fun queryInsights(db: BankitDatabase): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()
        val cursor = db.openHelper.readableDatabase.query("SELECT * FROM insight_states")
        while (cursor.moveToNext()) {
            val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
            val type =
                `in`.bankit.core.model.InsightType
                    .valueOf(cursor.getString(cursor.getColumnIndexOrThrow("type")))
            val title = cursor.getString(cursor.getColumnIndexOrThrow("title"))
            val message = cursor.getString(cursor.getColumnIndexOrThrow("message"))
            val explanation = cursor.getString(cursor.getColumnIndexOrThrow("explanation"))
            val basisJson = cursor.getString(cursor.getColumnIndexOrThrow("basisJson"))
            val basis =
                runCatching { json.decodeFromString<`in`.bankit.core.model.InsightBasis>(basisJson) }
                    .getOrDefault(
                        `in`.bankit.core.model
                            .InsightBasis("N/A", "N/A"),
                    )
            val severity =
                `in`.bankit.core.model.InsightSeverity
                    .valueOf(cursor.getString(cursor.getColumnIndexOrThrow("severity")))
            val conf = cursor.getDouble(cursor.getColumnIndexOrThrow("confidenceScore"))
            val isDis = cursor.getInt(cursor.getColumnIndexOrThrow("isDismissed")) != 0
            val isAct = cursor.getInt(cursor.getColumnIndexOrThrow("isActioned")) != 0
            val created = cursor.getLong(cursor.getColumnIndexOrThrow("createdAtEpochMillis"))
            val target =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("targetEntityId"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("targetEntityId"))
                }
            val action =
                if (cursor.isNull(
                        cursor.getColumnIndexOrThrow("actionLabel"),
                    )
                ) {
                    null
                } else {
                    cursor.getString(cursor.getColumnIndexOrThrow("actionLabel"))
                }
            list.add(FinancialInsight(id, type, title, message, explanation, basis, severity, conf, isDis, isAct, created, target, action))
        }
        cursor.close()
        return list
    }

    suspend fun exportCsvSanitized(): String {
        val db = requireDb()
        val txs = queryTransactions(db)
        val accountsMap = queryAccounts(db).associate { it.id to it.name }
        val categoriesMap = queryCategories(db).associate { it.id to it.name }

        val sb = StringBuilder()
        sb.append("ID,Date,Type,Description,Amount,Currency,Category,Account,Status,Notes\n")
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
        for (tx in txs) {
            val dateStr = sdf.format(java.util.Date(tx.timestampEpochMillis))
            val catName = tx.categoryId?.let { categoriesMap[it] } ?: "Uncategorized"
            val accName =
                tx.legs
                    .firstOrNull()
                    ?.accountId
                    ?.let { accountsMap[it] } ?: "Unknown"
            val formattedAmount = (tx.amount.minorUnits.toDouble() / 100.0).toString()
            sb.append(sanitizeCsvField(tx.id)).append(",")
            sb.append(sanitizeCsvField(dateStr)).append(",")
            sb.append(sanitizeCsvField(tx.type.name)).append(",")
            sb.append(sanitizeCsvField(tx.description)).append(",")
            sb.append(sanitizeCsvField(formattedAmount)).append(",")
            sb.append(sanitizeCsvField(tx.amount.currency.value)).append(",")
            sb.append(sanitizeCsvField(catName)).append(",")
            sb.append(sanitizeCsvField(accName)).append(",")
            sb.append(sanitizeCsvField(tx.status.name)).append(",")
            sb.append(sanitizeCsvField(tx.notes.orEmpty())).append("\n")
        }
        return sb.toString()
    }

    suspend fun exportJsonPlaintext(): String {
        val payload = exportPayload()
        return json.encodeToString(BackupPayload.serializer(), payload)
    }

    // --- Phase 6: Account Aggregator & Consent Management ---

    fun getAllConsents(): Flow<List<ConsentArtifact>> =
        requireDb().consentArtifactDao().getAllConsents().map { list ->
            list.map { it.toDomain() }
        }

    fun getActiveConsents(): Flow<List<ConsentArtifact>> =
        requireDb().consentArtifactDao().getActiveConsents().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getConsentById(id: String): ConsentArtifact? = requireDb().consentArtifactDao().getConsentById(id)?.toDomain()

    suspend fun createConsent(consent: ConsentArtifact) {
        requireDb().consentArtifactDao().insert(consent.toEntity())
    }

    suspend fun revokeConsent(consentId: String) {
        val now = System.currentTimeMillis()
        requireDb().consentArtifactDao().revokeConsent(consentId, now)
    }

    suspend fun deleteConsent(consentId: String) {
        requireDb().consentArtifactDao().delete(consentId)
    }

    suspend fun ingestAaResponse(response: AaFetchResponse): Int {
        val db = requireDb()
        var importedCount = 0
        var duplicateCount = 0

        val sourceId = "src_aa_${response.consentId}"
        val existingSource = db.importDao().getAllSourcesSync().find { it.id == sourceId }
        if (existingSource == null) {
            db.importDao().insertSource(
                ImportSourceEntity(
                    id = sourceId,
                    name = "Account Aggregator Feed",
                    type = ImportSourceType.STATEMENT_PDF.name,
                    institutionName = "Account Aggregator",
                    accountNumberMasked = null,
                    configJson = null,
                    isEnabled = true,
                    createdAtEpochMillis = System.currentTimeMillis(),
                ),
            )
        }

        val sessionId = UUID.randomUUID().toString()
        val session =
            ImportSessionEntity(
                id = sessionId,
                sourceId = sourceId,
                startedAtEpochMillis = System.currentTimeMillis(),
                completedAtEpochMillis = System.currentTimeMillis(),
                status = ImportSessionStatus.COMPLETED.name,
                fileHash = "fetch_${response.fetchId}",
                totalRecords = response.accounts.sumOf { it.transactions.size },
                importedCount = 0,
                duplicateCount = 0,
                errorCount = 0,
                parserVersion = 1,
                errorMessage = response.errorMessage,
            )
        db.importDao().insertSession(session)

        db.withTransaction {
            val allAccounts = db.accountDao().getActiveAccountsSync()
            for (accData in response.accounts) {
                var targetAccount: AccountEntity? =
                    allAccounts.find {
                        it.name.contains(accData.maskedAccountNumber, ignoreCase = true) ||
                            (
                                it.institutionName?.equals(accData.institutionName, ignoreCase = true) == true &&
                                    it.name.contains(accData.maskedAccountNumber.takeLast(4))
                            )
                    }

                if (targetAccount == null) {
                    val newAccId = "acc_${UUID.randomUUID().toString().take(8)}"
                    val newAccType =
                        when (accData.accountType.uppercase()) {
                            "CREDIT_CARD" -> AccountType.CREDIT_CARD
                            "CURRENT" -> AccountType.CHECKING
                            else -> AccountType.SAVINGS
                        }
                    val newAccCategory = if (newAccType == AccountType.CREDIT_CARD) AccountCategory.LIABILITY else AccountCategory.ASSET
                    val newAccount =
                        Account(
                            id = newAccId,
                            name = "${accData.institutionName} ${accData.maskedAccountNumber}",
                            type = newAccType,
                            category = newAccCategory,
                            currency = CurrencyCode.of(accData.currency),
                            openingBalance = Money(accData.currentBalanceMinor, CurrencyCode.of(accData.currency)),
                            currentBalance = Money(accData.currentBalanceMinor, CurrencyCode.of(accData.currency)),
                            institutionName = accData.institutionName,
                        )
                    db.accountDao().insert(newAccount.toEntity())
                    targetAccount = newAccount.toEntity()
                }

                val resolvedAccount = targetAccount

                for (txData in accData.transactions) {
                    val fingerprint =
                        "aa_${accData.maskedAccountNumber}_${txData.transactionRef}_" +
                            "${txData.timestampEpochMillis}_${txData.amountMinor}"
                    val existing = db.importDao().getRecordByFingerprint(fingerprint)
                    val rawRecordId = UUID.randomUUID().toString()

                    db.importDao().insertRawRecord(
                        RawRecordEntity(
                            id = rawRecordId,
                            sessionId = sessionId,
                            sourceType = "AA",
                            sourceReference = txData.referenceNumber,
                            rawPayload = json.encodeToString(txData),
                            parserVersion = 1,
                            fingerprint = fingerprint,
                            timestampEpochMillis = txData.timestampEpochMillis,
                        ),
                    )

                    if (existing != null) {
                        duplicateCount++
                        db.importDao().insertRecord(
                            ImportRecordEntity(
                                id = UUID.randomUUID().toString(),
                                sessionId = sessionId,
                                rawRecordId = rawRecordId,
                                canonicalTransactionId = existing.canonicalTransactionId,
                                status = ImportRecordStatus.SKIPPED_DUPLICATE.name,
                                matchReason = "EXACT_AA_REFERENCE",
                                matchScore = 1.0,
                                fingerprint = fingerprint,
                            ),
                        )
                    } else {
                        val isDebit = txData.type.equals("DEBIT", ignoreCase = true)
                        val txType = if (isDebit) TransactionType.EXPENSE else TransactionType.INCOME
                        val legDir = if (isDebit) LegDirection.DEBIT else LegDirection.CREDIT
                        val txId = UUID.randomUUID().toString()
                        val legId = UUID.randomUUID().toString()

                        val canonicalTx =
                            TransactionEntity(
                                id = txId,
                                timestampEpochMillis = txData.timestampEpochMillis,
                                description = txData.narration,
                                amountMinor = txData.amountMinor,
                                currency = txData.currency,
                                type = txType.name,
                                status = TransactionStatus.COMPLETED.name,
                                categoryId = null,
                                merchantId = null,
                                notes = "Imported via AA [Ref: ${txData.transactionRef}]",
                            )
                        val canonicalLeg =
                            TransactionLegEntity(
                                id = legId,
                                transactionId = txId,
                                accountId = resolvedAccount.id,
                                amountMinor = txData.amountMinor,
                                currency = txData.currency,
                                direction = legDir.name,
                            )

                        db.transactionDao().insertTransaction(canonicalTx)
                        db.transactionDao().insertLegs(listOf(canonicalLeg))

                        val delta = if (isDebit) -txData.amountMinor else txData.amountMinor
                        db.accountDao().updateBalance(resolvedAccount.id, resolvedAccount.currentBalanceMinor + delta)

                        db.importDao().insertRecord(
                            ImportRecordEntity(
                                id = UUID.randomUUID().toString(),
                                sessionId = sessionId,
                                rawRecordId = rawRecordId,
                                canonicalTransactionId = txId,
                                status = ImportRecordStatus.IMPORTED.name,
                                matchReason = "NEW_AA_TRANSACTION",
                                matchScore = 1.0,
                                fingerprint = fingerprint,
                            ),
                        )
                        importedCount++
                    }
                }
            }

            db.importDao().updateSession(
                session.copy(
                    importedCount = importedCount,
                    duplicateCount = duplicateCount,
                ),
            )
        }

        return importedCount
    }

    // --- Phase 6: E2EE Sync Protocol Management ---

    fun getAllSyncDevices(): Flow<List<SyncDevice>> =
        requireDb().syncDeviceDao().getAllDevices().map { list ->
            list.map { it.toDomain() }
        }

    fun getActiveSyncDevices(): Flow<List<SyncDevice>> =
        requireDb().syncDeviceDao().getActiveDevices().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getSyncDeviceById(deviceId: String): SyncDevice? = requireDb().syncDeviceDao().getDeviceById(deviceId)?.toDomain()

    suspend fun registerSyncDevice(device: SyncDevice) {
        requireDb().syncDeviceDao().insert(device.toEntity())
    }

    suspend fun revokeSyncDevice(deviceId: String) {
        requireDb().syncDeviceDao().revokeDevice(deviceId)
    }

    suspend fun updateDeviceLastSeen(
        deviceId: String,
        lastSeenEpochMillis: Long,
    ) {
        requireDb().syncDeviceDao().updateLastSeen(deviceId, lastSeenEpochMillis)
    }

    fun getUnacknowledgedChanges(): Flow<List<SyncChange>> =
        requireDb().syncChangeDao().getUnacknowledgedChanges().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getChangesAfterSeq(changeSeq: Long): List<SyncChange> =
        requireDb().syncChangeDao().getChangesAfterSeq(changeSeq).map {
            it.toDomain()
        }

    suspend fun recordSyncChange(change: SyncChange) {
        requireDb().syncChangeDao().insert(change.toEntity())
    }

    suspend fun acknowledgeSyncChanges(changeIds: List<String>) {
        if (changeIds.isNotEmpty()) {
            requireDb().syncChangeDao().acknowledgeChanges(changeIds)
        }
    }

    fun getAllSyncTombstones(): Flow<List<SyncTombstone>> =
        requireDb().syncTombstoneDao().getAllTombstones().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getTombstonesAfterSeq(syncSeq: Long): List<SyncTombstone> =
        requireDb().syncTombstoneDao().getTombstonesAfterSeq(syncSeq).map {
            it.toDomain()
        }

    suspend fun recordSyncTombstone(tombstone: SyncTombstone) {
        requireDb().syncTombstoneDao().insert(tombstone.toEntity())
    }

    suspend fun isEntityTombstoned(
        entityType: String,
        entityId: String,
    ): Boolean = requireDb().syncTombstoneDao().isTombstoned(entityType, entityId) > 0

    fun getPendingSyncConflicts(): Flow<List<SyncConflict>> =
        requireDb().syncConflictDao().getPendingConflicts().map { list ->
            list.map { it.toDomain() }
        }

    fun getAllSyncConflicts(): Flow<List<SyncConflict>> =
        requireDb().syncConflictDao().getAllConflicts().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun recordSyncConflict(conflict: SyncConflict) {
        requireDb().syncConflictDao().insert(conflict.toEntity())
    }

    suspend fun resolveSyncConflict(
        conflictId: String,
        choice: ConflictResolutionChoice,
    ) {
        val now = System.currentTimeMillis()
        val status =
            when (choice) {
                ConflictResolutionChoice.KEEP_LOCAL -> ConflictStatus.RESOLVED_LOCAL
                ConflictResolutionChoice.ACCEPT_REMOTE -> ConflictStatus.RESOLVED_REMOTE
                ConflictResolutionChoice.MERGE -> ConflictStatus.RESOLVED_MERGE
            }
        requireDb().syncConflictDao().resolveConflict(
            id = conflictId,
            status = status.name,
            resolvedAtEpochMillis = now,
            resolutionChoice = choice.name,
        )
    }

    companion object {
        fun sanitizeCsvField(value: String): String {
            if (value.isEmpty()) return ""
            val firstChar = value[0]
            val needsEscape =
                firstChar == '=' ||
                    firstChar == '+' ||
                    (firstChar == '-' && !value.matches(Regex("^-[0-9.,]+$"))) ||
                    firstChar == '@' ||
                    firstChar == '\t' ||
                    firstChar == '\r' ||
                    firstChar == '|' ||
                    firstChar == '%'
            val safeValue = if (needsEscape) "'$value" else value
            return if (safeValue.contains(",") || safeValue.contains("\"") || safeValue.contains("\n") || safeValue.contains("\r")) {
                "\"${safeValue.replace("\"", "\"\"")}\""
            } else {
                safeValue
            }
        }
    }
}
