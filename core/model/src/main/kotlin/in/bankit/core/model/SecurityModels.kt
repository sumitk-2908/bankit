package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AutoLockTimeout(
    val label: String,
    val timeoutMillis: Long,
) {
    IMMEDIATE("Immediate on exit", 0L),
    ONE_MINUTE("1 minute", 60_000L),
    FIVE_MINUTES("5 minutes", 300_000L),
    FIFTEEN_MINUTES("15 minutes", 900_000L),
    NEVER("Never (Not recommended)", -1L),
}

@Serializable
data class PrivacySettings(
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val isScreenProtectionEnabled: Boolean = true,
    val isClipboardGuardEnabled: Boolean = true,
    val isBiometricAuthPreferred: Boolean = true,
)

@Serializable
enum class BackupFreshnessStatus {
    UP_TO_DATE,
    STALE,
    NEVER_BACKED_UP,
}

@Serializable
data class BackupFreshness(
    val status: BackupFreshnessStatus,
    val lastBackupEpochMillis: Long? = null,
    val daysSinceLastBackup: Int? = null,
    val recommendation: String,
)

@Serializable
data class EnvironmentSecurityStatus(
    val isRootDetected: Boolean,
    val isTestKeysBuild: Boolean,
    val isDangerousPropertiesDetected: Boolean,
    val isHardwareKeystoreSupported: Boolean,
    val advisories: List<String> = emptyList(),
) {
    val isEnvironmentCompromised: Boolean
        get() = isRootDetected || isTestKeysBuild || isDangerousPropertiesDetected
}

@Serializable
data class DatabaseIntegrityReport(
    val isHealthy: Boolean,
    val details: String,
    val checkedAtEpochMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class RecoveryDrillResult(
    val isSuccessful: Boolean,
    val accountCount: Int = 0,
    val transactionCount: Int = 0,
    val budgetCount: Int = 0,
    val goalCount: Int = 0,
    val schemaVersion: Int = 0,
    val exportedAtEpochMillis: Long = 0L,
    val message: String,
    val errorDetails: String? = null,
)

@Serializable
data class SecurityStatus(
    val isDatabaseEncrypted: Boolean = true,
    val databaseEncryptionAlgorithm: String = "SQLCipher 256-bit AES-CBC / PBKDF2",
    val backupEncryptionAlgorithm: String = "AES-256-GCM + PBKDF2-HMAC-SHA256 (100k iters)",
    val isHardwareKeystoreActive: Boolean = true,
    val isScreenProtectionActive: Boolean = true,
    val isZeroNetworkEnforced: Boolean = true,
    val backupFreshness: BackupFreshness,
    val environmentSecurity: EnvironmentSecurityStatus,
    val databaseIntegrity: DatabaseIntegrityReport? = null,
)

@Serializable
data class RescuePayload(
    val rescuedAtEpochMillis: Long = System.currentTimeMillis(),
    val warning: String = "UNENCRYPTED RESCUE DUMP - DO NOT SHARE PUBLICLY",
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val merchants: List<Merchant> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val goals: List<Goal> = emptyList(),
)
