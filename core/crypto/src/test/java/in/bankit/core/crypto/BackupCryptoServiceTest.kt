package `in`.bankit.core.crypto

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPeriod
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalStatus
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Merchant
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLeg
import `in`.bankit.core.model.TransactionLink
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionSplit
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoServiceTest {
    private val service = BackupCryptoService()

    @Test
    fun encryptAndDecrypt_roundTripSucceeds() {
        val payload = """{"accounts":[{"id":"acc_1","name":"SBI"}],"transactions":[]}"""
        val passphrase = "CorrectHorseBatteryStaple123!"

        val encryptedEnvelope = service.encryptPayload(payload, passphrase)
        assertNotEquals(payload, encryptedEnvelope)

        val decryptedPayload = service.decryptPayload(encryptedEnvelope, passphrase)
        assertEquals(payload, decryptedPayload)
    }

    @Test
    fun encryptAndDecrypt_fullPayloadWithPhase2Entities_roundTripSucceeds() {
        val account =
            Account(
                id = "acc_1",
                name = "HDFC Checking",
                type = AccountType.CHECKING,
                category = AccountCategory.ASSET,
                currency = CurrencyCode.INR,
                openingBalance = Money(10000_00L, CurrencyCode.INR),
                currentBalance = Money(8500_00L, CurrencyCode.INR),
            )

        val category =
            Category(
                id = "cat_1",
                name = "Groceries",
                type = CategoryType.EXPENSE,
                icon = "🛒",
                colorHex = "#4CAF50",
            )

        val merchant =
            Merchant(
                id = "merch_1",
                canonicalName = "DMart",
                defaultCategoryId = "cat_1",
            )

        val split =
            TransactionSplit(
                id = "sp_1",
                transactionId = "tx_1",
                amount = Money(1500_00L, CurrencyCode.INR),
                categoryId = "cat_1",
            )

        val leg =
            TransactionLeg(
                id = "leg_1",
                transactionId = "tx_1",
                accountId = "acc_1",
                amount = Money(1500_00L, CurrencyCode.INR),
                direction = LegDirection.DEBIT,
            )

        val link =
            TransactionLink(
                id = "link_1",
                sourceTransactionId = "tx_2",
                targetTransactionId = "tx_1",
                linkType = TransactionLinkType.REFUND_OF,
            )

        val transaction =
            Transaction(
                id = "tx_1",
                timestampEpochMillis = 1000L,
                description = "DMart Groceries",
                amount = Money(1500_00L, CurrencyCode.INR),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.RECONCILED,
                categoryId = "cat_1",
                merchantId = "merch_1",
                legs = listOf(leg),
                splits = listOf(split),
                links = listOf(link),
            )

        val budget =
            Budget(
                id = "b_1",
                name = "Monthly Food",
                amount = Money(10000_00L, CurrencyCode.INR),
                period = BudgetPeriod.MONTHLY,
                categoryIds = listOf("cat_1"),
            )

        val goal =
            Goal(
                id = "g_1",
                name = "Vacation",
                targetAmount = Money(50000_00L, CurrencyCode.INR),
                currentAmount = Money(15000_00L, CurrencyCode.INR),
                status = GoalStatus.IN_PROGRESS,
            )

        val snapshot =
            BalanceSnapshot(
                id = "snap_1",
                accountId = "acc_1",
                timestampEpochMillis = 2000L,
                balance = Money(8500_00L, CurrencyCode.INR),
                source = "STATEMENT_RECONCILIATION",
            )

        val payload =
            BackupPayload(
                exportedAtEpochMillis = 5000L,
                schemaVersion = 4,
                accounts = listOf(account),
                categories = listOf(category),
                merchants = listOf(merchant),
                transactions = listOf(transaction),
                budgets = listOf(budget),
                goals = listOf(goal),
                balanceSnapshots = listOf(snapshot),
                transactionLinks = listOf(link),
            )

        val passphrase = "SecurePhase2Passphrase!"
        val encryptedEnvelope = service.encrypt(payload, passphrase)
        val decryptedPayload = service.decrypt(encryptedEnvelope, passphrase)

        assertEquals(payload.schemaVersion, decryptedPayload.schemaVersion)
        assertEquals(payload.accounts, decryptedPayload.accounts)
        assertEquals(payload.budgets, decryptedPayload.budgets)
        assertEquals(payload.goals, decryptedPayload.goals)
        assertEquals(payload.balanceSnapshots, decryptedPayload.balanceSnapshots)
        assertEquals(payload.transactions, decryptedPayload.transactions)
        assertEquals(payload.transactionLinks, decryptedPayload.transactionLinks)
    }

    @Test
    fun decrypt_withWrongPassphrase_throwsException() {
        val payload = """{"secret":"financial_data"}"""
        val passphrase = "SecretPassword1"
        val wrongPassphrase = "SecretPassword2"

        val encryptedEnvelope = service.encryptPayload(payload, passphrase)

        assertThrows(IllegalArgumentException::class.java) {
            service.decryptPayload(encryptedEnvelope, wrongPassphrase)
        }
    }

    @Test
    fun decrypt_withTamperedCiphertext_throwsException() {
        val payload = """{"secret":"financial_data"}"""
        val passphrase = "SecretPassword1"

        val encryptedEnvelope = service.encryptPayload(payload, passphrase)
        val tamperedEnvelope =
            encryptedEnvelope.replace(Regex("""("ciphertextBase64":\s*")([^"]+)""")) { match ->
                val oldVal = match.groupValues[2]
                val flipped = if (oldVal.startsWith("a")) "b" + oldVal.substring(1) else "a" + oldVal.substring(1)
                "${match.groupValues[1]}$flipped"
            }

        assertThrows(IllegalArgumentException::class.java) {
            service.decryptPayload(tamperedEnvelope, passphrase)
        }
    }
}
