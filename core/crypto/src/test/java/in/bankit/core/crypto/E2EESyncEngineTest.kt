package `in`.bankit.core.crypto

import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncOperationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class E2EESyncEngineTest {
    private val cryptoService = SyncCryptoService()
    private val syncEngine = E2EESyncEngine(cryptoService)
    private val syncKey = cryptoService.deriveSyncKey(ByteArray(32) { (it + 7).toByte() })

    @Test
    fun buildAndProcessEnvelope_appliesDecryptedChangesSuccessfully() {
        val dev1 = "dev_phone_1"
        val dev2 = "dev_laptop_2"

        val change1 =
            syncEngine.createChange(
                changeSeq = 1L,
                entityType = "TRANSACTION",
                entityId = "tx_101",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"id":"tx_101","description":"Swiggy Order","amountMinor":45000}""",
                deviceId = dev1,
                syncKey = syncKey,
            )

        val change2 =
            syncEngine.createChange(
                changeSeq = 2L,
                entityType = "ACCOUNT",
                entityId = "acc_202",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"id":"acc_202","name":"HDFC Savings","balanceMinor":1500000}""",
                deviceId = dev1,
                syncKey = syncKey,
            )

        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = dev1,
                targetDeviceId = dev2,
                changes = listOf(change1, change2),
                tombstones = emptyList(),
                syncKey = syncKey,
            )

        val appliedChanges = mutableListOf<String>()

        val report =
            syncEngine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = dev2,
                syncKey = syncKey,
                onApplyDecryptedChange = { entityType, entityId, _, json ->
                    appliedChanges.add("$entityType:$entityId:$json")
                },
            )

        assertTrue(report.isSuccessful)
        assertEquals(2, report.changesPulledCount)
        assertEquals(0, report.conflictsDetectedCount)
        assertEquals(0, report.tombstonesAppliedCount)
        assertEquals(2, appliedChanges.size)
        assertTrue(appliedChanges[0].contains("Swiggy Order"))
        assertTrue(appliedChanges[1].contains("HDFC Savings"))
    }

    @Test
    fun processIncomingEnvelope_tamperedSignature_failsIntegrityCheck() {
        val dev1 = "dev_phone_1"
        val dev2 = "dev_laptop_2"

        val change =
            syncEngine.createChange(
                changeSeq = 1L,
                entityType = "TRANSACTION",
                entityId = "tx_101",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"data":"secret"}""",
                deviceId = dev1,
                syncKey = syncKey,
            )

        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = dev1,
                changes = listOf(change),
                tombstones = emptyList(),
                syncKey = syncKey,
            )

        val tamperedEnvelope =
            envelope.copy(
                signatureHex = envelope.signatureHex!!.reversed(), // Tampered signature
            )

        val report =
            syncEngine.processIncomingEnvelope(
                envelope = tamperedEnvelope,
                localDeviceId = dev2,
                syncKey = syncKey,
            )

        assertFalse(report.isSuccessful)
        assertTrue(report.errorMessage!!.contains("signature validation failed"))
        assertEquals(0, report.changesPulledCount)
    }

    @Test
    fun tombstonePrecedence_doesNotResurrectDeletedEntities() {
        val dev1 = "dev_phone_1"
        val dev2 = "dev_laptop_2"

        val oldInsertChange =
            syncEngine.createChange(
                changeSeq = 1L,
                entityType = "TRANSACTION",
                entityId = "tx_deleted",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"id":"tx_deleted","amountMinor":1000}""",
                deviceId = dev1,
                syncKey = syncKey,
            )

        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = dev1,
                changes = listOf(oldInsertChange),
                tombstones = emptyList(),
                syncKey = syncKey,
            )

        val appliedChanges = mutableListOf<String>()

        val report =
            syncEngine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = dev2,
                syncKey = syncKey,
                localTombstonedEntityIds = setOf("tx_deleted"), // Device 2 already deleted this entity
                onApplyDecryptedChange = { _, id, _, _ -> appliedChanges.add(id) },
            )

        assertTrue(report.isSuccessful)
        assertEquals(0, report.changesPulledCount) // Change skipped because tombstoned!
        assertEquals(0, appliedChanges.size)
    }

    @Test
    fun tombstonePropagation_deletesEntityOnReceiver() {
        val dev1 = "dev_phone_1"
        val dev2 = "dev_laptop_2"

        val tombstone =
            syncEngine.createTombstone(
                entityType = "TRANSACTION",
                entityId = "tx_to_delete",
                deviceId = dev1,
                syncSeq = 10L,
            )

        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = dev1,
                changes = emptyList(),
                tombstones = listOf(tombstone),
                syncKey = syncKey,
            )

        val deletedEntities = mutableListOf<String>()

        val report =
            syncEngine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = dev2,
                syncKey = syncKey,
                onApplyTombstone = { tomb ->
                    deletedEntities.add(tomb.entityId)
                },
            )

        assertTrue(report.isSuccessful)
        assertEquals(1, report.tombstonesAppliedCount)
        assertEquals(listOf("tx_to_delete"), deletedEntities)
    }

    @Test
    fun concurrentUpdate_detectsConflictAndResolvesDeterministically() {
        val dev1 = "dev_phone_1"
        val dev2 = "dev_laptop_2"

        val remoteChange =
            syncEngine.createChange(
                changeSeq = 5L,
                entityType = "TRANSACTION",
                entityId = "tx_shared",
                operationType = SyncOperationType.UPDATE,
                plainPayloadJson = """{"notes":"Edited on Phone"}""",
                deviceId = dev1,
                syncKey = syncKey,
            )

        val localChange =
            syncEngine.createChange(
                changeSeq = 5L,
                entityType = "TRANSACTION",
                entityId = "tx_shared",
                operationType = SyncOperationType.UPDATE,
                plainPayloadJson = """{"notes":"Edited on Laptop"}""",
                deviceId = dev2,
                syncKey = syncKey,
            )

        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = dev1,
                changes = listOf(remoteChange),
                tombstones = emptyList(),
                syncKey = syncKey,
            )

        var detectedConflict: SyncConflict? = null

        val report =
            syncEngine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = dev2,
                syncKey = syncKey,
                localUnacknowledgedChanges = mapOf("tx_shared" to localChange),
                onRecordConflict = { conf -> detectedConflict = conf },
            )

        assertTrue(report.isSuccessful)
        assertEquals(1, report.conflictsDetectedCount)
        assertNotNull(detectedConflict)
        assertEquals("tx_shared", detectedConflict!!.entityId)
        assertTrue(detectedConflict!!.localStateJson.contains("Laptop"))
        assertTrue(detectedConflict!!.remoteStateJson.contains("Phone"))
        assertEquals(ConflictStatus.PENDING, detectedConflict!!.status)

        // Resolve conflict manually with ACCEPT_REMOTE
        val resolved =
            syncEngine.resolveConflictDeterministically(
                detectedConflict!!,
                ConflictResolutionChoice.ACCEPT_REMOTE,
            )
        assertEquals(ConflictStatus.RESOLVED_REMOTE, resolved.status)
        assertEquals(ConflictResolutionChoice.ACCEPT_REMOTE, resolved.resolutionChoice)
        assertNotNull(resolved.resolvedAtEpochMillis)
    }
}
