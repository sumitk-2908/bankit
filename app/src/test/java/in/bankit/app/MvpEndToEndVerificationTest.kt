package `in`.bankit.app

import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.FinanceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MvpEndToEndVerificationTest {
    private val backupCrypto = BackupCryptoService()

    @Test
    fun `full MVP user lifecycle journey from creation to multi-account ledger to encrypted backup and restore`() {
        val now = System.currentTimeMillis()
        val dayMillis = 86_400_000L

        // STEP 1: Categories Setup
        val foodCat = Category("cat_food", "Food & Groceries", CategoryType.EXPENSE, "🍔", "#FF5722")
        val billsCat = Category("cat_bills", "Bills & Utilities", CategoryType.EXPENSE, "💡", "#2196F3")
        val salaryCat = Category("cat_salary", "Salary", CategoryType.INCOME, "💼", "#4CAF50")
        val categories = listOf(foodCat, billsCat, salaryCat)

        // STEP 2: Account Creation
        // Checking: Initial ₹50,000
        var checking =
            Account(
                id = "acc_chk",
                name = "Salary Checking",
                type = AccountType.CHECKING,
                category = AccountCategory.ASSET,
                currency = CurrencyCode.INR,
                openingBalance = Money(50_000_00L, CurrencyCode.INR),
                currentBalance = Money(50_000_00L, CurrencyCode.INR),
            )
        // Savings: Initial ₹30,000
        var savings =
            Account(
                id = "acc_sav",
                name = "Emergency Savings",
                type = AccountType.SAVINGS,
                category = AccountCategory.ASSET,
                currency = CurrencyCode.INR,
                openingBalance = Money(30_000_00L, CurrencyCode.INR),
                currentBalance = Money(30_000_00L, CurrencyCode.INR),
            )
        // Credit Card: Initial ₹10,000 outstanding balance
        var creditCard =
            Account(
                id = "acc_cc",
                name = "Reward Credit Card",
                type = AccountType.CREDIT_CARD,
                category = AccountCategory.LIABILITY,
                currency = CurrencyCode.INR,
                openingBalance = Money(10_000_00L, CurrencyCode.INR),
                currentBalance = Money(10_000_00L, CurrencyCode.INR),
            )
        // Cash: Initial ₹2,000
        var cashWallet =
            Account(
                id = "acc_cash",
                name = "Cash in Wallet",
                type = AccountType.CASH,
                category = AccountCategory.ASSET,
                currency = CurrencyCode.INR,
                openingBalance = Money(2_000_00L, CurrencyCode.INR),
                currentBalance = Money(2_000_00L, CurrencyCode.INR),
            )

        val transactions = mutableListOf<Transaction>()

        // STEP 3: Add Income (₹80,000 Salary to Checking)
        val salaryTx =
            Transaction(
                id = "tx_sal",
                timestampEpochMillis = now - 20 * dayMillis,
                description = "Monthly Salary Credit",
                amount = Money(80_000_00L, CurrencyCode.INR),
                type = TransactionType.INCOME,
                status = TransactionStatus.COMPLETED,
                categoryId = salaryCat.id,
                legs =
                    listOf(
                        TransactionLeg(
                            "leg_sal",
                            "tx_sal",
                            checking.id,
                            Money(80_000_00L, CurrencyCode.INR),
                            LegDirection.CREDIT,
                        ),
                    ),
            )
        transactions.add(salaryTx)
        checking = checking.copy(currentBalance = checking.currentBalance + Money(80_000_00L, CurrencyCode.INR))

        // STEP 4: Add Expense with Split (₹5,000 supermarket split: 3.5k food, 1.5k utilities)
        val splitTx =
            Transaction(
                id = "tx_supermarket",
                timestampEpochMillis = now - 15 * dayMillis,
                description = "Supermarket Shopping",
                amount = Money(5_000_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
                categoryId = foodCat.id,
                legs =
                    listOf(
                        TransactionLeg(
                            "leg_sp",
                            "tx_supermarket",
                            checking.id,
                            Money(5_000_00L, CurrencyCode.INR),
                            LegDirection.DEBIT,
                        ),
                    ),
                splits =
                    listOf(
                        TransactionSplit(
                            "sp1",
                            "tx_supermarket",
                            Money(3_500_00L, CurrencyCode.INR),
                            foodCat.id,
                            "Groceries",
                        ),
                        TransactionSplit(
                            "sp2",
                            "tx_supermarket",
                            Money(1_500_00L, CurrencyCode.INR),
                            billsCat.id,
                            "Cleaning Supplies",
                        ),
                    ),
            )
        transactions.add(splitTx)
        checking = checking.copy(currentBalance = checking.currentBalance - Money(5_000_00L, CurrencyCode.INR))

        // STEP 5: Internal Transfer (₹20,000 from Checking to Savings)
        val transferTx =
            Transaction(
                id = "tx_sav_transfer",
                timestampEpochMillis = now - 10 * dayMillis,
                description = "Savings Deposit",
                amount = Money(20_000_00L, CurrencyCode.INR),
                type = TransactionType.TRANSFER,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            "leg_tr_src",
                            "tx_sav_transfer",
                            checking.id,
                            Money(20_000_00L, CurrencyCode.INR),
                            LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            "leg_tr_dst",
                            "tx_sav_transfer",
                            savings.id,
                            Money(20_000_00L, CurrencyCode.INR),
                            LegDirection.CREDIT,
                        ),
                    ),
            )
        transactions.add(transferTx)
        checking = checking.copy(currentBalance = checking.currentBalance - Money(20_000_00L, CurrencyCode.INR))
        savings = savings.copy(currentBalance = savings.currentBalance + Money(20_000_00L, CurrencyCode.INR))

        // STEP 6: Credit Card Payment (₹10,000 from Checking to settle Credit Card)
        val cardPaymentTx =
            Transaction(
                id = "tx_cc_settlement",
                timestampEpochMillis = now - 8 * dayMillis,
                description = "Credit Card Settlement",
                amount = Money(10_000_00L, CurrencyCode.INR),
                type = TransactionType.CARD_PAYMENT,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            "leg_pay_src",
                            "tx_cc_settlement",
                            checking.id,
                            Money(10_000_00L, CurrencyCode.INR),
                            LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            "leg_pay_dst",
                            "tx_cc_settlement",
                            creditCard.id,
                            Money(10_000_00L, CurrencyCode.INR),
                            LegDirection.CREDIT,
                        ),
                    ),
            )
        transactions.add(cardPaymentTx)
        checking = checking.copy(currentBalance = checking.currentBalance - Money(10_000_00L, CurrencyCode.INR))
        creditCard = creditCard.copy(currentBalance = creditCard.currentBalance - Money(10_000_00L, CurrencyCode.INR))

        // STEP 7: Cash Withdrawal (₹2,000 from Checking to Cash Wallet)
        val cashWithdrawTx =
            Transaction(
                id = "tx_cash_atm",
                timestampEpochMillis = now - 5 * dayMillis,
                description = "ATM Withdrawal",
                amount = Money(2_000_00L, CurrencyCode.INR),
                type = TransactionType.CASH_WITHDRAWAL,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            "leg_w_src",
                            "tx_cash_atm",
                            checking.id,
                            Money(2_000_00L, CurrencyCode.INR),
                            LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            "leg_w_dst",
                            "tx_cash_atm",
                            cashWallet.id,
                            Money(2_000_00L, CurrencyCode.INR),
                            LegDirection.CREDIT,
                        ),
                    ),
            )
        transactions.add(cashWithdrawTx)
        checking = checking.copy(currentBalance = checking.currentBalance - Money(2_000_00L, CurrencyCode.INR)) // 95k - 2k = 93k
        cashWallet = cashWallet.copy(currentBalance = cashWallet.currentBalance + Money(2_000_00L, CurrencyCode.INR)) // 2k + 2k = 4k

        // STEP 8: Create Budget & Goal
        val foodBudget =
            Budget(
                id = "b_food",
                name = "Food Budget",
                amount = Money(10_000_00L, CurrencyCode.INR),
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf(foodCat.id),
            )
        val emergencyGoal =
            Goal(
                id = "g_emergency",
                name = "Emergency Fund Goal",
                targetAmount = Money(100_000_00L, CurrencyCode.INR),
                currentAmount = savings.currentBalance,
                linkedAccountId = savings.id,
                status = GoalStatus.IN_PROGRESS,
            )

        val accounts = listOf(checking, savings, creditCard, cashWallet)

        // STEP 9: Compute & Validate Home Summary
        val summary =
            FinanceEngine.computeSummary(
                accounts = accounts,
                transactions = transactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        // Assets = 93k (Checking) + 50k (Savings) + 4k (Cash) = ₹1,47,000
        assertEquals(147_000_00L, summary.totalAssets.minorUnits)
        // Liabilities = ₹0 (Credit Card paid off)
        assertEquals(0L, summary.totalLiabilities.minorUnits)
        // Net Worth = ₹1,47,000
        assertEquals(147_000_00L, summary.netWorth.minorUnits)
        // Monthly Spending = ₹5,000 (transfers, card payments, cash withdrawals excluded!)
        assertEquals(5_000_00L, summary.monthlySpending.minorUnits)
        // Monthly Income = ₹80,000
        assertEquals(80_000_00L, summary.monthlyIncome.minorUnits)
        // Net Cash Flow / Savings = 80k - 5k = ₹75,000
        assertEquals(75_000_00L, summary.netCashFlow.minorUnits)

        // STEP 10: Validate Budget & Goal Calculations
        val budgetProgress =
            FinanceEngine.computeBudgetProgress(
                budget = foodBudget,
                transactions = transactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )
        // Food budget spent = ₹3,500 (from split), remaining = ₹6,500
        assertEquals(3_500_00L, budgetProgress.spentAmount.minorUnits)
        assertEquals(6_500_00L, budgetProgress.remainingAmount.minorUnits)
        assertEquals(35.0, budgetProgress.percentUsed, 0.001)

        val goalProgress =
            FinanceEngine.computeGoalProgress(
                goal = emergencyGoal,
                accounts = accounts,
                transactions = transactions,
            )
        assertEquals(50_000_00L, goalProgress.remainingAmount.minorUnits)
        assertEquals(50.0, goalProgress.progressPercentage, 0.001)

        // STEP 11: Export Encrypted Backup
        val backupPayload =
            BackupPayload(
                exportedAtEpochMillis = now,
                schemaVersion = 7,
                accounts = accounts,
                categories = categories,
                transactions = transactions,
                budgets = listOf(foodBudget),
                goals = listOf(emergencyGoal),
            )

        val passphrase = "EndToEndVerificationPassphrase#2026"
        val encryptedEnvelope = backupCrypto.encrypt(backupPayload, passphrase)
        assertNotNull(encryptedEnvelope)

        // STEP 12: Simulate Fresh Device Restore
        val restoredPayload = backupCrypto.decrypt(encryptedEnvelope, passphrase)
        val restoredSummary =
            FinanceEngine.computeSummary(
                accounts = restoredPayload.accounts,
                transactions = restoredPayload.transactions,
                periodStartEpochMillis = now - 30 * dayMillis,
                periodEndEpochMillis = now,
            )

        // Verify restored ledger math is 100% identical
        assertEquals(summary.netWorth.minorUnits, restoredSummary.netWorth.minorUnits)
        assertEquals(summary.totalAssets.minorUnits, restoredSummary.totalAssets.minorUnits)
        assertEquals(summary.totalLiabilities.minorUnits, restoredSummary.totalLiabilities.minorUnits)
        assertEquals(summary.monthlySpending.minorUnits, restoredSummary.monthlySpending.minorUnits)
        assertEquals(summary.monthlyIncome.minorUnits, restoredSummary.monthlyIncome.minorUnits)
        assertEquals(summary.netCashFlow.minorUnits, restoredSummary.netCashFlow.minorUnits)
    }
}
