package `in`.bankit.domain.vault

sealed interface VaultState {
    data object Uninitialized : VaultState

    data object Locked : VaultState

    data object Unlocking : VaultState

    data object Unlocked : VaultState

    data object Migrating : VaultState

    data class RecoveryRequired(
        val reason: RecoveryReason,
    ) : VaultState

    data class Corrupted(
        val canOpenReadOnly: Boolean,
    ) : VaultState
}

enum class RecoveryReason {
    KEY_INVALIDATED,
    KEY_MATERIAL_MISSING,
    DATABASE_OPEN_FAILED,
}

class VaultAccessException(
    val reason: RecoveryReason,
    cause: Throwable? = null,
) : Exception("Vault access failed: $reason", cause)
