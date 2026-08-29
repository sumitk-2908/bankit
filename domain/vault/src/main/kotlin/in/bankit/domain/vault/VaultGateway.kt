package `in`.bankit.domain.vault

interface VaultGateway {
    suspend fun inspect(): VaultInspection

    suspend fun create(): Result<Unit>

    suspend fun unlock(): Result<Unit>

    suspend fun lock()
}

sealed interface VaultInspection {
    data object Empty : VaultInspection

    data object Ready : VaultInspection

    data class RecoveryRequired(
        val reason: RecoveryReason,
    ) : VaultInspection
}
