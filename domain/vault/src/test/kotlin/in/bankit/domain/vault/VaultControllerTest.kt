package `in`.bankit.domain.vault

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VaultControllerTest {
    @Test
    fun `initializes as uninitialized when gateway has no vault`() =
        runTest {
            val gateway = FakeVaultGateway(inspection = VaultInspection.Empty)
            val controller = VaultController(gateway)

            controller.initialize()

            assertEquals(VaultState.Uninitialized, controller.state.value)
        }

    @Test
    fun `initializes as locked when vault is ready`() =
        runTest {
            val controller = VaultController(FakeVaultGateway(inspection = VaultInspection.Ready))

            controller.initialize()

            assertEquals(VaultState.Locked, controller.state.value)
        }

    @Test
    fun `initializes in recovery when key material is incomplete`() =
        runTest {
            val reason = RecoveryReason.KEY_MATERIAL_MISSING
            val controller =
                VaultController(
                    FakeVaultGateway(inspection = VaultInspection.RecoveryRequired(reason)),
                )

            controller.initialize()

            assertEquals(VaultState.RecoveryRequired(reason), controller.state.value)
        }

    @Test
    fun `creation authenticates through gateway and unlocks`() =
        runTest {
            val gateway = FakeVaultGateway(inspection = VaultInspection.Empty)
            val controller = VaultController(gateway)
            controller.initialize()

            controller.createVault()

            assertEquals(VaultState.Unlocked, controller.state.value)
            assertEquals(1, gateway.createCalls)
        }

    @Test
    fun `creation failure returns to uninitialized when cleanup removed all material`() =
        runTest {
            val gateway =
                FakeVaultGateway(
                    inspection = VaultInspection.Empty,
                    createResult = Result.failure(IllegalStateException()),
                )
            val controller = VaultController(gateway)
            controller.initialize()

            controller.createVault()

            assertEquals(VaultState.Uninitialized, controller.state.value)
        }

    @Test
    fun `creation failure enters recovery when persisted material remains`() =
        runTest {
            val reason = RecoveryReason.DATABASE_OPEN_FAILED
            val gateway =
                FakeVaultGateway(
                    inspection = VaultInspection.Empty,
                    inspectionAfterCreate = Result.success(VaultInspection.RecoveryRequired(reason)),
                    createResult = Result.failure(IllegalStateException()),
                )
            val controller = VaultController(gateway)
            controller.initialize()

            controller.createVault()

            assertEquals(VaultState.RecoveryRequired(reason), controller.state.value)
        }

    @Test
    fun `creation preserves classified gateway failure`() =
        runTest {
            val reason = RecoveryReason.KEY_MATERIAL_MISSING
            val gateway =
                FakeVaultGateway(
                    inspection = VaultInspection.Empty,
                    inspectionAfterCreate = Result.failure(IllegalStateException("Inspection failed")),
                    createResult = Result.failure(VaultAccessException(reason)),
                )
            val controller = VaultController(gateway)
            controller.initialize()

            controller.createVault()

            assertEquals(VaultState.RecoveryRequired(reason), controller.state.value)
        }

    @Test
    fun `unlock preserves classified gateway failure`() =
        runTest {
            val reason = RecoveryReason.KEY_INVALIDATED
            val gateway =
                FakeVaultGateway(
                    inspection = VaultInspection.Ready,
                    unlockResult = Result.failure(VaultAccessException(reason)),
                )
            val controller = VaultController(gateway)
            controller.initialize()

            controller.unlock()

            assertEquals(VaultState.RecoveryRequired(reason), controller.state.value)
        }

    @Test
    fun `locking an unlocked vault closes gateway and becomes locked`() =
        runTest {
            val gateway = FakeVaultGateway(inspection = VaultInspection.Empty)
            val controller = VaultController(gateway)
            controller.initialize()
            controller.createVault()

            controller.lock()
            controller.lock()

            assertEquals(VaultState.Locked, controller.state.value)
            assertEquals(1, gateway.lockCalls)
        }

    @Test
    fun `background lock waits for in-flight creation and leaves vault locked`() =
        runTest {
            val createStarted = CompletableDeferred<Unit>()
            val allowCreate = CompletableDeferred<Unit>()
            val gateway =
                FakeVaultGateway(
                    inspection = VaultInspection.Empty,
                    createStarted = createStarted,
                    allowCreate = allowCreate,
                )
            val controller = VaultController(gateway)
            controller.initialize()

            val createJob = async { controller.createVault() }
            createStarted.await()
            val lockJob = async { controller.lock() }
            assertFalse(lockJob.isCompleted)

            allowCreate.complete(Unit)
            createJob.await()
            lockJob.await()

            assertEquals(VaultState.Locked, controller.state.value)
            assertEquals(1, gateway.lockCalls)
        }

    private class FakeVaultGateway(
        inspection: VaultInspection,
        private val inspectionAfterCreate: Result<VaultInspection> = Result.success(inspection),
        private val createResult: Result<Unit> = Result.success(Unit),
        private val unlockResult: Result<Unit> = Result.success(Unit),
        private val createStarted: CompletableDeferred<Unit>? = null,
        private val allowCreate: CompletableDeferred<Unit>? = null,
    ) : VaultGateway {
        private var currentInspection = Result.success(inspection)

        var createCalls = 0
            private set
        var lockCalls = 0
            private set

        override suspend fun inspect(): VaultInspection = currentInspection.getOrThrow()

        override suspend fun create(): Result<Unit> {
            createCalls += 1
            createStarted?.complete(Unit)
            allowCreate?.await()
            currentInspection = inspectionAfterCreate
            return createResult
        }

        override suspend fun unlock(): Result<Unit> = unlockResult

        override suspend fun lock() {
            lockCalls += 1
        }
    }
}
