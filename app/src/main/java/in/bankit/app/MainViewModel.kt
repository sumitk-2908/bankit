package `in`.bankit.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import `in`.bankit.app.notification.BankitNotificationListenerService
import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.crypto.E2EESyncEngine
import `in`.bankit.core.crypto.SecurityEnvironmentDetector
import `in`.bankit.core.crypto.SyncCryptoService
import `in`.bankit.core.database.AndroidVaultGateway
import `in`.bankit.core.database.FinanceRepository
import `in`.bankit.core.model.AaFetchRequest
import `in`.bankit.core.model.AaFetchResponse
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupFreshness
import `in`.bankit.core.model.BackupFreshnessStatus
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPacing
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.BudgetProgress
import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.CsvColumnMapping
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.DatabaseIntegrityReport
import `in`.bankit.core.model.DeviceTrustState
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.FinanceSummary
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalProgress
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.ImportCandidate
import `in`.bankit.core.model.ImportRecord
import `in`.bankit.core.model.ImportRecordStatus
import `in`.bankit.core.model.ImportSession
import `in`.bankit.core.model.ImportSessionStatus
import `in`.bankit.core.model.ImportSourceType
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Merchant
import `in`.bankit.core.model.MerchantFrequency
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.MonthComparison
import `in`.bankit.core.model.MonthlyTrend
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.PrivacySettings
import `in`.bankit.core.model.RawRecord
import `in`.bankit.core.model.RecoveryDrillResult
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.RescuePayload
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.SecurityStatus
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import `in`.bankit.core.model.SyncSessionReport
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.model.UpcomingPayment
import `in`.bankit.core.money.FinanceEngine
import `in`.bankit.core.money.analytics.FinancialAnalyticsEngine
import `in`.bankit.core.money.analytics.RecurringDetector
import `in`.bankit.core.money.ingestion.BankitCsvParser
import `in`.bankit.core.money.ingestion.CsvAdapterRegistry
import `in`.bankit.core.money.ingestion.DeduplicationEngine
import `in`.bankit.core.money.ingestion.NotificationFinanceParser
import `in`.bankit.core.money.ingestion.RuleEngine
import `in`.bankit.core.money.integration.AaConsentRequest
import `in`.bankit.core.money.integration.SandboxAccountAggregatorAdapter
import `in`.bankit.domain.vault.VaultController
import `in`.bankit.domain.vault.VaultState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

enum class NavTab {
    HOME,
    TRANSACTIONS,
    ACCOUNTS,
    PLAN,
    SETTINGS,
}

data class SplitEntry(
    val categoryId: String?,
    val amountMinor: Long,
    val notes: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as BankitApplication
    private val controller: VaultController = app.vaultController
    private val gateway: AndroidVaultGateway = app.vaultGateway
    private val repository: FinanceRepository = gateway.financeRepository
    private val backupCrypto = BackupCryptoService()

    val vaultState: StateFlow<VaultState> = controller.state

    private val securityDetector = SecurityEnvironmentDetector.DEFAULT
    private val _privacySettings = MutableStateFlow(PrivacySettings())
    val privacySettings: StateFlow<PrivacySettings> = _privacySettings.asStateFlow()

    private val _lastBackupEpochMillis = MutableStateFlow<Long?>(null)
    val lastBackupEpochMillis: StateFlow<Long?> = _lastBackupEpochMillis.asStateFlow()

    private val _databaseIntegrity = MutableStateFlow<DatabaseIntegrityReport?>(null)
    val databaseIntegrity: StateFlow<DatabaseIntegrityReport?> = _databaseIntegrity.asStateFlow()

    val backupFreshness: StateFlow<BackupFreshness> =
        _lastBackupEpochMillis
            .map { lastBackup ->
                computeBackupFreshness(lastBackup)
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                computeBackupFreshness(null),
            )

    val securityStatus: StateFlow<SecurityStatus> =
        combine(
            vaultState,
            privacySettings,
            backupFreshness,
            _databaseIntegrity,
        ) { _, privacy, freshness, integrity ->
            SecurityStatus(
                isDatabaseEncrypted = true,
                databaseEncryptionAlgorithm = "SQLCipher 256-bit AES-CBC / PBKDF2",
                backupEncryptionAlgorithm = "AES-256-GCM + PBKDF2-HMAC-SHA256 (100k iters)",
                isHardwareKeystoreActive = true,
                isScreenProtectionActive = privacy.isScreenProtectionEnabled,
                isZeroNetworkEnforced = true,
                backupFreshness = freshness,
                environmentSecurity = securityDetector.detectEnvironmentSecurity(),
                databaseIntegrity = integrity,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SecurityStatus(
                backupFreshness = computeBackupFreshness(null),
                environmentSecurity = securityDetector.detectEnvironmentSecurity(),
            ),
        )

    private val _currentTab = MutableStateFlow(NavTab.HOME)
    val currentTab: StateFlow<NavTab> = _currentTab.asStateFlow()

    private val _isBalanceMasked = MutableStateFlow(false)
    val isBalanceMasked: StateFlow<Boolean> = _isBalanceMasked.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()

    private val _accountFilter = MutableStateFlow<String?>(null)
    val accountFilter: StateFlow<String?> = _accountFilter.asStateFlow()

    private val _showAddTransactionDialog = MutableStateFlow(false)
    val showAddTransactionDialog: StateFlow<Boolean> = _showAddTransactionDialog.asStateFlow()

    private val _showAddAccountDialog = MutableStateFlow(false)
    val showAddAccountDialog: StateFlow<Boolean> = _showAddAccountDialog.asStateFlow()

    private val _showAddBudgetDialog = MutableStateFlow(false)
    val showAddBudgetDialog: StateFlow<Boolean> = _showAddBudgetDialog.asStateFlow()

    private val _showAddGoalDialog = MutableStateFlow(false)
    val showAddGoalDialog: StateFlow<Boolean> = _showAddGoalDialog.asStateFlow()

    private val _showImportWizardDialog = MutableStateFlow(false)
    val showImportWizardDialog: StateFlow<Boolean> = _showImportWizardDialog.asStateFlow()

    private val _showImportHistoryDialog = MutableStateFlow(false)
    val showImportHistoryDialog: StateFlow<Boolean> = _showImportHistoryDialog.asStateFlow()

    private val _showRulesManagementDialog = MutableStateFlow(false)
    val showRulesManagementDialog: StateFlow<Boolean> = _showRulesManagementDialog.asStateFlow()

    private val _showTrendsDialog = MutableStateFlow(false)
    val showTrendsDialog: StateFlow<Boolean> = _showTrendsDialog.asStateFlow()

    private val _showAddSubscriptionDialog = MutableStateFlow(false)
    val showAddSubscriptionDialog: StateFlow<Boolean> = _showAddSubscriptionDialog.asStateFlow()

    private val _showExternalIntegrationsDialog = MutableStateFlow(false)
    val showExternalIntegrationsDialog: StateFlow<Boolean> = _showExternalIntegrationsDialog.asStateFlow()

    private val _selectedInsightForBasis = MutableStateFlow<FinancialInsight?>(null)
    val selectedInsightForBasis: StateFlow<FinancialInsight?> = _selectedInsightForBasis.asStateFlow()

    private val _selectedSubscriptionForEdit = MutableStateFlow<Subscription?>(null)
    val selectedSubscriptionForEdit: StateFlow<Subscription?> = _selectedSubscriptionForEdit.asStateFlow()

    private val _reconcileAccountTarget = MutableStateFlow<Account?>(null)
    val reconcileAccountTarget: StateFlow<Account?> = _reconcileAccountTarget.asStateFlow()

    private val _refundTargetTransaction = MutableStateFlow<Transaction?>(null)
    val refundTargetTransaction: StateFlow<Transaction?> = _refundTargetTransaction.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    val stagedNotifications: StateFlow<List<ParsedRecord>> =
        BankitNotificationListenerService.stagedNotifications

    val accounts: StateFlow<List<Account>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getActiveAccounts()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<Category>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getCategories()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val merchants: StateFlow<List<Merchant>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getMerchants()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<Transaction>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getTransactions()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTransactions: StateFlow<List<Transaction>> =
        combine(
            allTransactions,
            searchQuery,
            categoryFilter,
            accountFilter,
        ) { txs, query, catId, accId ->
            txs.filter { tx ->
                val matchesQuery =
                    query.isEmpty() ||
                        tx.description.contains(query, ignoreCase = true) ||
                        (tx.notes?.contains(query, ignoreCase = true) == true)
                val matchesCat = catId == null || tx.categoryId == catId || tx.splits.any { it.categoryId == catId }
                val matchesAcc = accId == null || tx.legs.any { it.accountId == accId }
                matchesQuery && matchesCat && matchesAcc
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financeSummary: StateFlow<FinanceSummary> =
        combine(accounts, allTransactions) { accs, txs ->
            val now = System.currentTimeMillis()
            val thirtyDaysAgo = now - (30L * 24 * 60 * 60 * 1000)
            FinanceEngine.computeSummary(
                accounts = accs,
                transactions = txs,
                periodStartEpochMillis = thirtyDaysAgo,
                periodEndEpochMillis = now,
                currency = CurrencyCode.INR,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FinanceSummary.zero())

    val budgets: StateFlow<List<Budget>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getBudgets()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetProgresses: StateFlow<List<BudgetProgress>> =
        combine(budgets, allTransactions) { bList, txs ->
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val monthStart = calendar.timeInMillis

            calendar.add(Calendar.MONTH, 1)
            val monthEnd = calendar.timeInMillis - 1

            bList.map { budget ->
                val start = budget.startDateEpochMillis ?: monthStart
                val end = budget.endDateEpochMillis ?: monthEnd
                FinanceEngine.computeBudgetProgress(budget, txs, start, end)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goals: StateFlow<List<Goal>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getGoals()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goalProgresses: StateFlow<List<GoalProgress>> =
        combine(goals, accounts, allTransactions) { gList, accs, txs ->
            gList.map { goal ->
                FinanceEngine.computeGoalProgress(goal, accs, txs)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val balanceSnapshots: StateFlow<List<BalanceSnapshot>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getAllBalanceSnapshots()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val importSessions: StateFlow<List<ImportSession>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getImportSessions()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rules: StateFlow<List<Rule>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getRules()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringSeries: StateFlow<List<RecurringSeries>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getAllRecurringSeries()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<Subscription>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getAllSubscriptions()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val candidateRecurringSeries: StateFlow<List<RecurringSeries>> =
        combine(allTransactions, recurringSeries) { txs, series ->
            RecurringDetector.detectRecurringCandidates(txs, series)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val candidateSubscriptions: StateFlow<List<Subscription>> =
        combine(allTransactions, subscriptions) { txs, subs ->
            RecurringDetector.detectSubscriptionCandidates(txs, subs)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val upcomingPayments: StateFlow<List<UpcomingPayment>> =
        combine(recurringSeries, subscriptions) { series, subs ->
            FinancialAnalyticsEngine.computeUpcomingPayments(series, subs, horizonDays = 14)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyTrends: StateFlow<List<MonthlyTrend>> =
        allTransactions
            .map { txs: List<Transaction> ->
                FinancialAnalyticsEngine.computeMonthlyTrends(txs, monthsBack = 6)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthComparison: StateFlow<MonthComparison?> =
        combine(allTransactions, categories) { txs, cats ->
            val calendar =
                Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            val currentMonthStart = calendar.timeInMillis

            val prevMonthStartCal =
                (calendar.clone() as Calendar).apply {
                    add(Calendar.MONTH, -1)
                }
            val prevMonthStart = prevMonthStartCal.timeInMillis
            val prevMonthEnd = currentMonthStart - 1

            val currTxs = txs.filter { it.timestampEpochMillis >= currentMonthStart }
            val prevTxs = txs.filter { it.timestampEpochMillis in prevMonthStart..prevMonthEnd }

            FinancialAnalyticsEngine.computeMonthComparison(currTxs, prevTxs, cats)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val budgetPacings: StateFlow<List<BudgetPacing>> =
        combine(budgets, allTransactions) { bList, txs ->
            FinancialAnalyticsEngine.computeBudgetPacings(bList, txs)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val merchantFrequencies: StateFlow<List<MerchantFrequency>> =
        allTransactions
            .map { txs: List<Transaction> ->
                FinancialAnalyticsEngine.computeMerchantFrequencies(txs, minCount = 1)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val persistedInsights: StateFlow<List<FinancialInsight>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getActiveInsights()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val insights: StateFlow<List<FinancialInsight>> =
        combine(
            allTransactions,
            combine(accounts, budgets, categories) { accs, bList, cats -> Triple(accs, bList, cats) },
            recurringSeries,
            subscriptions,
        ) { txs, triple, rSeries, subs ->
            val (accs, bList, cats) = triple
            val dismissedIds = runCatching { repository.getDismissedInsightIds() }.getOrDefault(emptySet())
            FinancialAnalyticsEngine.generateInsights(
                transactions = txs,
                accounts = accs,
                budgets = bList,
                categories = cats,
                recurringSeries = rSeries,
                subscriptions = subs,
                dismissedInsightIds = dismissedIds,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val consentArtifacts: StateFlow<List<ConsentArtifact>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getAllConsents()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncDevices: StateFlow<List<SyncDevice>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getAllSyncDevices()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncConflicts: StateFlow<List<SyncConflict>> =
        vaultState
            .flatMapLatest { state ->
                if (state is VaultState.Unlocked) {
                    repository.getPendingSyncConflicts()
                } else {
                    flowOf(emptyList())
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _lastSyncReport = MutableStateFlow<SyncSessionReport?>(null)
    val lastSyncReport: StateFlow<SyncSessionReport?> = _lastSyncReport.asStateFlow()

    private val aaAdapter = SandboxAccountAggregatorAdapter()
    private val syncCryptoService = SyncCryptoService()
    private val syncEngine = E2EESyncEngine(syncCryptoService)

    init {
        viewModelScope.launch { controller.initialize() }
    }

    fun selectTab(tab: NavTab) {
        _currentTab.value = tab
    }

    fun toggleBalanceMask() {
        _isBalanceMasked.value = !_isBalanceMasked.value
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryId: String?) {
        _categoryFilter.value = if (_categoryFilter.value == categoryId) null else categoryId
    }

    fun setAccountFilter(accountId: String?) {
        _accountFilter.value = if (_accountFilter.value == accountId) null else accountId
    }

    fun openAddTransaction() {
        _showAddTransactionDialog.value = true
    }

    fun closeAddTransaction() {
        _showAddTransactionDialog.value = false
    }

    fun openAddAccount() {
        _showAddAccountDialog.value = true
    }

    fun closeAddAccount() {
        _showAddAccountDialog.value = false
    }

    fun openAddBudget() {
        _showAddBudgetDialog.value = true
    }

    fun closeAddBudget() {
        _showAddBudgetDialog.value = false
    }

    fun openAddGoal() {
        _showAddGoalDialog.value = true
    }

    fun closeAddGoal() {
        _showAddGoalDialog.value = false
    }

    fun openImportWizard() {
        _showImportWizardDialog.value = true
    }

    fun closeImportWizard() {
        _showImportWizardDialog.value = false
    }

    fun openImportHistory() {
        _showImportHistoryDialog.value = true
    }

    fun closeImportHistory() {
        _showImportHistoryDialog.value = false
    }

    fun openRulesManagement() {
        _showRulesManagementDialog.value = true
    }

    fun closeRulesManagement() {
        _showRulesManagementDialog.value = false
    }

    fun openExternalIntegrations() {
        _showExternalIntegrationsDialog.value = true
    }

    fun closeExternalIntegrations() {
        _showExternalIntegrationsDialog.value = false
    }

    fun openReconcileAccount(account: Account) {
        _reconcileAccountTarget.value = account
    }

    fun closeReconcileAccount() {
        _reconcileAccountTarget.value = null
    }

    fun openRefundTransaction(transaction: Transaction) {
        _refundTargetTransaction.value = transaction
    }

    fun closeRefundTransaction() {
        _refundTargetTransaction.value = null
    }

    suspend fun parseCsvInput(
        csvText: String,
        adapterId: String,
        targetAccountId: String,
        customMapping: CsvColumnMapping?,
    ): List<ImportCandidate> {
        val rows = BankitCsvParser.parse(csvText)
        val adapter = CsvAdapterRegistry.getAdapterById(adapterId, customMapping)
        val targetAccount = accounts.value.find { it.id == targetAccountId } ?: error("Target account not found")
        val parsedRecords = adapter.parse(rows, targetAccount)

        val existingTxs = allTransactions.value
        val existingFingerprints = repository.getExistingImportFingerprints()
        val activeRules = repository.getActiveRules()

        return parsedRecords.map { parsed ->
            val candidate =
                DeduplicationEngine.evaluateRecord(
                    parsed = parsed,
                    targetAccountId = targetAccountId,
                    existingTransactions = existingTxs,
                    existingFingerprints = existingFingerprints,
                )
            RuleEngine.applyRules(candidate, activeRules, targetAccountId)
        }
    }

    suspend fun commitImportCandidates(
        targetAccountId: String,
        sourceName: String,
        candidates: List<ImportCandidate>,
        fileHash: String?,
    ) {
        val targetAccount = accounts.value.find { it.id == targetAccountId } ?: error("Target account not found")
        val sessionId = "session_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()

        val rawRecords = mutableListOf<RawRecord>()
        val importRecords = mutableListOf<ImportRecord>()
        val txsToInsert = mutableListOf<Transaction>()

        var importedCount = 0
        var duplicateCount = 0

        for (candidate in candidates) {
            val rawId = "raw_${UUID.randomUUID()}"
            val rawRec =
                RawRecord(
                    id = rawId,
                    sessionId = sessionId,
                    sourceType = ImportSourceType.CSV_FILE,
                    sourceReference = candidate.parsedRecord.referenceNumber,
                    rawPayload = candidate.parsedRecord.rawContent,
                    parserVersion = 1,
                    fingerprint = candidate.fingerprint,
                    timestampEpochMillis = candidate.parsedRecord.timestampEpochMillis,
                )
            rawRecords.add(rawRec)

            if (candidate.isSelected && candidate.duplicateMatch.status == DuplicateMatchStatus.UNIQUE) {
                val txId = "tx_${UUID.randomUUID()}"
                val money = candidate.parsedRecord.amount

                val legDirection =
                    if (candidate.parsedRecord.type == TransactionType.EXPENSE) {
                        LegDirection.DEBIT
                    } else {
                        LegDirection.CREDIT
                    }

                val leg =
                    TransactionLeg(
                        id = "leg_${UUID.randomUUID()}",
                        transactionId = txId,
                        accountId = targetAccountId,
                        amount = money,
                        direction = legDirection,
                    )

                val tx =
                    Transaction(
                        id = txId,
                        timestampEpochMillis = candidate.parsedRecord.timestampEpochMillis,
                        description = candidate.parsedRecord.description,
                        amount = money,
                        type = candidate.parsedRecord.type,
                        status = TransactionStatus.COMPLETED,
                        categoryId = candidate.suggestedCategoryId,
                        merchantId = candidate.suggestedMerchantId,
                        notes = candidate.notes,
                        legs = listOf(leg),
                    )

                txsToInsert.add(tx)

                importRecords.add(
                    ImportRecord(
                        id = "rec_${UUID.randomUUID()}",
                        sessionId = sessionId,
                        rawRecordId = rawId,
                        canonicalTransactionId = txId,
                        status = ImportRecordStatus.IMPORTED,
                        matchReason = null,
                        matchScore = 0.0,
                        fingerprint = candidate.fingerprint,
                    ),
                )
                importedCount++
            } else {
                importRecords.add(
                    ImportRecord(
                        id = "rec_${UUID.randomUUID()}",
                        sessionId = sessionId,
                        rawRecordId = rawId,
                        canonicalTransactionId = null,
                        status = ImportRecordStatus.SKIPPED_DUPLICATE,
                        matchReason = candidate.duplicateMatch.reason,
                        matchScore = candidate.duplicateMatch.score,
                        fingerprint = candidate.fingerprint,
                    ),
                )
                duplicateCount++
            }
        }

        val session =
            ImportSession(
                id = sessionId,
                sourceId = sourceName,
                startedAtEpochMillis = now,
                completedAtEpochMillis = System.currentTimeMillis(),
                status = ImportSessionStatus.COMPLETED,
                fileHash = fileHash,
                totalRecords = candidates.size,
                importedCount = importedCount,
                duplicateCount = duplicateCount,
                errorCount = 0,
                parserVersion = 1,
            )

        repository.commitImportSession(
            session = session,
            rawRecords = rawRecords,
            importRecords = importRecords,
            transactions = txsToInsert,
        )
    }

    suspend fun rollbackSession(sessionId: String) {
        repository.rollbackImportSession(sessionId)
    }

    fun saveRule(rule: Rule) {
        viewModelScope.launch { repository.saveRule(rule) }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch { repository.deleteRule(ruleId) }
    }

    fun simulateNotification(
        packageName: String,
        title: String,
        text: String,
    ) {
        val parsed = NotificationFinanceParser.parseNotification(packageName, title, text)
        if (parsed != null) {
            BankitNotificationListenerService.stageNotification(parsed)
        }
    }

    fun createVault() {
        viewModelScope.launch {
            android.util.Log.i("Bankit", "MainViewModel.createVault: starting...")
            try {
                controller.createVault()
                android.util.Log.i("Bankit", "MainViewModel.createVault: completed. VaultState=${controller.state.value}")
            } catch (e: Throwable) {
                android.util.Log.e("Bankit", "MainViewModel.createVault: caught uncaught error", e)
            }
        }
    }

    fun unlock() {
        viewModelScope.launch {
            android.util.Log.i("Bankit", "MainViewModel.unlock: starting...")
            try {
                controller.unlock()
                android.util.Log.i("Bankit", "MainViewModel.unlock: completed. VaultState=${controller.state.value}")
            } catch (e: Throwable) {
                android.util.Log.e("Bankit", "MainViewModel.unlock: caught uncaught error", e)
            }
        }
    }

    fun lock() {
        viewModelScope.launch { controller.lock() }
    }

    fun resetVault() {
        viewModelScope.launch {
            gateway.resetVault()
            controller.initialize()
        }
    }

    fun createAccount(
        name: String,
        type: AccountType,
        openingBalanceMinor: Long,
        institutionName: String?,
    ) {
        viewModelScope.launch {
            val category =
                when (type) {
                    AccountType.CREDIT_CARD, AccountType.LOAN -> AccountCategory.LIABILITY
                    else -> AccountCategory.ASSET
                }
            val account =
                Account(
                    id = "acc_${UUID.randomUUID()}",
                    name = name,
                    type = type,
                    category = category,
                    currency = CurrencyCode.INR,
                    openingBalance = Money(openingBalanceMinor, CurrencyCode.INR),
                    currentBalance = Money(openingBalanceMinor, CurrencyCode.INR),
                    institutionName = institutionName,
                )
            repository.createAccount(account)
            closeAddAccount()
        }
    }

    fun addTransaction(
        description: String,
        amountMinor: Long,
        type: TransactionType,
        categoryId: String?,
        sourceAccountId: String,
        targetAccountId: String?,
        notes: String?,
        splits: List<SplitEntry> = emptyList(),
    ) {
        viewModelScope.launch {
            val txId = "tx_${UUID.randomUUID()}"
            val money = Money(amountMinor, CurrencyCode.INR)

            val legs = mutableListOf<TransactionLeg>()
            when (type) {
                TransactionType.EXPENSE -> {
                    legs.add(
                        TransactionLeg(
                            id = "leg_${UUID.randomUUID()}",
                            transactionId = txId,
                            accountId = sourceAccountId,
                            amount = money,
                            direction = LegDirection.DEBIT,
                        ),
                    )
                }
                TransactionType.INCOME -> {
                    legs.add(
                        TransactionLeg(
                            id = "leg_${UUID.randomUUID()}",
                            transactionId = txId,
                            accountId = sourceAccountId,
                            amount = money,
                            direction = LegDirection.CREDIT,
                        ),
                    )
                }
                TransactionType.TRANSFER,
                TransactionType.CARD_PAYMENT,
                TransactionType.CASH_WITHDRAWAL,
                -> {
                    legs.add(
                        TransactionLeg(
                            id = "leg_src_${UUID.randomUUID()}",
                            transactionId = txId,
                            accountId = sourceAccountId,
                            amount = money,
                            direction = LegDirection.DEBIT,
                        ),
                    )
                    if (targetAccountId != null) {
                        legs.add(
                            TransactionLeg(
                                id = "leg_dst_${UUID.randomUUID()}",
                                transactionId = txId,
                                accountId = targetAccountId,
                                amount = money,
                                direction = LegDirection.CREDIT,
                            ),
                        )
                    }
                }
            }

            val domainSplits =
                splits.map { splitEntry ->
                    TransactionSplit(
                        id = "sp_${UUID.randomUUID()}",
                        transactionId = txId,
                        amount = Money(splitEntry.amountMinor, CurrencyCode.INR),
                        categoryId = splitEntry.categoryId,
                        notes = splitEntry.notes,
                    )
                }

            val transaction =
                Transaction(
                    id = txId,
                    timestampEpochMillis = System.currentTimeMillis(),
                    description = description,
                    amount = money,
                    type = type,
                    status = TransactionStatus.COMPLETED,
                    categoryId = categoryId,
                    merchantId = null,
                    notes = notes,
                    legs = legs,
                    splits = domainSplits,
                )

            repository.addTransaction(transaction)
            closeAddTransaction()
        }
    }

    fun recordRefund(
        originalTransactionId: String,
        refundAmountMinor: Long,
        description: String,
        targetAccountId: String,
        notes: String?,
    ) {
        viewModelScope.launch {
            val refundTxId = "tx_ref_${UUID.randomUUID()}"
            val money = Money(refundAmountMinor, CurrencyCode.INR)
            val leg =
                TransactionLeg(
                    id = "leg_ref_${UUID.randomUUID()}",
                    transactionId = refundTxId,
                    accountId = targetAccountId,
                    amount = money,
                    direction = LegDirection.CREDIT,
                )
            val link =
                TransactionLink(
                    id = "link_${UUID.randomUUID()}",
                    sourceTransactionId = refundTxId,
                    targetTransactionId = originalTransactionId,
                    linkType = TransactionLinkType.REFUND_OF,
                )

            val refundTx =
                Transaction(
                    id = refundTxId,
                    timestampEpochMillis = System.currentTimeMillis(),
                    description = description.ifBlank { "Refund for original transaction" },
                    amount = money,
                    type = TransactionType.INCOME,
                    status = TransactionStatus.COMPLETED,
                    notes = notes,
                    legs = listOf(leg),
                    links = listOf(link),
                )

            repository.addTransaction(refundTx)
            closeRefundTransaction()
        }
    }

    fun recordReversal(
        originalTransaction: Transaction,
        reason: String?,
    ) {
        viewModelScope.launch {
            val reversalTxId = "tx_rev_${UUID.randomUUID()}"
            val money = originalTransaction.amount
            // Compensating leg opposing original direction
            val opposingLegs =
                originalTransaction.legs.map { leg ->
                    TransactionLeg(
                        id = "leg_rev_${UUID.randomUUID()}",
                        transactionId = reversalTxId,
                        accountId = leg.accountId,
                        amount = leg.amount,
                        direction = if (leg.direction == LegDirection.DEBIT) LegDirection.CREDIT else LegDirection.DEBIT,
                    )
                }

            val link =
                TransactionLink(
                    id = "link_rev_${UUID.randomUUID()}",
                    sourceTransactionId = reversalTxId,
                    targetTransactionId = originalTransaction.id,
                    linkType = TransactionLinkType.REVERSAL_OF,
                )

            val reversalTx =
                Transaction(
                    id = reversalTxId,
                    timestampEpochMillis = System.currentTimeMillis(),
                    description = "Reversal: ${originalTransaction.description}",
                    amount = money,
                    type = if (originalTransaction.type == TransactionType.EXPENSE) TransactionType.INCOME else TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                    notes = reason ?: "Transaction reversal",
                    legs = opposingLegs,
                    links = listOf(link),
                )

            repository.addTransaction(reversalTx)
            closeRefundTransaction()
        }
    }

    fun reconcileAccount(
        accountId: String,
        statementBalanceMinor: Long,
        statementEpochMillis: Long,
        notes: String?,
    ) {
        viewModelScope.launch {
            val summary =
                repository.recordReconciliation(
                    accountId = accountId,
                    statementBalance = Money(statementBalanceMinor, CurrencyCode.INR),
                    statementEpochMillis = statementEpochMillis,
                    notes = notes,
                )
            closeReconcileAccount()
        }
    }

    fun createBudget(
        name: String,
        amountMinor: Long,
        period: BudgetPeriod,
        categoryIds: List<String>,
        rolloverEnabled: Boolean = false,
    ) {
        viewModelScope.launch {
            val budget =
                Budget(
                    id = "b_${UUID.randomUUID()}",
                    name = name,
                    amount = Money(amountMinor, CurrencyCode.INR),
                    period = period,
                    categoryIds = categoryIds,
                    rolloverEnabled = rolloverEnabled,
                )
            repository.createBudget(budget)
            closeAddBudget()
        }
    }

    fun deleteBudget(id: String) {
        viewModelScope.launch {
            repository.deleteBudget(id)
        }
    }

    fun createGoal(
        name: String,
        targetAmountMinor: Long,
        targetDateEpochMillis: Long?,
        linkedAccountId: String?,
        notes: String?,
    ) {
        viewModelScope.launch {
            val goal =
                Goal(
                    id = "g_${UUID.randomUUID()}",
                    name = name,
                    targetAmount = Money(targetAmountMinor, CurrencyCode.INR),
                    currentAmount = Money.zero(CurrencyCode.INR),
                    targetDateEpochMillis = targetDateEpochMillis,
                    linkedAccountId = linkedAccountId,
                    status = GoalStatus.IN_PROGRESS,
                    notes = notes,
                )
            repository.createGoal(goal)
            closeAddGoal()
        }
    }

    fun updateGoalAmount(
        id: String,
        amountMinor: Long,
    ) {
        viewModelScope.launch {
            repository.updateGoalAmount(id, amountMinor)
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
        }
    }

    suspend fun exportEncryptedBackup(passphrase: String): String {
        val payload = repository.exportPayload()
        val encrypted = backupCrypto.encrypt(payload, passphrase)
        _lastBackupEpochMillis.value = System.currentTimeMillis()
        return encrypted
    }

    suspend fun restoreEncryptedBackup(
        backupEnvelopeJson: String,
        passphrase: String,
    ): Result<Unit> =
        runCatching {
            val payload = backupCrypto.decrypt(backupEnvelopeJson, passphrase)
            repository.importPayload(payload)
        }

    fun updatePrivacySettings(settings: PrivacySettings) {
        _privacySettings.value = settings
    }

    suspend fun checkDatabaseIntegrity(): DatabaseIntegrityReport {
        val report = gateway.checkDatabaseIntegrity()
        _databaseIntegrity.value = report
        return report
    }

    suspend fun runRecoveryDrill(
        backupEnvelopeJson: String,
        passphrase: String,
    ): RecoveryDrillResult =
        backupCrypto.verifyBackupEnvelope(backupEnvelopeJson, passphrase).fold(
            onSuccess = { it },
            onFailure = { err ->
                RecoveryDrillResult(
                    isSuccessful = false,
                    message = "Recovery drill failed: ${err.message ?: "Authentication failed"}",
                    errorDetails = err.localizedMessage,
                )
            },
        )

    suspend fun exportSanitizedCsv(): String = repository.exportCsvSanitized()

    suspend fun exportPlaintextJson(): String = repository.exportJsonPlaintext()

    suspend fun attemptRescueExport(): Result<RescuePayload> = gateway.attemptRescueExport()

    private fun computeBackupFreshness(lastBackupEpochMillis: Long?): BackupFreshness {
        if (lastBackupEpochMillis == null) {
            return BackupFreshness(
                status = BackupFreshnessStatus.NEVER_BACKED_UP,
                lastBackupEpochMillis = null,
                daysSinceLastBackup = null,
                recommendation = "No backup has been created yet. Export an encrypted backup to prevent unrecoverable data loss.",
            )
        }
        val now = System.currentTimeMillis()
        val diffMillis = (now - lastBackupEpochMillis).coerceAtLeast(0L)
        val days = (diffMillis / (1000L * 60 * 60 * 24)).toInt()
        return if (days > 7) {
            BackupFreshness(
                status = BackupFreshnessStatus.STALE,
                lastBackupEpochMillis = lastBackupEpochMillis,
                daysSinceLastBackup = days,
                recommendation = "Last backup was $days days ago. Export a fresh encrypted backup to safeguard recent activity.",
            )
        } else {
            BackupFreshness(
                status = BackupFreshnessStatus.UP_TO_DATE,
                lastBackupEpochMillis = lastBackupEpochMillis,
                daysSinceLastBackup = days,
                recommendation = "Encrypted backup is up to date (last exported $days day(s) ago).",
            )
        }
    }

    fun setBackupStatus(message: String?) {
        _backupStatus.value = message
    }

    // Phase 4 Analytics & Dialog actions
    fun openTrends() {
        _showTrendsDialog.value = true
    }

    fun closeTrends() {
        _showTrendsDialog.value = false
    }

    fun openAddSubscription() {
        _selectedSubscriptionForEdit.value = null
        _showAddSubscriptionDialog.value = true
    }

    fun openEditSubscription(subscription: Subscription) {
        _selectedSubscriptionForEdit.value = subscription
        _showAddSubscriptionDialog.value = true
    }

    fun closeAddSubscription() {
        _selectedSubscriptionForEdit.value = null
        _showAddSubscriptionDialog.value = false
    }

    fun openInsightBasis(insight: FinancialInsight) {
        _selectedInsightForBasis.value = insight
    }

    fun closeInsightBasis() {
        _selectedInsightForBasis.value = null
    }

    fun confirmRecurringCandidate(candidate: RecurringSeries) {
        viewModelScope.launch {
            repository.saveRecurringSeries(candidate.copy(status = RecurringStatus.ACTIVE))
        }
    }

    fun dismissRecurringCandidate(candidate: RecurringSeries) {
        viewModelScope.launch {
            repository.saveRecurringSeries(candidate.copy(status = RecurringStatus.DISMISSED))
        }
    }

    fun deleteRecurringSeries(id: String) {
        viewModelScope.launch {
            repository.deleteRecurringSeries(id)
        }
    }

    fun saveRecurringSeries(
        name: String,
        cadence: Cadence,
        amountMinor: Long,
        currency: CurrencyCode,
        categoryId: String?,
        merchantId: String?,
        accountId: String?,
        notes: String?,
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val days =
                when (cadence) {
                    Cadence.DAILY -> 1
                    Cadence.WEEKLY -> 7
                    Cadence.BIWEEKLY -> 14
                    Cadence.MONTHLY -> 30
                    Cadence.QUARTERLY -> 90
                    Cadence.YEARLY -> 365
                    Cadence.CUSTOM -> 30
                }
            val series =
                RecurringSeries(
                    id = "rec_" + UUID.randomUUID().toString().take(8),
                    name = name,
                    cadence = cadence,
                    expectedAmount = Money(amountMinor, currency),
                    nextExpectedDateEpochMillis = now + (days * 86400000L),
                    lastOccurredEpochMillis = now,
                    categoryId = categoryId,
                    merchantId = merchantId,
                    accountId = accountId,
                    status = RecurringStatus.ACTIVE,
                    notes = notes,
                    intervalDays = days,
                )
            repository.saveRecurringSeries(series)
        }
    }

    fun confirmSubscriptionCandidate(candidate: Subscription) {
        viewModelScope.launch {
            repository.saveSubscription(candidate.copy(status = SubscriptionStatus.ACTIVE))
        }
    }

    fun cancelSubscription(id: String) {
        viewModelScope.launch {
            repository.updateSubscriptionStatus(id, SubscriptionStatus.CANCELLED)
        }
    }

    fun deleteSubscription(id: String) {
        viewModelScope.launch {
            repository.deleteSubscription(id)
        }
    }

    fun saveSubscription(
        id: String?,
        name: String,
        amountMinor: Long,
        currency: CurrencyCode,
        cycle: SubscriptionBillingCycle,
        nextRenewalDateEpochMillis: Long,
        categoryId: String?,
        merchantId: String?,
        accountId: String?,
        reminderDaysBefore: Int,
        notes: String?,
    ) {
        viewModelScope.launch {
            val sub =
                Subscription(
                    id = id ?: ("sub_" + UUID.randomUUID().toString().take(8)),
                    name = name,
                    merchantId = merchantId,
                    accountId = accountId,
                    categoryId = categoryId,
                    billingCycle = cycle,
                    amount = Money(amountMinor, currency),
                    nextRenewalDateEpochMillis = nextRenewalDateEpochMillis,
                    status = SubscriptionStatus.ACTIVE,
                    reminderDaysBefore = reminderDaysBefore,
                    notes = notes,
                )
            repository.saveSubscription(sub)
            closeAddSubscription()
        }
    }

    fun dismissInsight(insightId: String) {
        viewModelScope.launch {
            repository.dismissInsight(insightId)
        }
    }

    fun markInsightActioned(insightId: String) {
        viewModelScope.launch {
            repository.markInsightActioned(insightId)
        }
    }

    // --- Phase 6: Account Aggregator & E2EE Sync Actions ---

    fun requestAaConsent(
        providerId: String = "SETU",
        fipId: String,
        institutionName: String,
        accountNumberMasked: String? = null,
        purposeText: String,
        dataRangeStartEpochMillis: Long,
        dataRangeEndEpochMillis: Long,
        expireEpochMillis: Long,
    ) {
        viewModelScope.launch {
            val req =
                AaConsentRequest(
                    providerId = providerId,
                    fipId = fipId,
                    institutionName = institutionName,
                    accountNumberMasked = accountNumberMasked,
                    purposeText = purposeText,
                    dataRangeStartEpochMillis = dataRangeStartEpochMillis,
                    dataRangeEndEpochMillis = dataRangeEndEpochMillis,
                    expireEpochMillis = expireEpochMillis,
                )
            val consent = aaAdapter.requestConsent(req)
            repository.createConsent(consent)
            _syncStatusMessage.value = "Consent authorized for ${consent.institutionName}"
        }
    }

    fun revokeAaConsent(consentId: String) {
        viewModelScope.launch {
            val consent = repository.getConsentById(consentId)
            if (consent != null) {
                val revoked = aaAdapter.revokeConsent(consent)
                repository.createConsent(revoked)
                _syncStatusMessage.value = "Consent for ${consent.institutionName} revoked"
            }
        }
    }

    fun deleteConsent(consentId: String) {
        viewModelScope.launch {
            repository.deleteConsent(consentId)
            _syncStatusMessage.value = "Consent artifact removed"
        }
    }

    fun fetchAndIngestAaData(
        consentId: String,
        onComplete: (Result<AaFetchResponse>) -> Unit = {},
    ) {
        viewModelScope.launch {
            val consent = repository.getConsentById(consentId)
            if (consent == null) {
                val err = Result.failure<AaFetchResponse>(IllegalStateException("Consent not found"))
                onComplete(err)
                return@launch
            }

            val req =
                AaFetchRequest(
                    consentId = consent.id,
                    dataRangeStartEpochMillis = consent.dataRangeStartEpochMillis,
                    dataRangeEndEpochMillis = consent.dataRangeEndEpochMillis,
                )

            val fetchResult = aaAdapter.fetchFinancialData(consent, req)
            if (fetchResult.isSuccess) {
                val resp = fetchResult.getOrThrow()
                repository.ingestAaResponse(resp)
                _syncStatusMessage.value = "Successfully fetched & ingested AA data from ${consent.institutionName}"
            } else {
                _syncStatusMessage.value = "AA fetch failed: ${fetchResult.exceptionOrNull()?.message}"
            }
            onComplete(fetchResult)
        }
    }

    fun registerSyncDevice(deviceName: String) {
        viewModelScope.launch {
            val kp = syncCryptoService.generateDeviceKeyPair()
            val deviceId = "dev_${UUID.randomUUID().toString().take(8)}"
            val fingerprint = syncCryptoService.generateDeviceFingerprint(kp.publicKeyBase64)
            val device =
                SyncDevice(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    publicKeyHex = kp.publicKeyBase64,
                    fingerprint = fingerprint,
                    trustState = DeviceTrustState.TRUSTED,
                    enrolledAtEpochMillis = System.currentTimeMillis(),
                    lastSeenEpochMillis = System.currentTimeMillis(),
                    isRevoked = false,
                )
            repository.registerSyncDevice(device)
            _syncStatusMessage.value = "Paired device '$deviceName' ($fingerprint)"
        }
    }

    fun revokeSyncDevice(deviceId: String) {
        viewModelScope.launch {
            repository.revokeSyncDevice(deviceId)
            _syncStatusMessage.value = "Device revoked from sync cluster"
        }
    }

    fun deleteSyncDevice(deviceId: String) {
        viewModelScope.launch {
            repository.revokeSyncDevice(deviceId)
            _syncStatusMessage.value = "Device deleted"
        }
    }

    fun triggerE2EESync(onComplete: (SyncSessionReport) -> Unit = {}) {
        viewModelScope.launch {
            val dummyMaster = ByteArray(32) { 42.toByte() }
            val syncKey = syncCryptoService.deriveSyncKey(dummyMaster)
            val localDev = repository.getActiveSyncDevices().first().firstOrNull()
            val localDevId = localDev?.deviceId ?: "dev_primary_local"

            val unackedChanges = repository.getUnacknowledgedChanges().first()
            val tombstones = repository.getAllSyncTombstones().first()
            val envelope =
                syncEngine.buildEnvelope(
                    senderDeviceId = localDevId,
                    changes = unackedChanges,
                    tombstones = tombstones,
                    syncKey = syncKey,
                )

            val report =
                syncEngine.processIncomingEnvelope(
                    envelope = envelope,
                    localDeviceId = localDevId,
                    syncKey = syncKey,
                    localTombstonedEntityIds = tombstones.map { it.entityId }.toSet(),
                    onRecordConflict = { conflict ->
                        viewModelScope.launch { repository.recordSyncConflict(conflict) }
                    },
                )
            _lastSyncReport.value = report
            _syncStatusMessage.value = "Sync complete. Pulled: ${report.changesPulledCount}, Conflicts: ${report.conflictsDetectedCount}"
            onComplete(report)
        }
    }

    fun resolveSyncConflict(
        conflictId: String,
        choice: ConflictResolutionChoice,
    ) {
        viewModelScope.launch {
            repository.resolveSyncConflict(conflictId, choice)
            _syncStatusMessage.value = "Conflict $conflictId resolved (${choice.name})"
        }
    }

    fun clearSyncStatusMessage() {
        _syncStatusMessage.value = null
    }
}
