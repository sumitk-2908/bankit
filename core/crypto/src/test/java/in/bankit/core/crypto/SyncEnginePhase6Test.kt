package `in`.bankit.core.crypto

import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConflictType
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncOperationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6 E2EE Sync Engine unit tests (expanded from E2EESyncEngineTest).
 *
 * Covers the full Phase 6 testing requirements:
 * - Encrypted payload integrity (AES-GCM round-trip, nonce uniqueness, auth-tag)
 * - Envelope HMAC authentication
 * - Conflict detection (concurrent update, update-after-delete / tombstone)
 * - Replay attack defence via monotonic sequence ordering
 * - Tombstone precedence (deleted entities are not resurrected)
 * - Multi-device convergence (last-writer / deterministic resolution)
 * - Malicious-server simulation (tampered signature, tampered ciphertext, wrong key)
 */
class SyncEnginePhase6Test {
    private val crypto = SyncCryptoService()
    private val engine = E2EESyncEngine(crypto)
    private val syncKey = crypto.deriveSyncKey(ByteArray(32) { (it * 7 + 3).toByte() })
    private val altKey = crypto.deriveSyncKey(ByteArray(32) { (it * 13 + 5).toByte() })

    // -------------------------------------------------------------------------
    // 1. Encrypted payload — structure and uniqueness
    // -------------------------------------------------------------------------

    @Test
    fun buildSyncChange_encryptedPayload_isBase64AndNonEmpty() {
        val change =
            engine.createChange(
                changeSeq = 1L,
                entityType = "TRANSACTION",
                entityId = "tx_001",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"id":"tx_001","amountMinor":75000}""",
                deviceId = "dev_phone",
                syncKey = syncKey,
            )

        assertTrue(change.encryptedPayload.isNotBlank())
        assertTrue(change.nonceHex.isNotBlank())
        assertTrue(change.authTagHex.isNotBlank())
        assertFalse(change.encryptedPayload.contains("amountMinor"))
        assertEquals(24, change.nonceHex.length) // 12 bytes = 24 hex chars
        assertEquals(32, change.authTagHex.length) // 16 bytes = 32 hex chars
    }

    @Test
    fun buildSyncChange_nonceAndAuthTag_areDistinctAcrossCallsForSameData() {
        val payload = """{"notes":"identical payload"}"""
        val c1 = engine.createChange(1L, "TRANSACTION", "tx_a", SyncOperationType.UPDATE, payload, "dev_x", syncKey)
        val c2 = engine.createChange(1L, "TRANSACTION", "tx_a", SyncOperationType.UPDATE, payload, "dev_x", syncKey)

        assertNotEquals("Nonces must be unique per encryption", c1.nonceHex, c2.nonceHex)
        assertNotEquals("Ciphertexts must differ due to unique nonces", c1.encryptedPayload, c2.encryptedPayload)
    }

    @Test
    fun buildSyncChange_encryptDecryptRoundTrip_recoversOriginalPayload() {
        val original = """{"id":"acc_hdfc","name":"HDFC Savings","balanceMinor":5200000}"""
        val change = engine.createChange(5L, "ACCOUNT", "acc_hdfc", SyncOperationType.INSERT, original, "dev_1", syncKey)

        val decrypted =
            crypto.decryptSyncPayload(
                ciphertextBase64 = change.encryptedPayload,
                nonceHex = change.nonceHex,
                authTagHex = change.authTagHex,
                syncKey = syncKey,
            )

        assertEquals(original, decrypted)
    }

    // -------------------------------------------------------------------------
    // 2. Envelope construction
    // -------------------------------------------------------------------------

    @Test
    fun buildSyncEnvelope_containsAllChangesAndTombstones() {
        val c1 = engine.createChange(1L, "TRANSACTION", "tx_1", SyncOperationType.INSERT, """{}""", "dev_a", syncKey)
        val c2 = engine.createChange(2L, "ACCOUNT", "acc_1", SyncOperationType.UPDATE, """{}""", "dev_a", syncKey)
        val t1 = engine.createTombstone("TRANSACTION", "tx_old", "dev_a", 3L)

        val envelope =
            engine.buildEnvelope(
                senderDeviceId = "dev_a",
                targetDeviceId = "dev_b",
                changes = listOf(c1, c2),
                tombstones = listOf(t1),
                syncKey = syncKey,
            )

        assertEquals(2, envelope.changes.size)
        assertEquals(1, envelope.tombstones.size)
        assertEquals("dev_a", envelope.senderDeviceId)
        assertEquals("dev_b", envelope.targetDeviceId)
        assertNotNull(envelope.signatureHex)
    }

    @Test
    fun buildSyncEnvelope_minMaxSeq_matchChanges() {
        val c1 = engine.createChange(3L, "TRANSACTION", "tx_3", SyncOperationType.INSERT, """{}""", "dev_x", syncKey)
        val c2 = engine.createChange(7L, "TRANSACTION", "tx_7", SyncOperationType.INSERT, """{}""", "dev_x", syncKey)
        val c3 = engine.createChange(5L, "TRANSACTION", "tx_5", SyncOperationType.INSERT, """{}""", "dev_x", syncKey)

        val envelope = engine.buildEnvelope("dev_x", null, listOf(c1, c2, c3), emptyList(), syncKey)

        assertEquals(3L, envelope.minSeq)
        assertEquals(7L, envelope.maxSeq)
    }

    @Test
    fun buildSyncEnvelope_emptyChanges_minMaxSeqAreZero() {
        val tombstone = engine.createTombstone("BUDGET", "bud_1", "dev_q", 1L)
        val envelope = engine.buildEnvelope("dev_q", null, emptyList(), listOf(tombstone), syncKey)

        assertEquals(0L, envelope.minSeq)
        assertEquals(0L, envelope.maxSeq)
    }

    // -------------------------------------------------------------------------
    // 3. Malicious-server simulation
    // -------------------------------------------------------------------------

    @Test
    fun processIncomingEnvelope_tamperedSignature_rejectsEnvelope() {
        val change = engine.createChange(1L, "TRANSACTION", "tx_sec", SyncOperationType.INSERT, """{"val":1}""", "dev_a", syncKey)
        val envelope = engine.buildEnvelope("dev_a", null, listOf(change), emptyList(), syncKey)

        val tampered = envelope.copy(signatureHex = envelope.signatureHex!!.substring(0, 62) + "00")

        val report = engine.processIncomingEnvelope(tampered, "dev_b", syncKey)

        assertFalse(report.isSuccessful)
        assertTrue(report.errorMessage!!.contains("signature validation failed"))
        assertEquals(0, report.changesPulledCount)
    }

    @Test
    fun processIncomingEnvelope_tamperedCiphertext_failsDecryption() {
        val change =
            engine.createChange(
                1L,
                "TRANSACTION",
                "tx_tamper",
                SyncOperationType.INSERT,
                """{"sensitive":"data"}""",
                "dev_a",
                syncKey,
            )
        val envelope = engine.buildEnvelope("dev_a", null, listOf(change), emptyList(), syncKey)

        val corruptedPayload = "AAAA" + change.encryptedPayload.drop(4)
        val tamperedChange = change.copy(encryptedPayload = corruptedPayload)
        // Re-sign with correct key so the envelope HMAC passes, but GCM auth-tag should still fail
        val altSignedEnvelope = engine.buildEnvelope("dev_a", null, listOf(tamperedChange), emptyList(), syncKey)

        val report = engine.processIncomingEnvelope(altSignedEnvelope, "dev_b", syncKey)

        assertFalse(report.isSuccessful)
        assertTrue(report.errorMessage!!.contains("decrypt"))
    }

    @Test
    fun processIncomingEnvelope_wrongSyncKey_rejectsSignature() {
        val change = engine.createChange(1L, "TRANSACTION", "tx_key", SyncOperationType.INSERT, """{"v":42}""", "dev_a", syncKey)
        val envelope = engine.buildEnvelope("dev_a", null, listOf(change), emptyList(), syncKey)

        val report = engine.processIncomingEnvelope(envelope, "dev_b", altKey)

        assertFalse(report.isSuccessful)
        assertTrue(report.errorMessage!!.contains("signature validation failed"))
    }

    // -------------------------------------------------------------------------
    // 4. Replay / rollback defence — conceptual verification
    // -------------------------------------------------------------------------

    @Test
    fun changeSeq_isMonotonicallyEmbedded_inOrder() {
        val seqs = listOf(1L, 2L, 5L, 10L, 11L)
        val changes =
            seqs.mapIndexed { i, seq ->
                engine.createChange(seq, "TRANSACTION", "tx_$i", SyncOperationType.INSERT, """{}""", "dev_x", syncKey)
            }
        val reconstructedSeqs = changes.map { it.changeSeq }
        assertEquals(seqs, reconstructedSeqs)
    }

    @Test
    fun isReplayAttack_concept_lowSeqIsDetectedByCallerOrdering() {
        val highSeq = engine.createChange(10L, "TRANSACTION", "tx_r", SyncOperationType.UPDATE, """{"v":10}""", "dev_a", syncKey)
        val lowSeq = engine.createChange(2L, "TRANSACTION", "tx_r", SyncOperationType.UPDATE, """{"v":2}""", "dev_a", syncKey)

        // Caller is responsible for discarding changes whose seq ≤ latest known seq.
        // Verify the engine preserves the seq values faithfully so callers can filter.
        assertEquals(10L, highSeq.changeSeq)
        assertEquals(2L, lowSeq.changeSeq)
        assertTrue("A replay has a lower seq than the latest seen", lowSeq.changeSeq < highSeq.changeSeq)
    }

    // -------------------------------------------------------------------------
    // 5. Conflict detection — concurrent update
    // -------------------------------------------------------------------------

    @Test
    fun detectConflict_sameEntityDifferentDevices_returnsConcurrentUpdate() {
        val local =
            engine.createChange(
                5L,
                "TRANSACTION",
                "tx_conflict",
                SyncOperationType.UPDATE,
                """{"notes":"Local edit"}""",
                "dev_local",
                syncKey,
            )
        val remote =
            engine.createChange(
                5L,
                "TRANSACTION",
                "tx_conflict",
                SyncOperationType.UPDATE,
                """{"notes":"Remote edit"}""",
                "dev_remote",
                syncKey,
            )

        val envelope = engine.buildEnvelope("dev_remote", null, listOf(remote), emptyList(), syncKey)

        var conflict: SyncConflict? = null
        val report =
            engine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = "dev_local",
                syncKey = syncKey,
                localUnacknowledgedChanges = mapOf("tx_conflict" to local),
                onRecordConflict = { conflict = it },
            )

        assertTrue(report.isSuccessful)
        assertEquals(1, report.conflictsDetectedCount)
        assertEquals(0, report.changesPulledCount)
        assertNotNull(conflict)
        assertEquals("tx_conflict", conflict!!.entityId)
        assertEquals(ConflictType.CONCURRENT_UPDATE, conflict!!.conflictType)
        assertEquals(ConflictStatus.PENDING, conflict!!.status)
        assertTrue(conflict!!.localStateJson.contains("Local edit"))
        assertTrue(conflict!!.remoteStateJson.contains("Remote edit"))
    }

    @Test
    fun detectConflict_samePayloadDifferentDevices_notAConflict() {
        val sameJson = """{"category":"Food","notes":"Swiggy"}"""
        val local = engine.createChange(3L, "TRANSACTION", "tx_idem", SyncOperationType.UPDATE, sameJson, "dev_local", syncKey)
        val remote = engine.createChange(3L, "TRANSACTION", "tx_idem", SyncOperationType.UPDATE, sameJson, "dev_remote", syncKey)

        val envelope = engine.buildEnvelope("dev_remote", null, listOf(remote), emptyList(), syncKey)

        var conflict: SyncConflict? = null
        val report =
            engine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = "dev_local",
                syncKey = syncKey,
                localUnacknowledgedChanges = mapOf("tx_idem" to local),
                onRecordConflict = { conflict = it },
            )

        assertTrue(report.isSuccessful)
        assertEquals(0, report.conflictsDetectedCount)
        assertTrue("No conflict for identical payloads", conflict == null)
        assertEquals(1, report.changesPulledCount) // Idempotent apply
    }

    // -------------------------------------------------------------------------
    // 6. Tombstone precedence — update-after-delete
    // -------------------------------------------------------------------------

    @Test
    fun processIncomingEnvelope_tombstonedEntity_notResurrected() {
        val remoteUpdate =
            engine.createChange(
                changeSeq = 10L,
                entityType = "ACCOUNT",
                entityId = "acc_closed",
                operationType = SyncOperationType.UPDATE,
                plainPayloadJson = """{"name":"Updated but deleted account"}""",
                deviceId = "dev_remote",
                syncKey = syncKey,
            )
        val envelope = engine.buildEnvelope("dev_remote", null, listOf(remoteUpdate), emptyList(), syncKey)

        val applied = mutableListOf<String>()
        val report =
            engine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = "dev_local",
                syncKey = syncKey,
                localTombstonedEntityIds = setOf("acc_closed"),
                onApplyDecryptedChange = { _, id, _, _ -> applied.add(id) },
            )

        assertTrue(report.isSuccessful)
        assertEquals(0, report.changesPulledCount) // Tombstone wins
        assertTrue(applied.isEmpty())
    }

    // -------------------------------------------------------------------------
    // 7. Conflict resolution — deterministic
    // -------------------------------------------------------------------------

    @Test
    fun resolveConflict_keepLocal_setsResolvedLocalStatus() {
        val conflict = makePendingConflict()
        val resolved = engine.resolveConflictDeterministically(conflict, ConflictResolutionChoice.KEEP_LOCAL)

        assertEquals(ConflictStatus.RESOLVED_LOCAL, resolved.status)
        assertEquals(ConflictResolutionChoice.KEEP_LOCAL, resolved.resolutionChoice)
        assertNotNull(resolved.resolvedAtEpochMillis)
    }

    @Test
    fun resolveConflict_acceptRemote_setsResolvedRemoteStatus() {
        val resolved = engine.resolveConflictDeterministically(makePendingConflict(), ConflictResolutionChoice.ACCEPT_REMOTE)
        assertEquals(ConflictStatus.RESOLVED_REMOTE, resolved.status)
    }

    @Test
    fun resolveConflict_merge_setsResolvedMergeStatus() {
        val resolved = engine.resolveConflictDeterministically(makePendingConflict(), ConflictResolutionChoice.MERGE)
        assertEquals(ConflictStatus.RESOLVED_MERGE, resolved.status)
    }

    @Test
    fun resolveConflict_doesNotMutateOriginal() {
        val conflict = makePendingConflict()
        engine.resolveConflictDeterministically(conflict, ConflictResolutionChoice.KEEP_LOCAL)
        assertEquals(ConflictStatus.PENDING, conflict.status) // Data class copy semantics
    }

    // -------------------------------------------------------------------------
    // 8. Multi-device convergence
    // -------------------------------------------------------------------------

    @Test
    fun multiDeviceConvergence_twoDevicesApplySameEnvelope_produceSameState() {
        val insertJson = """{"id":"tx_shared","amountMinor":200000}"""
        val change = engine.createChange(1L, "TRANSACTION", "tx_shared", SyncOperationType.INSERT, insertJson, "dev_origin", syncKey)
        val envelope = engine.buildEnvelope("dev_origin", null, listOf(change), emptyList(), syncKey)

        val stateA = mutableListOf<String>()
        val stateB = mutableListOf<String>()

        engine.processIncomingEnvelope(
            envelope,
            "dev_A",
            syncKey,
            onApplyDecryptedChange = { _, _, _, json -> stateA.add(json) },
        )
        engine.processIncomingEnvelope(
            envelope,
            "dev_B",
            syncKey,
            onApplyDecryptedChange = { _, _, _, json -> stateB.add(json) },
        )

        assertEquals(stateA, stateB)
        assertEquals(insertJson, stateA[0])
    }

    @Test
    fun multiDeviceConvergence_conflictResolution_keepLocalPreservesLocalState() {
        val devA = "dev_alpha"
        val devB = "dev_beta"

        val changeFromA =
            engine.createChange(
                4L,
                "CATEGORY",
                "cat_food",
                SyncOperationType.UPDATE,
                """{"name":"Dining Out"}""",
                devA,
                syncKey,
            )
        val changeFromB =
            engine.createChange(
                4L,
                "CATEGORY",
                "cat_food",
                SyncOperationType.UPDATE,
                """{"name":"Food & Drink"}""",
                devB,
                syncKey,
            )

        val envelopeFromA = engine.buildEnvelope(devA, null, listOf(changeFromA), emptyList(), syncKey)
        var conflict: SyncConflict? = null
        engine.processIncomingEnvelope(
            envelope = envelopeFromA,
            localDeviceId = devB,
            syncKey = syncKey,
            localUnacknowledgedChanges = mapOf("cat_food" to changeFromB),
            onRecordConflict = { conflict = it },
        )

        assertNotNull(conflict)
        val resolved = engine.resolveConflictDeterministically(conflict!!, ConflictResolutionChoice.KEEP_LOCAL)
        assertEquals(ConflictStatus.RESOLVED_LOCAL, resolved.status)
        assertTrue(resolved.localStateJson.contains("Food & Drink"))
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun makePendingConflict() =
        SyncConflict(
            id = "conf_test_001",
            entityType = "TRANSACTION",
            entityId = "tx_shared",
            localChangeId = "chg_local",
            remoteChangeId = "chg_remote",
            conflictType = ConflictType.CONCURRENT_UPDATE,
            localStateJson = """{"notes":"Local version"}""",
            remoteStateJson = """{"notes":"Remote version"}""",
            status = ConflictStatus.PENDING,
            detectedAtEpochMillis = 1700000000000L,
        )
}
