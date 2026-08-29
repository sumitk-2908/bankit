package `in`.bankit.core.crypto

import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConflictType
import `in`.bankit.core.model.SyncChange
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncEnvelope
import `in`.bankit.core.model.SyncOperationType
import `in`.bankit.core.model.SyncSessionReport
import `in`.bankit.core.model.SyncTombstone
import java.util.UUID

class E2EESyncEngine(
    private val cryptoService: SyncCryptoService = SyncCryptoService(),
) {
    /**
     * Creates an encrypted sync change representation of a local mutation.
     */
    fun createChange(
        changeSeq: Long,
        entityType: String,
        entityId: String,
        operationType: SyncOperationType,
        plainPayloadJson: String,
        deviceId: String,
        syncKey: ByteArray,
    ): SyncChange {
        val encryptedResult = cryptoService.encryptSyncPayload(plainPayloadJson, syncKey)
        return SyncChange(
            id = "chg_${UUID.randomUUID().toString().take(12)}",
            changeSeq = changeSeq,
            entityType = entityType,
            entityId = entityId,
            operationType = operationType,
            encryptedPayload = encryptedResult.ciphertextBase64,
            nonceHex = encryptedResult.nonceHex,
            authTagHex = encryptedResult.authTagHex,
            deviceId = deviceId,
            createdEpochMillis = System.currentTimeMillis(),
            isAcknowledged = false,
        )
    }

    /**
     * Creates a tombstone to record and propagate entity deletion.
     */
    fun createTombstone(
        entityType: String,
        entityId: String,
        deviceId: String,
        syncSeq: Long,
    ): SyncTombstone =
        SyncTombstone(
            id = "tomb_${UUID.randomUUID().toString().take(12)}",
            entityType = entityType,
            entityId = entityId,
            deletedAtEpochMillis = System.currentTimeMillis(),
            deviceId = deviceId,
            syncSeq = syncSeq,
        )

    /**
     * Builds an authenticated sync envelope containing pending changes and tombstones.
     */
    fun buildEnvelope(
        senderDeviceId: String,
        targetDeviceId: String? = null,
        changes: List<SyncChange>,
        tombstones: List<SyncTombstone>,
        syncKey: ByteArray,
    ): SyncEnvelope {
        val envelopeId = "env_${UUID.randomUUID().toString().take(12)}"
        val minSeq = changes.minOfOrNull { it.changeSeq } ?: 0L
        val maxSeq = changes.maxOfOrNull { it.changeSeq } ?: 0L

        val headerData = "$envelopeId:$senderDeviceId:$minSeq:$maxSeq:${changes.size}:${tombstones.size}"
        val signature = cryptoService.signEnvelope(headerData, syncKey)

        return SyncEnvelope(
            envelopeId = envelopeId,
            senderDeviceId = senderDeviceId,
            targetDeviceId = targetDeviceId,
            minSeq = minSeq,
            maxSeq = maxSeq,
            changes = changes,
            tombstones = tombstones,
            sentAtEpochMillis = System.currentTimeMillis(),
            signatureHex = signature,
        )
    }

    /**
     * Validates and ingests an incoming sync envelope from a paired device.
     */
    fun processIncomingEnvelope(
        envelope: SyncEnvelope,
        localDeviceId: String,
        syncKey: ByteArray,
        localTombstonedEntityIds: Set<String> = emptySet(),
        localUnacknowledgedChanges: Map<String, SyncChange> = emptyMap(), // entityId -> local SyncChange
        onApplyDecryptedChange: (
            entityType: String,
            entityId: String,
            op: SyncOperationType,
            decryptedJson: String,
        ) -> Unit = { _, _, _, _ -> },
        onApplyTombstone: (tombstone: SyncTombstone) -> Unit = {},
        onRecordConflict: (conflict: SyncConflict) -> Unit = {},
    ): SyncSessionReport {
        val startTime = System.currentTimeMillis()
        val sessionId = "sync_session_${UUID.randomUUID().toString().take(8)}"

        // 1. Signature & Authenticity Check
        val headerData =
            "${envelope.envelopeId}:${envelope.senderDeviceId}:" +
                "${envelope.minSeq}:${envelope.maxSeq}:${envelope.changes.size}:${envelope.tombstones.size}"
        val isSignatureValid =
            envelope.signatureHex?.let {
                cryptoService.verifyEnvelopeSignature(headerData, it, syncKey)
            } ?: false

        if (!isSignatureValid) {
            return SyncSessionReport(
                sessionId = sessionId,
                startedAtEpochMillis = startTime,
                completedAtEpochMillis = System.currentTimeMillis(),
                changesPushedCount = 0,
                changesPulledCount = 0,
                conflictsDetectedCount = 0,
                tombstonesAppliedCount = 0,
                isSuccessful = false,
                errorMessage = "Envelope signature validation failed - possible tampering or wrong sync key",
            )
        }

        var pulledChanges = 0
        var conflictsDetected = 0
        var tombstonesApplied = 0

        // 2. Process Tombstones First (Deletions always win over old mutations)
        for (tombstone in envelope.tombstones) {
            onApplyTombstone(tombstone)
            tombstonesApplied++
        }

        // 3. Process Changes
        for (change in envelope.changes) {
            // Check if entity is already deleted/tombstoned
            if (localTombstonedEntityIds.contains(change.entityId)) {
                // Tombstone takes precedence; do not resurrect deleted entity
                continue
            }

            val decryptedJson =
                try {
                    cryptoService.decryptSyncPayload(
                        ciphertextBase64 = change.encryptedPayload,
                        nonceHex = change.nonceHex,
                        authTagHex = change.authTagHex,
                        syncKey = syncKey,
                    )
                } catch (e: Exception) {
                    return SyncSessionReport(
                        sessionId = sessionId,
                        startedAtEpochMillis = startTime,
                        completedAtEpochMillis = System.currentTimeMillis(),
                        changesPushedCount = 0,
                        changesPulledCount = pulledChanges,
                        conflictsDetectedCount = conflictsDetected,
                        tombstonesAppliedCount = tombstonesApplied,
                        isSuccessful = false,
                        errorMessage = "Failed to decrypt change ${change.id}: ${e.message}",
                    )
                }

            // Check for concurrent conflict with local unacknowledged edits
            val localConflictCandidate = localUnacknowledgedChanges[change.entityId]
            if (localConflictCandidate != null && localConflictCandidate.deviceId != change.deviceId) {
                val localDecrypted =
                    runCatching {
                        cryptoService.decryptSyncPayload(
                            ciphertextBase64 = localConflictCandidate.encryptedPayload,
                            nonceHex = localConflictCandidate.nonceHex,
                            authTagHex = localConflictCandidate.authTagHex,
                            syncKey = syncKey,
                        )
                    }.getOrDefault("{ \"error\": \"cannot decrypt local state\" }")

                if (localDecrypted != decryptedJson) {
                    conflictsDetected++
                    val conflict =
                        SyncConflict(
                            id = "conf_${UUID.randomUUID().toString().take(12)}",
                            entityType = change.entityType,
                            entityId = change.entityId,
                            localChangeId = localConflictCandidate.id,
                            remoteChangeId = change.id,
                            conflictType = ConflictType.CONCURRENT_UPDATE,
                            localStateJson = localDecrypted,
                            remoteStateJson = decryptedJson,
                            status = ConflictStatus.PENDING,
                            detectedAtEpochMillis = System.currentTimeMillis(),
                        )
                    onRecordConflict(conflict)
                    continue
                }
            }

            // Safe to apply change
            onApplyDecryptedChange(change.entityType, change.entityId, change.operationType, decryptedJson)
            pulledChanges++
        }

        return SyncSessionReport(
            sessionId = sessionId,
            startedAtEpochMillis = startTime,
            completedAtEpochMillis = System.currentTimeMillis(),
            changesPushedCount = 0,
            changesPulledCount = pulledChanges,
            conflictsDetectedCount = conflictsDetected,
            tombstonesAppliedCount = tombstonesApplied,
            isSuccessful = true,
            errorMessage = null,
        )
    }

    /**
     * Resolves a conflict using Last-Write-Wins (LWW) or user decision choice.
     */
    fun resolveConflictDeterministically(
        conflict: SyncConflict,
        choice: ConflictResolutionChoice,
    ): SyncConflict {
        val now = System.currentTimeMillis()
        val status =
            when (choice) {
                ConflictResolutionChoice.KEEP_LOCAL -> ConflictStatus.RESOLVED_LOCAL
                ConflictResolutionChoice.ACCEPT_REMOTE -> ConflictStatus.RESOLVED_REMOTE
                ConflictResolutionChoice.MERGE -> ConflictStatus.RESOLVED_MERGE
            }
        return conflict.copy(
            status = status,
            resolvedAtEpochMillis = now,
            resolutionChoice = choice,
        )
    }
}
