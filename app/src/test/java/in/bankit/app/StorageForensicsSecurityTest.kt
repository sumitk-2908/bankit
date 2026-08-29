package `in`.bankit.app

import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageForensicsSecurityTest {
    private val backupCrypto = BackupCryptoService()

    @Test
    fun encryptedBackupEnvelope_containsNoPlaintextFinancialCanaries() {
        val sensitiveCanary = "CANARY_SECRET_ACCOUNT_998877"
        val sensitiveDescription = "CONFIDENTIAL_PAYROLL_TX_443322"

        val payload =
            BackupPayload(
                exportedAtEpochMillis = System.currentTimeMillis(),
                schemaVersion = 5,
                accounts =
                    listOf(
                        Account(
                            id = "acc_canary",
                            name = sensitiveCanary,
                            type = AccountType.CHECKING,
                            category = AccountCategory.ASSET,
                            currency = CurrencyCode.INR,
                            openingBalance = Money(100000_00L, CurrencyCode.INR),
                            currentBalance = Money(100000_00L, CurrencyCode.INR),
                        ),
                    ),
                categories =
                    listOf(
                        Category(
                            id = "cat_1",
                            name = "Income",
                            type = CategoryType.INCOME,
                            icon = "💰",
                            colorHex = "#4CAF50",
                        ),
                    ),
                transactions =
                    listOf(
                        Transaction(
                            id = "tx_canary",
                            timestampEpochMillis = 1700000000000L,
                            description = sensitiveDescription,
                            amount = Money(50000_00L, CurrencyCode.INR),
                            type = TransactionType.INCOME,
                            status = TransactionStatus.COMPLETED,
                            categoryId = "cat_1",
                            notes = "SUPER_SECRET_PAYROLL_NOTE",
                        ),
                    ),
            )

        val passphrase = "MasterPassphrase2026!"
        val encryptedEnvelope = backupCrypto.encrypt(payload, passphrase)

        // Storage Forensics Check: Verify ciphertext envelope contains zero plaintext canary strings
        assertFalse("Account canary must not appear in encrypted envelope", encryptedEnvelope.contains(sensitiveCanary))
        assertFalse("Transaction canary must not appear in encrypted envelope", encryptedEnvelope.contains(sensitiveDescription))
        assertFalse("Secret note must not appear in encrypted envelope", encryptedEnvelope.contains("SUPER_SECRET_PAYROLL_NOTE"))

        // Verify envelope is properly structured with version and base64 fields
        assertTrue(encryptedEnvelope.contains("\"version\":1"))
        assertTrue(encryptedEnvelope.contains("ciphertextBase64"))
        assertTrue(encryptedEnvelope.contains("authTagBase64"))
    }
}
