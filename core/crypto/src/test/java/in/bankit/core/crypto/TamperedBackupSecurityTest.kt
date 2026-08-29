package `in`.bankit.core.crypto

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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TamperedBackupSecurityTest {
    private val service = BackupCryptoService()

    private val samplePayload =
        BackupPayload(
            exportedAtEpochMillis = 1000L,
            schemaVersion = 5,
            accounts =
                listOf(
                    Account(
                        id = "acc_1",
                        name = "Axis Savings",
                        type = AccountType.SAVINGS,
                        category = AccountCategory.ASSET,
                        currency = CurrencyCode.INR,
                        openingBalance = Money(5000_00L, CurrencyCode.INR),
                        currentBalance = Money(5000_00L, CurrencyCode.INR),
                    ),
                ),
            categories =
                listOf(
                    Category(
                        id = "cat_1",
                        name = "Utilities",
                        type = CategoryType.EXPENSE,
                        icon = "⚡",
                        colorHex = "#FF9800",
                    ),
                ),
            transactions =
                listOf(
                    Transaction(
                        id = "tx_1",
                        timestampEpochMillis = 1000L,
                        description = "Electricity Bill",
                        amount = Money(1200_00L, CurrencyCode.INR),
                        type = TransactionType.EXPENSE,
                        status = TransactionStatus.COMPLETED,
                        categoryId = "cat_1",
                    ),
                ),
        )

    private val passphrase = "UltraSecurePassword2026!"

    @Test
    fun verifyBackupEnvelope_validBackup_passesDrill() {
        val envelope = service.encrypt(samplePayload, passphrase)
        val result = service.verifyBackupEnvelope(envelope, passphrase)

        assertTrue(result.isSuccess)
        val drill = result.getOrThrow()
        assertTrue(drill.isSuccessful)
        assertEquals(1, drill.accountCount)
        assertEquals(1, drill.transactionCount)
        assertEquals(5, drill.schemaVersion)
        assertTrue(drill.message.contains("verified successfully", ignoreCase = true))
    }

    @Test
    fun decrypt_withTamperedAuthTag_failsAuthentication() {
        val envelope = service.encrypt(samplePayload, passphrase)
        val b64 = Base64.getDecoder()
        val encoder = Base64.getEncoder()

        val tamperedEnvelope =
            envelope.replace(Regex("""("authTagBase64":\s*")([^"]+)""")) { match ->
                val tagBytes = b64.decode(match.groupValues[2])
                tagBytes[0] = (tagBytes[0].toInt() xor 0xFF).toByte() // flip bits
                "${match.groupValues[1]}${encoder.encodeToString(tagBytes)}"
            }

        assertThrows(IllegalArgumentException::class.java) {
            service.decrypt(tamperedEnvelope, passphrase)
        }

        val drillResult = service.verifyBackupEnvelope(tamperedEnvelope, passphrase)
        assertFalse(drillResult.isSuccess)
    }

    @Test
    fun decrypt_withTruncatedCiphertext_failsAuthentication() {
        val envelope = service.encrypt(samplePayload, passphrase)
        val b64 = Base64.getDecoder()
        val encoder = Base64.getEncoder()

        val tamperedEnvelope =
            envelope.replace(Regex("""("ciphertextBase64":\s*")([^"]+)""")) { match ->
                val cipherBytes = b64.decode(match.groupValues[2])
                val truncated = cipherBytes.copyOfRange(0, cipherBytes.size / 2)
                "${match.groupValues[1]}${encoder.encodeToString(truncated)}"
            }

        assertThrows(IllegalArgumentException::class.java) {
            service.decrypt(tamperedEnvelope, passphrase)
        }
    }

    @Test
    fun decrypt_withTamperedSaltOrIv_failsAuthentication() {
        val envelope = service.encrypt(samplePayload, passphrase)
        val tamperedSalt =
            envelope.replace(Regex("""("saltBase64":\s*")([^"]+)""")) { match ->
                "${match.groupValues[1]}AAAAAAAAAAAA"
            }

        assertThrows(IllegalArgumentException::class.java) {
            service.decrypt(tamperedSalt, passphrase)
        }
    }

    @Test
    fun decrypt_withUnsupportedVersion_throwsException() {
        val envelope = service.encrypt(samplePayload, passphrase)
        val futureVersionEnvelope = envelope.replace(Regex(""""version"\s*:\s*1"""), "\"version\":999")

        assertThrows(IllegalArgumentException::class.java) {
            service.decrypt(futureVersionEnvelope, passphrase)
        }
    }

    @Test
    fun decrypt_withEmptyPassphrase_throwsException() {
        val envelope = service.encrypt(samplePayload, passphrase)
        assertThrows(IllegalArgumentException::class.java) {
            service.decrypt(envelope, "")
        }
    }
}
