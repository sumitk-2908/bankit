package `in`.bankit.domain.vault

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class VaultController(
    private val gateway: VaultGateway,
) {
    private val mutableState = MutableStateFlow<VaultState>(VaultState.Locked)
    private val transitionMutex = Mutex()
    private val fallbackReason = RecoveryReason.DATABASE_OPEN_FAILED
    val state: StateFlow<VaultState> = mutableState.asStateFlow()

    suspend fun initialize() =
        transitionMutex.withLock {
            mutableState.value =
                when (val inspection = gateway.inspect()) {
                    VaultInspection.Empty -> VaultState.Uninitialized
                    VaultInspection.Ready -> VaultState.Locked
                    is VaultInspection.RecoveryRequired -> VaultState.RecoveryRequired(inspection.reason)
                }
        }

    suspend fun createVault() =
        transitionMutex.withLock {
            check(mutableState.value == VaultState.Uninitialized)
            mutableState.value = VaultState.Unlocking
            gateway.create().fold(
                onSuccess = { mutableState.value = VaultState.Unlocked },
                onFailure = { error -> mutableState.value = stateAfterCreationFailure(error) },
            )
        }

    suspend fun unlock() =
        transitionMutex.withLock {
            check(mutableState.value == VaultState.Locked)
            mutableState.value = VaultState.Unlocking
            gateway.unlock().fold(
                onSuccess = { mutableState.value = VaultState.Unlocked },
                onFailure = { error ->
                    mutableState.value = VaultState.RecoveryRequired(reasonFor(error))
                },
            )
        }

    suspend fun lock() =
        transitionMutex.withLock {
            when (mutableState.value) {
                VaultState.Uninitialized,
                VaultState.Locked,
                is VaultState.RecoveryRequired,
                is VaultState.Corrupted,
                -> return@withLock
                else -> {
                    gateway.lock()
                    mutableState.value = VaultState.Locked
                }
            }
        }

    private suspend fun stateAfterCreationFailure(error: Throwable): VaultState =
        when (val inspection = runCatching { gateway.inspect() }.getOrNull()) {
            VaultInspection.Empty -> VaultState.Uninitialized
            VaultInspection.Ready -> VaultState.Locked
            is VaultInspection.RecoveryRequired -> VaultState.RecoveryRequired(inspection.reason)
            null -> VaultState.RecoveryRequired(reasonFor(error))
        }

    private fun reasonFor(error: Throwable): RecoveryReason = (error as? VaultAccessException)?.reason ?: fallbackReason
}
