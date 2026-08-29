package `in`.bankit.app

import `in`.bankit.core.crypto.BackupCryptoService
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.AutoLockTimeout
import `in`.bankit.core.model.BackupPayload
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.PrivacySettings
import `in`.bankit.core.model.RescuePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseIntegrityRescueTest {
    private val backupCrypto = BackupCryptoService()

    @Test
    fun recoveryDrill_verifiesIntactPayloadCorrectly() {
        val payload =
            BackupPayload(
                exportedAtEpochMillis = 1000L,
                schemaVersion = 5,
                accounts =
                    listOf(
                        Account(
                            "a1",
                            "Savings",
                            AccountType.SAVINGS,
                            AccountCategory.ASSET,
                            CurrencyCode.INR,
                            Money(1000, CurrencyCode.INR),
                            Money(1000, CurrencyCode.INR),
                        ),
                        Account(
                            "a2",
                            "Checking",
                            AccountType.CHECKING,
                            AccountCategory.ASSET,
                            CurrencyCode.INR,
                            Money(2000, CurrencyCode.INR),
                            Money(2000, CurrencyCode.INR),
                        ),
                    ),
                categories =
                    listOf(
                        Category("c1", "Food", CategoryType.EXPENSE, "🍔", "#FF5722"),
                    ),
            )

        val passphrase = "SecurePassword123!"
        val envelope = backupCrypto.encrypt(payload, passphrase)

        val drillResult = backupCrypto.verifyBackupEnvelope(envelope, passphrase)
        assertTrue(drillResult.isSuccess)
        val result = drillResult.getOrThrow()
        assertTrue(result.isSuccessful)
        assertEquals(2, result.accountCount)
        assertEquals(5, result.schemaVersion)
    }

    @Test
    fun recoveryDrill_withWrongPassphrase_reportsFailure() {
        val payload =
            BackupPayload(
                exportedAtEpochMillis = 1000L,
                schemaVersion = 5,
            )

        val envelope = backupCrypto.encrypt(payload, "CorrectPassphrase")
        val drillResult = backupCrypto.verifyBackupEnvelope(envelope, "WrongPassphrase")
        assertFalse(drillResult.isSuccess)
    }

    @Test
    fun privacySettings_defaults_areSecure() {
        val defaultSettings = PrivacySettings()
        assertTrue("Screen protection must be enabled by default", defaultSettings.isScreenProtectionEnabled)
        assertTrue("Clipboard guard must be enabled by default", defaultSettings.isClipboardGuardEnabled)
        assertEquals(AutoLockTimeout.IMMEDIATE, defaultSettings.autoLockTimeout)
    }

    @Test
    fun rescuePayload_instantiation_preservesAllSalvagableEntities() {
        val rescue =
            RescuePayload(
                rescuedAtEpochMillis = 5000L,
                accounts =
                    listOf(
                        Account(
                            "a1",
                            "Salvaged Account",
                            AccountType.CASH,
                            AccountCategory.ASSET,
                            CurrencyCode.INR,
                            Money(500, CurrencyCode.INR),
                            Money(500, CurrencyCode.INR),
                        ),
                    ),
            )

        assertNotNull(rescue.warning)
        assertEquals(1, rescue.accounts.size)
        assertEquals("Salvaged Account", rescue.accounts.first().name)
    }
}
