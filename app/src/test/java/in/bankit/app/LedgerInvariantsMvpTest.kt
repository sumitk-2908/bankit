package `in`.bankit.app

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.FinanceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerInvariantsMvpTest {
    private val checkingAccount =
        Account(
            id = "acc_chk",
            name = "HDFC Checking",
            type = AccountType.CHECKING,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money(100_000_00L, CurrencyCode.INR), // ₹1,00,000
            currentBalance = Money(100_000_00L, CurrencyCode.INR),
        )

    private val savingsAccount =
        Account(
            id = "acc_sav",
            name = "SBI Savings",
            type = AccountType.SAVINGS,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money(50_000_00L, CurrencyCode.INR), // ₹50,000
            currentBalance = Money(50_000_00L, CurrencyCode.INR),
        )

    private val creditCardAccount =
        Account(
            id = "acc_cc",
            name = "ICICI Amazon Pay Card",
            type = AccountType.CREDIT_CARD,
            category = AccountCategory.LIABILITY,
            currency = CurrencyCode.INR,
            openingBalance = Money(15_000_00L, CurrencyCode.INR), // ₹15,000 outstanding debt
            currentBalance = Money(15_000_00L, CurrencyCode.INR),
        )

    private val cashWallet =
        Account(
            id = "acc_cash",
            name = "Cash Wallet",
            type = AccountType.CASH,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money(3_000_00L, CurrencyCode.INR), // ₹3,000
            currentBalance = Money(3_000_00L, CurrencyCode.INR),
        )

    @Test
    fun `baseline net worth equals total assets minus total liabilities`() {
        val accounts = listOf(checkingAccount, savingsAccount, creditCardAccount, cashWallet)
        val now = System.currentTimeMillis()
        val summary =
            FinanceEngine.computeSummary(
                accounts = accounts,
                transactions = emptyList(),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Assets = 100k + 50k + 3k = ₹1,53,000
        assertEquals(153_000_00L, summary.totalAssets.minorUnits)
        // Liabilities = ₹15,000
        assertEquals(15_000_00L, summary.totalLiabilities.minorUnits)
        // Net Worth = 153k - 15k = ₹1,38,000
        assertEquals(138_000_00L, summary.netWorth.minorUnits)
        assertEquals(0L, summary.monthlySpending.minorUnits)
        assertEquals(0L, summary.monthlyIncome.minorUnits)
    }

    @Test
    fun `internal transfer between asset accounts preserves net worth and adds zero spend or income`() {
        val now = System.currentTimeMillis()
        val transferAmount = Money(20_000_00L, CurrencyCode.INR) // ₹20,000

        // Checking transfers 20k to Savings
        val transferTx =
            Transaction(
                id = "tx_transfer_01",
                timestampEpochMillis = now,
                description = "Move funds to Savings",
                amount = transferAmount,
                type = TransactionType.TRANSFER,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            id = "leg_src",
                            transactionId = "tx_transfer_01",
                            accountId = checkingAccount.id,
                            amount = transferAmount,
                            direction = LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            id = "leg_dst",
                            transactionId = "tx_transfer_01",
                            accountId = savingsAccount.id,
                            amount = transferAmount,
                            direction = LegDirection.CREDIT,
                        ),
                    ),
            )

        // Update account balances post-transfer
        val updatedChecking =
            checkingAccount.copy(
                currentBalance = checkingAccount.currentBalance - transferAmount, // ₹80,000
            )
        val updatedSavings =
            savingsAccount.copy(
                currentBalance = savingsAccount.currentBalance + transferAmount, // ₹70,000
            )

        val updatedAccounts = listOf(updatedChecking, updatedSavings, creditCardAccount, cashWallet)
        val summary =
            FinanceEngine.computeSummary(
                accounts = updatedAccounts,
                transactions = listOf(transferTx),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Assets = 80k + 70k + 3k = ₹1,53,000 (unchanged)
        assertEquals(153_000_00L, summary.totalAssets.minorUnits)
        // Net Worth = ₹1,38,000 (unchanged)
        assertEquals(138_000_00L, summary.netWorth.minorUnits)
        // Transfers MUST NOT inflate monthly spending or income
        assertEquals(0L, summary.monthlySpending.minorUnits)
        assertEquals(0L, summary.monthlyIncome.minorUnits)
    }

    @Test
    fun `credit card bill payment reduces both assets and liabilities preserving net worth`() {
        val now = System.currentTimeMillis()
        val paymentAmount = Money(10_000_00L, CurrencyCode.INR) // ₹10,000 payment

        // Paying credit card from Checking
        val cardPaymentTx =
            Transaction(
                id = "tx_cc_pay",
                timestampEpochMillis = now,
                description = "Credit Card Bill Payment",
                amount = paymentAmount,
                type = TransactionType.CARD_PAYMENT,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            id = "leg_chk",
                            transactionId = "tx_cc_pay",
                            accountId = checkingAccount.id,
                            amount = paymentAmount,
                            direction = LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            id = "leg_cc",
                            transactionId = "tx_cc_pay",
                            accountId = creditCardAccount.id,
                            amount = paymentAmount,
                            direction = LegDirection.CREDIT,
                        ),
                    ),
            )

        val updatedChecking =
            checkingAccount.copy(
                currentBalance = checkingAccount.currentBalance - paymentAmount, // ₹90,000
            )
        val updatedCard =
            creditCardAccount.copy(
                currentBalance = creditCardAccount.currentBalance - paymentAmount, // Liability drops to ₹5,000
            )

        val updatedAccounts = listOf(updatedChecking, savingsAccount, updatedCard, cashWallet)
        val summary =
            FinanceEngine.computeSummary(
                accounts = updatedAccounts,
                transactions = listOf(cardPaymentTx),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Assets = 90k + 50k + 3k = ₹1,43,000
        assertEquals(143_000_00L, summary.totalAssets.minorUnits)
        // Liabilities = ₹5,000
        assertEquals(5_000_00L, summary.totalLiabilities.minorUnits)
        // Net Worth = 143k - 5k = ₹1,38,000 (unchanged)
        assertEquals(138_000_00L, summary.netWorth.minorUnits)
        // Card payment is NOT a monthly spending expense (the original card swipes were)
        assertEquals(0L, summary.monthlySpending.minorUnits)
    }

    @Test
    fun `cash withdrawal from ATM preserves net worth and is not an expense`() {
        val now = System.currentTimeMillis()
        val withdrawAmount = Money(2_000_00L, CurrencyCode.INR) // ₹2,000

        val withdrawalTx =
            Transaction(
                id = "tx_atm",
                timestampEpochMillis = now,
                description = "ATM Cash Withdrawal",
                amount = withdrawAmount,
                type = TransactionType.CASH_WITHDRAWAL,
                status = TransactionStatus.COMPLETED,
                legs =
                    listOf(
                        TransactionLeg(
                            id = "leg_chk",
                            transactionId = "tx_atm",
                            accountId = checkingAccount.id,
                            amount = withdrawAmount,
                            direction = LegDirection.DEBIT,
                        ),
                        TransactionLeg(
                            id = "leg_cash",
                            transactionId = "tx_atm",
                            accountId = cashWallet.id,
                            amount = withdrawAmount,
                            direction = LegDirection.CREDIT,
                        ),
                    ),
            )

        val updatedChecking =
            checkingAccount.copy(
                currentBalance = checkingAccount.currentBalance - withdrawAmount, // ₹98,000
            )
        val updatedCash =
            cashWallet.copy(
                currentBalance = cashWallet.currentBalance + withdrawAmount, // ₹5,000
            )

        val updatedAccounts = listOf(updatedChecking, savingsAccount, creditCardAccount, updatedCash)
        val summary =
            FinanceEngine.computeSummary(
                accounts = updatedAccounts,
                transactions = listOf(withdrawalTx),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Assets = 98k + 50k + 5k = ₹1,53,000 (unchanged)
        assertEquals(153_000_00L, summary.totalAssets.minorUnits)
        assertEquals(138_000_00L, summary.netWorth.minorUnits)
        assertEquals(0L, summary.monthlySpending.minorUnits)
    }

    @Test
    fun `split transaction integrity validates conservation of amount in minor units`() {
        val totalAmount = Money(4_500_00L, CurrencyCode.INR) // ₹4,500

        val validSplitTx =
            Transaction(
                id = "tx_split_valid",
                timestampEpochMillis = System.currentTimeMillis(),
                description = "Supermarket Shopping",
                amount = totalAmount,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
                splits =
                    listOf(
                        TransactionSplit(
                            id = "sp1",
                            transactionId = "tx_split_valid",
                            amount = Money(3_000_00L, CurrencyCode.INR), // ₹3,000 Groceries
                            categoryId = "cat_groceries",
                        ),
                        TransactionSplit(
                            id = "sp2",
                            transactionId = "tx_split_valid",
                            amount = Money(1_500_00L, CurrencyCode.INR), // ₹1,500 Home Supplies
                            categoryId = "cat_home",
                        ),
                    ),
            )

        assertTrue(FinanceEngine.validateSplitIntegrity(validSplitTx))

        val invalidSplitTx =
            validSplitTx.copy(
                splits =
                    listOf(
                        TransactionSplit(
                            id = "sp1",
                            transactionId = "tx_split_valid",
                            amount = Money(3_000_00L, CurrencyCode.INR),
                            categoryId = "cat_groceries",
                        ),
                        TransactionSplit(
                            id = "sp2",
                            transactionId = "tx_split_valid",
                            amount = Money(1_000_00L, CurrencyCode.INR), // Sum = 4,000 != 4,500
                            categoryId = "cat_home",
                        ),
                    ),
            )

        assertFalse(FinanceEngine.validateSplitIntegrity(invalidSplitTx))
    }

    @Test
    fun `refund links correctly net against spending in the reporting period`() {
        val now = System.currentTimeMillis()
        val expenseAmount = Money(6_000_00L, CurrencyCode.INR) // ₹6,000 flight ticket
        val refundAmount = Money(5_500_00L, CurrencyCode.INR) // ₹5,500 refund received

        val flightTx =
            Transaction(
                id = "tx_flight",
                timestampEpochMillis = now - 86400000L * 5,
                description = "IndiGo Flight Ticket",
                amount = expenseAmount,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
                categoryId = "cat_travel",
            )

        val refundTx =
            Transaction(
                id = "tx_refund",
                timestampEpochMillis = now - 86400000L * 2,
                description = "IndiGo Refund",
                amount = refundAmount,
                type = TransactionType.INCOME,
                status = TransactionStatus.COMPLETED,
                links =
                    listOf(
                        TransactionLink(
                            id = "link_ref",
                            sourceTransactionId = "tx_refund",
                            targetTransactionId = "tx_flight",
                            linkType = TransactionLinkType.REFUND_OF,
                        ),
                    ),
            )

        val accounts = listOf(checkingAccount)
        val summary =
            FinanceEngine.computeSummary(
                accounts = accounts,
                transactions = listOf(flightTx, refundTx),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Net spending = 6,000 - 5,500 = ₹500 (refund nets against spending!)
        assertEquals(500_00L, summary.monthlySpending.minorUnits)
        // Income is NOT inflated by the refund
        assertEquals(0L, summary.monthlyIncome.minorUnits)
        // Net cash flow = 0 - 500 = -₹500
        assertEquals(-500_00L, summary.netCashFlow.minorUnits)
    }

    @Test
    fun `reversal completely excludes reversed transaction and its compensating leg`() {
        val now = System.currentTimeMillis()
        val accidentalAmount = Money(2_500_00L, CurrencyCode.INR) // ₹2,500 accidental charge

        val accidentalTx =
            Transaction(
                id = "tx_accidental",
                timestampEpochMillis = now - 86400000L * 10,
                description = "Duplicate Charge",
                amount = accidentalAmount,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.COMPLETED,
            )

        val reversalTx =
            Transaction(
                id = "tx_reversal",
                timestampEpochMillis = now - 86400000L * 9,
                description = "Reversal: Duplicate Charge",
                amount = accidentalAmount,
                type = TransactionType.INCOME,
                status = TransactionStatus.COMPLETED,
                links =
                    listOf(
                        TransactionLink(
                            id = "link_rev",
                            sourceTransactionId = "tx_reversal",
                            targetTransactionId = "tx_accidental",
                            linkType = TransactionLinkType.REVERSAL_OF,
                        ),
                    ),
            )

        val accounts = listOf(checkingAccount)
        val summary =
            FinanceEngine.computeSummary(
                accounts = accounts,
                transactions = listOf(accidentalTx, reversalTx),
                periodStartEpochMillis = now - 86400000L * 30,
                periodEndEpochMillis = now,
            )

        // Reversed transaction is completely skipped from monthly spending
        assertEquals(0L, summary.monthlySpending.minorUnits)
    }
}
