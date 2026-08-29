package `in`.bankit.app

import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Merchant
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.RuleAction
import `in`.bankit.core.model.RuleActionType
import `in`.bankit.core.model.RuleCondition
import `in`.bankit.core.model.RuleConditionType
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.FinanceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossDeviceBackupRestoreMvpTest {
    private val backupCrypto = BackupCryptoService()
    private val passphrase = "DeviceAMasterPassphrase#2026!"

    @Test
    fun `cross device encrypted backup export and restore preserves 100 percent ledger parity`() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        // 1. Device A: Build full canonical financial ledger
        val deviceAAccounts =
            listOf(
                Account(
                    "acc_chk",
                    "HDFC Salary",
                    AccountType.CHECKING,
                    AccountCategory.ASSET,
                    CurrencyCode.INR,
                    Money(100_000_00L, CurrencyCode.INR),
                    Money(85_000_00L, CurrencyCode.INR),
                ),
                Account(
                    "acc_sav",
                    "SBI Savings",
                    AccountType.SAVINGS,
                    AccountCategory.ASSET,
                    CurrencyCode.INR,
                    Money(50_000_00L, CurrencyCode.INR),
                    Money(65_000_00L, CurrencyCode.INR),
                ),
                Account(
                    "acc_card",
                    "Amazon ICICI Card",
                    AccountType.CREDIT_CARD,
                    AccountCategory.LIABILITY,
                    CurrencyCode.INR,
                    Money(15_000_00L, CurrencyCode.INR),
                    Money(8_000_00L, CurrencyCode.INR),
                ),
                Account(
                    "acc_cash",
                    "Physical Cash",
                    AccountType.CASH,
                    AccountCategory.ASSET,
                    CurrencyCode.INR,
                    Money(3_000_00L, CurrencyCode.INR),
                    Money(5_000_00L, CurrencyCode.INR),
                ),
            )

        val deviceACategories =
            listOf(
                Category("cat_food", "Food", CategoryType.EXPENSE, "🍔", "#FF5722"),
                Category("cat_util", "Utilities", CategoryType.EXPENSE, "💡", "#2196F3"),
                Category("cat_sal", "Salary", CategoryType.INCOME, "💼", "#4CAF50"),
                Category("cat_trav", "Travel", CategoryType.EXPENSE, "✈️", "#9C27B0"),
            )

        val deviceAMerchants =
            listOf(
                Merchant("merch_swiggy", "Swiggy", defaultCategoryId = "cat_food"),
                Merchant("merch_airtel", "Airtel", defaultCategoryId = "cat_util"),
            )

        val deviceATransactions =
            listOf(
                // Expense with splits
                Transaction(
                    id = "tx1",
                    timestampEpochMillis = now - 5 * dayMillis,
                    description = "Grocery & Home Supplies",
                    amount = Money(4_000_00L, CurrencyCode.INR),
                    type = TransactionType.EXPENSE,
                    status = TransactionStatus.COMPLETED,
                    categoryId = "cat_food",
                    legs =
                        listOf(
                            TransactionLeg("leg1", "tx1", "acc_chk", Money(4_000_00L, CurrencyCode.INR), LegDirection.DEBIT),
                        ),
                    splits =
                        listOf(
                            TransactionSplit("sp1", "tx1", Money(3_000_00L, CurrencyCode.INR), "cat_food", "Food items"),
                            TransactionSplit("sp2", "tx1", Money(1_000_00L, CurrencyCode.INR), "cat_util", "Cleaning supplies"),
                        ),
                ),
                // Income
                Transaction(
                    id = "tx2",
                    timestampEpochMillis = now - 15 * dayMillis,
                    description = "Monthly Salary Credit",
                    amount = Money(75_000_00L, CurrencyCode.INR),
                    type = TransactionType.INCOME,
                    status = TransactionStatus.COMPLETED,
                    categoryId = "cat_sal",
                    legs =
                        listOf(
                            TransactionLeg("leg2", "tx2", "acc_chk", Money(75_000_00L, CurrencyCode.INR), LegDirection.CREDIT),
                        ),
                ),
                // Internal Transfer
                Transaction(
                    id = "tx3",
                    timestampEpochMillis = now - 10 * dayMillis,
                    description = "Transfer to Savings",
                    amount = Money(15_000_00L, CurrencyCode.INR),
                    type = TransactionType.TRANSFER,
                    status = TransactionStatus.COMPLETED,
                    legs =
                        listOf(
                            TransactionLeg(
                                "leg3_src",
                                "tx3",
                                "acc_chk",
                                Money(15_000_00L, CurrencyCode.INR),
                                LegDirection.DEBIT,
                            ),
                            TransactionLeg(
                                "leg3_dst",
                                "tx3",
                                "acc_sav",
                                Money(15_000_00L, CurrencyCode.INR),
                                LegDirection.CREDIT,
                            ),
                        ),
                ),
                // Refund linked to earlier expense
                Transaction(
                    id = "tx4",
                    timestampEpochMillis = now - 2 * dayMillis,
                    description = "Flight Cancellation Refund",
                    amount = Money(3_500_00L, CurrencyCode.INR),
                    type = TransactionType.INCOME,
                    status = TransactionStatus.COMPLETED,
                    categoryId = "cat_trav",
                    legs =
                        listOf(
                            TransactionLeg("leg4", "tx4", "acc_chk", Money(3_500_00L, CurrencyCode.INR), LegDirection.CREDIT),
                        ),
                    links =
                        listOf(
                            TransactionLink("link1", "tx4", "tx_earlier_flight", TransactionLinkType.REFUND_OF),
                        ),
                ),
            )

        val deviceABudgets =
            listOf(
                Budget(
                    "b1",
                    "Monthly Food",
                    Money(12_000_00L, CurrencyCode.INR),
                    BudgetPeriod.MONTHLY,
                    listOf("cat_food"),
                ),
            )

        val deviceAGoals =
            listOf(
                Goal(
                    "g1",
                    "Emergency Fund",
                    Money(200_000_00L, CurrencyCode.INR),
                    Money(65_000_00L, CurrencyCode.INR),
                    linkedAccountId = "acc_sav",
                    status = GoalStatus.IN_PROGRESS,
                ),
            )

        val deviceARules =
            listOf(
                Rule(
                    "r1",
                    "Swiggy Rule",
                    1,
                    true,
                    listOf(
                        RuleCondition(RuleConditionType.DESCRIPTION_CONTAINS, "SWIGGY"),
                    ),
                    listOf(
                        RuleAction(RuleActionType.SET_CATEGORY, "cat_food"),
                    ),
                ),
            )

        val deviceASubscriptions =
            listOf(
                Subscription(
                    id = "sub1",
                    name = "Netflix",
                    accountId = "acc_card",
                    categoryId = "cat_util",
                    billingCycle = SubscriptionBillingCycle.MONTHLY,
                    amount = Money(649_00L, CurrencyCode.INR),
                    nextRenewalDateEpochMillis = now + 10 * dayMillis,
                    status = SubscriptionStatus.ACTIVE,
                ),
            )

        val deviceARecurring =
            listOf(
                RecurringSeries(
                    id = "rec1",
                    name = "Broadband",
                    cadence = Cadence.MONTHLY,
                    expectedAmount = Money(1_199_00L, CurrencyCode.INR),
                    nextExpectedDateEpochMillis = now + 15 * dayMillis,
                    lastOccurredEpochMillis = now - 15 * dayMillis,
                    categoryId = "cat_util",
                    status = RecurringStatus.ACTIVE,
                    confidenceScore = 0.95,
                ),
            )

        val payloadDeviceA =
            BackupPayload(
                exportedAtEpochMillis = now,
                schemaVersion = 7,
                accounts = deviceAAccounts,
                categories = deviceACategories,
                merchants = deviceAMerchants,
                transactions = deviceATransactions,
                budgets = deviceABudgets,
                goals = deviceAGoals,
                rules = deviceARules,
                recurringSeries = deviceARecurring,
                subscriptions = deviceASubscriptions,
            )

        // Baseline calculation on Device A
        val summaryA =
            FinanceEngine.computeSummary(
                accounts = deviceAAccounts,
                transactions = deviceATransactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        // 2. Device A: Export Encrypted Backup
        val encryptedEnvelope = backupCrypto.encrypt(payloadDeviceA, passphrase)
        assertNotNull(encryptedEnvelope)
        assertTrue(encryptedEnvelope.contains("ciphertextBase64"))

        // 3. Device B: Receive encrypted backup and decrypt
        val decryptedPayloadDeviceB = backupCrypto.decrypt(encryptedEnvelope, passphrase)

        // 4. Parity verification between Device A and Device B
        assertEquals(payloadDeviceA.schemaVersion, decryptedPayloadDeviceB.schemaVersion)
        assertEquals(deviceAAccounts.size, decryptedPayloadDeviceB.accounts.size)
        assertEquals(deviceACategories.size, decryptedPayloadDeviceB.categories.size)
        assertEquals(deviceAMerchants.size, decryptedPayloadDeviceB.merchants.size)
        assertEquals(deviceATransactions.size, decryptedPayloadDeviceB.transactions.size)
        assertEquals(deviceABudgets.size, decryptedPayloadDeviceB.budgets.size)
        assertEquals(deviceAGoals.size, decryptedPayloadDeviceB.goals.size)
        assertEquals(deviceARules.size, decryptedPayloadDeviceB.rules.size)
        assertEquals(deviceASubscriptions.size, decryptedPayloadDeviceB.subscriptions.size)
        assertEquals(deviceARecurring.size, decryptedPayloadDeviceB.recurringSeries.size)

        // Verify entity details match
        assertEquals("acc_chk", decryptedPayloadDeviceB.accounts.first().id)
        assertEquals(
            85_000_00L,
            decryptedPayloadDeviceB.accounts
                .first()
                .currentBalance.minorUnits,
        )
        assertEquals(
            2,
            decryptedPayloadDeviceB.transactions
                .first()
                .splits.size,
        )
        assertEquals(
            1,
            decryptedPayloadDeviceB.transactions
                .last()
                .links.size,
        )

        // 5. Mathematical metrics recomputed on Device B match Device A exactly
        val summaryB =
            FinanceEngine.computeSummary(
                accounts = decryptedPayloadDeviceB.accounts,
                transactions = decryptedPayloadDeviceB.transactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        assertEquals(summaryA.netWorth.minorUnits, summaryB.netWorth.minorUnits)
        assertEquals(summaryA.totalAssets.minorUnits, summaryB.totalAssets.minorUnits)
        assertEquals(summaryA.totalLiabilities.minorUnits, summaryB.totalLiabilities.minorUnits)
        assertEquals(summaryA.monthlySpending.minorUnits, summaryB.monthlySpending.minorUnits)
        assertEquals(summaryA.monthlyIncome.minorUnits, summaryB.monthlyIncome.minorUnits)
        assertEquals(summaryA.netCashFlow.minorUnits, summaryB.netCashFlow.minorUnits)
    }

    @Test
    fun `recovery drill on encrypted backup validates envelope without decrypting into database`() {
        val payload =
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = 7,
                accounts =
                    listOf(
                        Account(
                            "a1",
                            "Test Account",
                            AccountType.CHECKING,
                            AccountCategory.ASSET,
                            CurrencyCode.INR,
                            Money(5000, CurrencyCode.INR),
                            Money(5000, CurrencyCode.INR),
                        ),
                    ),
            )

        val envelope = backupCrypto.encrypt(payload, passphrase)
        val drillResult = backupCrypto.verifyBackupEnvelope(envelope, passphrase)

        assertTrue(drillResult.isSuccess)
        val result = drillResult.getOrThrow()
        assertTrue(result.isSuccessful)
        assertEquals(1, result.accountCount)
        assertEquals(7, result.schemaVersion)
    }

    @Test
    fun `restore with incorrect passphrase fails securely without disclosing payload`() {
        val payload =
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = 7,
                accounts =
                    listOf(
                        Account(
                            "a1",
                            "Secret Vault Account",
                            AccountType.CHECKING,
                            AccountCategory.ASSET,
                            CurrencyCode.INR,
                            Money(500000, CurrencyCode.INR),
                            Money(500000, CurrencyCode.INR),
                        ),
                    ),
            )

        val envelope = backupCrypto.encrypt(payload, "CorrectPassphrase123")

        val result =
            runCatching {
                backupCrypto.decrypt(envelope, "WrongPassphrase456")
            }

        assertTrue(result.isFailure)
    }

    @Test
    fun `tampered ciphertext in backup envelope fails AEAD authentication`() {
        val payload =
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = 7,
            )

        val envelope = backupCrypto.encrypt(payload, passphrase)
        // Corrupt ciphertext deterministically
        val tamperedEnvelope =
            envelope.replace(Regex("""("ciphertextBase64":\s*")([^"]+)""")) { match ->
                val cipher = match.groupValues[2]
                val corrupted = if (cipher.startsWith("A")) "B" + cipher.substring(1) else "A" + cipher.substring(1)
                "${match.groupValues[1]}$corrupted"
            }

        val result =
            runCatching {
                backupCrypto.decrypt(tamperedEnvelope, passphrase)
            }

        assertTrue(result.isFailure)
    }
}
