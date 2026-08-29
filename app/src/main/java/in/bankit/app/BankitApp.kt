package `in`.bankit.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.bankit.app.ui.AccountsScreen
import `in`.bankit.app.ui.AddAccountDialog
import `in`.bankit.app.ui.AddBudgetDialog
import `in`.bankit.app.ui.AddGoalDialog
import `in`.bankit.app.ui.AddTransactionDialog
import `in`.bankit.app.ui.HomeScreen
import `in`.bankit.app.ui.PlanScreen
import `in`.bankit.app.ui.ReconcileAccountDialog
import `in`.bankit.app.ui.RefundReversalDialog
import `in`.bankit.app.ui.SettingsScreen
import `in`.bankit.app.ui.TransactionsScreen
import `in`.bankit.domain.vault.RecoveryReason
import `in`.bankit.domain.vault.VaultState

@Composable
fun BankitApp(
    viewModel: MainViewModel,
    requestCreateVault: () -> Unit,
    requestUnlock: () -> Unit,
) {
    val state by viewModel.vaultState.collectAsStateWithLifecycle()
    when (val current = state) {
        VaultState.Uninitialized -> OnboardingScreen(requestCreateVault)
        VaultState.Locked -> LockedScreen(requestUnlock)
        VaultState.Unlocking, VaultState.Migrating -> ProgressScreen()
        VaultState.Unlocked -> MainAppShell(viewModel)
        is VaultState.RecoveryRequired ->
            RecoveryScreen(
                reason = current.reason,
                onResetVault = viewModel::resetVault,
                onRunIntegrityCheck = viewModel::checkDatabaseIntegrity,
                onAttemptSalvageExport = viewModel::attemptRescueExport,
                onRestoreBackup = viewModel::restoreEncryptedBackup,
            )
        is VaultState.Corrupted ->
            CorruptedScreen(
                canOpenReadOnly = current.canOpenReadOnly,
                onResetVault = viewModel::resetVault,
                onRunIntegrityCheck = viewModel::checkDatabaseIntegrity,
                onAttemptSalvageExport = viewModel::attemptRescueExport,
                onRestoreBackup = viewModel::restoreEncryptedBackup,
            )
    }
}

@Composable
private fun MainAppShell(viewModel: MainViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val isMasked by viewModel.isBalanceMasked.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            AppTopBar(
                isMasked = isMasked,
                onToggleMask = viewModel::toggleBalanceMask,
                onLock = viewModel::lock,
            )
        },
        bottomBar = {
            AppBottomBar(
                currentTab = currentTab,
                onTabSelect = viewModel::selectTab,
            )
        },
        floatingActionButton = {
            if (currentTab == NavTab.HOME || currentTab == NavTab.TRANSACTIONS) {
                FloatingActionButton(onClick = viewModel::openAddTransaction) {
                    Text("+", style = MaterialTheme.typography.headlineMedium)
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            AppTabContent(viewModel = viewModel, currentTab = currentTab, isMasked = isMasked)
        }
    }

    AppDialogsHost(viewModel)
}

@Composable
private fun AppTopBar(
    isMasked: Boolean,
    onToggleMask: () -> Unit,
    onLock: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("Bankit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Encrypted Local Vault", style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleMask) {
                Text(if (isMasked) "Reveal" else "Mask")
            }
            OutlinedButton(onClick = onLock) {
                Text("Lock")
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    currentTab: NavTab,
    onTabSelect: (NavTab) -> Unit,
) {
    NavigationBar {
        NavigationBarItem(
            selected = currentTab == NavTab.HOME,
            onClick = { onTabSelect(NavTab.HOME) },
            icon = { Text("🏠") },
            label = { Text("Home") },
        )
        NavigationBarItem(
            selected = currentTab == NavTab.TRANSACTIONS,
            onClick = { onTabSelect(NavTab.TRANSACTIONS) },
            icon = { Text("📋") },
            label = { Text("Timeline") },
        )
        NavigationBarItem(
            selected = currentTab == NavTab.ACCOUNTS,
            onClick = { onTabSelect(NavTab.ACCOUNTS) },
            icon = { Text("🏦") },
            label = { Text("Accounts") },
        )
        NavigationBarItem(
            selected = currentTab == NavTab.PLAN,
            onClick = { onTabSelect(NavTab.PLAN) },
            icon = { Text("🎯") },
            label = { Text("Plan") },
        )
        NavigationBarItem(
            selected = currentTab == NavTab.SETTINGS,
            onClick = { onTabSelect(NavTab.SETTINGS) },
            icon = { Text("⚙️") },
            label = { Text("Settings") },
        )
    }
}

@Composable
private fun AppTabContent(
    viewModel: MainViewModel,
    currentTab: NavTab,
    isMasked: Boolean,
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val recentTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val financeSummary by viewModel.financeSummary.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val selectedAccount by viewModel.accountFilter.collectAsStateWithLifecycle()
    val budgetProgresses by viewModel.budgetProgresses.collectAsStateWithLifecycle()
    val budgetPacings by viewModel.budgetPacings.collectAsStateWithLifecycle()
    val goalProgresses by viewModel.goalProgresses.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val upcomingPayments by viewModel.upcomingPayments.collectAsStateWithLifecycle()
    val monthComparison by viewModel.monthComparison.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val candidateSubscriptions by viewModel.candidateSubscriptions.collectAsStateWithLifecycle()
    val recurringSeries by viewModel.recurringSeries.collectAsStateWithLifecycle()
    val candidateRecurringSeries by viewModel.candidateRecurringSeries.collectAsStateWithLifecycle()

    val securityStatus by viewModel.securityStatus.collectAsStateWithLifecycle()
    val privacySettings by viewModel.privacySettings.collectAsStateWithLifecycle()

    when (currentTab) {
        NavTab.HOME ->
            HomeScreen(
                summary = financeSummary,
                accounts = accounts,
                recentTransactions = recentTransactions,
                insights = insights,
                upcomingPayments = upcomingPayments,
                monthComparison = monthComparison,
                isMasked = isMasked,
                onToggleMask = viewModel::toggleBalanceMask,
                onAddTransactionClick = viewModel::openAddTransaction,
                onAddAccountClick = viewModel::openAddAccount,
                onViewAllTransactions = { viewModel.selectTab(NavTab.TRANSACTIONS) },
                onOpenTrendsClick = viewModel::openTrends,
                onOpenInsightBasis = viewModel::openInsightBasis,
                onDismissInsight = viewModel::dismissInsight,
            )

        NavTab.TRANSACTIONS ->
            TransactionsScreen(
                transactions = filteredTransactions,
                categories = categories,
                accounts = accounts,
                searchQuery = searchQuery,
                onSearchQueryChange = viewModel::setSearchQuery,
                selectedCategoryId = selectedCategory,
                onSelectCategory = viewModel::setCategoryFilter,
                selectedAccountId = selectedAccount,
                onSelectAccount = viewModel::setAccountFilter,
                onDeleteTransaction = viewModel::deleteTransaction,
                onAdjustTransaction = viewModel::openRefundTransaction,
                isMasked = isMasked,
            )

        NavTab.ACCOUNTS ->
            AccountsScreen(
                accounts = accounts,
                isMasked = isMasked,
                onAddAccountClick = viewModel::openAddAccount,
                onReconcileClick = viewModel::openReconcileAccount,
            )

        NavTab.PLAN ->
            PlanScreen(
                budgetProgresses = budgetProgresses,
                budgetPacings = budgetPacings,
                goalProgresses = goalProgresses,
                subscriptions = subscriptions,
                candidateSubscriptions = candidateSubscriptions,
                recurringSeries = recurringSeries,
                candidateRecurringSeries = candidateRecurringSeries,
                categories = categories,
                isMasked = isMasked,
                onAddBudgetClick = viewModel::openAddBudget,
                onAddGoalClick = viewModel::openAddGoal,
                onAddSubscriptionClick = viewModel::openAddSubscription,
                onConfirmSubscription = viewModel::confirmSubscriptionCandidate,
                onDeleteSubscription = viewModel::deleteSubscription,
                onConfirmRecurring = viewModel::confirmRecurringCandidate,
                onDismissRecurring = viewModel::dismissRecurringCandidate,
                onDeleteRecurring = viewModel::deleteRecurringSeries,
                onDeleteBudget = viewModel::deleteBudget,
                onDeleteGoal = viewModel::deleteGoal,
            )

        NavTab.SETTINGS ->
            SettingsScreen(
                securityStatus = securityStatus,
                privacySettings = privacySettings,
                onLockClick = viewModel::lock,
                onResetVault = viewModel::resetVault,
                onExportBackup = viewModel::exportEncryptedBackup,
                onRestoreBackup = viewModel::restoreEncryptedBackup,
                onOpenImportWizard = viewModel::openImportWizard,
                onOpenImportHistory = viewModel::openImportHistory,
                onOpenRules = viewModel::openRulesManagement,
                onSimulateNotification = viewModel::simulateNotification,
                onUpdatePrivacySettings = viewModel::updatePrivacySettings,
                onRunIntegrityCheck = viewModel::checkDatabaseIntegrity,
                onRunRecoveryDrill = viewModel::runRecoveryDrill,
                onExportCsvSanitized = viewModel::exportSanitizedCsv,
                onExportJsonPlaintext = viewModel::exportPlaintextJson,
                onAttemptSalvageExport = viewModel::attemptRescueExport,
                onOpenExternalIntegrations = viewModel::openExternalIntegrations,
            )
    }
}

@Composable
private fun AppDialogsHost(viewModel: MainViewModel) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val importSessions by viewModel.importSessions.collectAsStateWithLifecycle()

    val showAddTxDialog by viewModel.showAddTransactionDialog.collectAsStateWithLifecycle()
    val showAddAccDialog by viewModel.showAddAccountDialog.collectAsStateWithLifecycle()
    val showAddBudgetDialog by viewModel.showAddBudgetDialog.collectAsStateWithLifecycle()
    val showAddGoalDialog by viewModel.showAddGoalDialog.collectAsStateWithLifecycle()
    val showImportWizard by viewModel.showImportWizardDialog.collectAsStateWithLifecycle()
    val showImportHistory by viewModel.showImportHistoryDialog.collectAsStateWithLifecycle()
    val showRulesDialog by viewModel.showRulesManagementDialog.collectAsStateWithLifecycle()

    val reconcileTargetAccount by viewModel.reconcileAccountTarget.collectAsStateWithLifecycle()
    val refundTargetTx by viewModel.refundTargetTransaction.collectAsStateWithLifecycle()
    val isMasked by viewModel.isBalanceMasked.collectAsStateWithLifecycle()

    if (showImportWizard) {
        `in`.bankit.app.ui.ImportWizardDialog(
            accounts = accounts,
            categories = categories,
            isMasked = isMasked,
            onDismiss = viewModel::closeImportWizard,
            onParseCsv = { csv, adapterId, targetAcc, mapping ->
                viewModel.parseCsvInput(csv, adapterId, targetAcc, mapping)
            },
            onCommitCandidates = { targetAcc, sourceName, candidates, hash ->
                viewModel.commitImportCandidates(targetAcc, sourceName, candidates, hash)
            },
        )
    }

    if (showImportHistory) {
        `in`.bankit.app.ui.ImportHistoryDialog(
            sessions = importSessions,
            onDismiss = viewModel::closeImportHistory,
            onRollbackSession = { sessionId ->
                viewModel.rollbackSession(sessionId)
            },
        )
    }

    if (showRulesDialog) {
        `in`.bankit.app.ui.RulesManagementDialog(
            rules = rules,
            categories = categories,
            onDismiss = viewModel::closeRulesManagement,
            onSaveRule = viewModel::saveRule,
            onDeleteRule = viewModel::deleteRule,
        )
    }

    if (showAddTxDialog) {
        if (accounts.isEmpty()) {
            AddAccountDialog(
                onDismiss = viewModel::closeAddTransaction,
                onSave = { name, type, bal, inst -> viewModel.createAccount(name, type, bal, inst) },
            )
        } else {
            AddTransactionDialog(
                accounts = accounts,
                categories = categories,
                onDismiss = viewModel::closeAddTransaction,
                onSave = { desc, amt, type, catId, srcAcc, dstAcc, notes, splits ->
                    viewModel.addTransaction(desc, amt, type, catId, srcAcc, dstAcc, notes, splits)
                },
            )
        }
    }

    if (showAddAccDialog) {
        AddAccountDialog(
            onDismiss = viewModel::closeAddAccount,
            onSave = { name, type, bal, inst -> viewModel.createAccount(name, type, bal, inst) },
        )
    }

    if (showAddBudgetDialog) {
        AddBudgetDialog(
            categories = categories,
            onDismiss = viewModel::closeAddBudget,
            onSave = { name, amt, period, catIds, rollover ->
                viewModel.createBudget(name, amt, period, catIds, rollover)
            },
        )
    }

    if (showAddGoalDialog) {
        AddGoalDialog(
            accounts = accounts,
            onDismiss = viewModel::closeAddGoal,
            onSave = { name, targetAmt, targetDate, linkedAcc, notes ->
                viewModel.createGoal(name, targetAmt, targetDate, linkedAcc, notes)
            },
        )
    }

    reconcileTargetAccount?.let { account ->
        ReconcileAccountDialog(
            account = account,
            isMasked = isMasked,
            onDismiss = viewModel::closeReconcileAccount,
            onConfirm = { statementBal, statementDate, notes ->
                viewModel.reconcileAccount(account.id, statementBal, statementDate, notes)
            },
        )
    }

    val showTrends by viewModel.showTrendsDialog.collectAsStateWithLifecycle()
    val showAddSub by viewModel.showAddSubscriptionDialog.collectAsStateWithLifecycle()
    val selectedInsightForBasis by viewModel.selectedInsightForBasis.collectAsStateWithLifecycle()
    val selectedSubForEdit by viewModel.selectedSubscriptionForEdit.collectAsStateWithLifecycle()
    val monthlyTrends by viewModel.monthlyTrends.collectAsStateWithLifecycle()
    val monthComparison by viewModel.monthComparison.collectAsStateWithLifecycle()
    val merchantFrequencies by viewModel.merchantFrequencies.collectAsStateWithLifecycle()
    val insightsList by viewModel.insights.collectAsStateWithLifecycle()

    if (showTrends) {
        `in`.bankit.app.ui.TrendsInsightsDialog(
            trends = monthlyTrends,
            monthComparison = monthComparison,
            merchantFrequencies = merchantFrequencies,
            insights = insightsList,
            categories = categories,
            isMasked = isMasked,
            onDismiss = viewModel::closeTrends,
            onOpenInsightBasis = viewModel::openInsightBasis,
            onDismissInsight = viewModel::dismissInsight,
        )
    }

    if (showAddSub) {
        `in`.bankit.app.ui.AddEditSubscriptionDialog(
            subscription = selectedSubForEdit,
            accounts = accounts,
            categories = categories,
            onDismiss = viewModel::closeAddSubscription,
            onSave = { id, name, amt, curr, cycle, nextDate, catId, merchId, accId, remDays, notes ->
                viewModel.saveSubscription(id, name, amt, curr, cycle, nextDate, catId, merchId, accId, remDays, notes)
            },
        )
    }

    selectedInsightForBasis?.let { insight ->
        `in`.bankit.app.ui.InsightBasisDialog(
            insight = insight,
            onDismiss = viewModel::closeInsightBasis,
        )
    }

    refundTargetTx?.let { tx ->
        RefundReversalDialog(
            transaction = tx,
            accounts = accounts,
            isMasked = isMasked,
            onDismiss = viewModel::closeRefundTransaction,
            onRecordRefund = { refundAmt, desc, targetAcc, notes ->
                viewModel.recordRefund(tx.id, refundAmt, desc, targetAcc, notes)
            },
            onRecordReversal = { reason ->
                viewModel.recordReversal(tx, reason)
            },
        )
    }

    val showExternalIntegrations by viewModel.showExternalIntegrationsDialog.collectAsStateWithLifecycle()
    if (showExternalIntegrations) {
        `in`.bankit.app.ui.ExternalIntegrationsDialog(
            viewModel = viewModel,
            onDismiss = viewModel::closeExternalIntegrations,
        )
    }
}

@Composable
private fun OnboardingScreen(createVault: () -> Unit) {
    SecureCenteredScreen {
        Text("Bankit", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Your financial vault stays on this device. No account or internet connection is required.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Encrypted local database protected by hardware-backed Android Keystore.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Button(onClick = createVault, modifier = Modifier.fillMaxWidth()) {
            Text("Create Local Vault")
        }
    }
}

@Composable
private fun LockedScreen(unlock: () -> Unit) {
    SecureCenteredScreen {
        Text("Vault Locked", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Bankit uses your device security to authorize access to its encrypted database key.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(onClick = unlock, modifier = Modifier.fillMaxWidth()) {
            Text("Unlock Vault")
        }
    }
}

@Composable
private fun ProgressScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun RecoveryScreen(
    reason: RecoveryReason,
    onResetVault: () -> Unit,
    onRunIntegrityCheck: suspend () -> `in`.bankit.core.model.DatabaseIntegrityReport,
    onAttemptSalvageExport: suspend () -> Result<`in`.bankit.core.model.RescuePayload>,
    onRestoreBackup: suspend (String, String) -> Result<Unit>,
) {
    var showRescueDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    SecureCenteredScreen {
        Text("Vault Recovery Required", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(recoveryMessage(reason), color = MaterialTheme.colorScheme.error)
        Text("The app will not overwrite or reset your vault automatically.")

        Button(onClick = { showRescueDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Open Emergency Rescue Tools")
        }
        OutlinedButton(onClick = { showRestoreDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Restore From Backup")
        }
    }

    if (showRescueDialog) {
        `in`.bankit.app.ui.CorruptionRescueDialog(
            onDismiss = { showRescueDialog = false },
            onRunIntegrityCheck = onRunIntegrityCheck,
            onAttemptSalvageExport = onAttemptSalvageExport,
            onOpenRestoreBackup = {
                showRescueDialog = false
                showRestoreDialog = true
            },
            onResetVault = onResetVault,
        )
    }

    if (showRestoreDialog) {
        `in`.bankit.app.ui.RestoreBackupDialog(
            onDismiss = { showRestoreDialog = false },
            onRestoreBackup = onRestoreBackup,
        )
    }
}

@Composable
private fun CorruptedScreen(
    canOpenReadOnly: Boolean,
    onResetVault: () -> Unit,
    onRunIntegrityCheck: suspend () -> `in`.bankit.core.model.DatabaseIntegrityReport,
    onAttemptSalvageExport: suspend () -> Result<`in`.bankit.core.model.RescuePayload>,
    onRestoreBackup: suspend (String, String) -> Result<Unit>,
) {
    var showRescueDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    SecureCenteredScreen {
        Text("Vault Needs Repair", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(if (canOpenReadOnly) "A read-only rescue path is available." else "The vault cannot be opened safely.")

        Button(onClick = { showRescueDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Open Emergency Rescue Tools")
        }
        OutlinedButton(onClick = { showRestoreDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Restore From Backup")
        }
    }

    if (showRescueDialog) {
        `in`.bankit.app.ui.CorruptionRescueDialog(
            onDismiss = { showRescueDialog = false },
            onRunIntegrityCheck = onRunIntegrityCheck,
            onAttemptSalvageExport = onAttemptSalvageExport,
            onOpenRestoreBackup = {
                showRescueDialog = false
                showRestoreDialog = true
            },
            onResetVault = onResetVault,
        )
    }

    if (showRestoreDialog) {
        `in`.bankit.app.ui.RestoreBackupDialog(
            onDismiss = { showRestoreDialog = false },
            onRestoreBackup = onRestoreBackup,
        )
    }
}

@Composable
private fun SecureCenteredScreen(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

private fun recoveryMessage(reason: RecoveryReason): String =
    when (reason) {
        RecoveryReason.KEY_INVALIDATED -> "Device security changed or the key cannot be used."
        RecoveryReason.KEY_MATERIAL_MISSING -> "The database key material is missing."
        RecoveryReason.DATABASE_OPEN_FAILED -> "The encrypted vault could not be opened."
    }
