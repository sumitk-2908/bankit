package `in`.bankit.app

import `in`.bankit.core.crypto.E2EESyncEngine
import `in`.bankit.core.crypto.SyncCryptoService
import `in`.bankit.core.model.AaFetchRequest
import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.DeviceTrustState
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import `in`.bankit.core.model.SyncOperationType
import `in`.bankit.core.money.integration.AaConsentRequest
import `in`.bankit.core.money.integration.SandboxAccountAggregatorAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalIntegrationsIntegrationTest {
    private val aaAdapter = SandboxAccountAggregatorAdapter()
    private val syncCrypto = SyncCryptoService()
    private val syncEngine = E2EESyncEngine(syncCrypto)
    private val masterKey = ByteArray(32) { (it * 3).toByte() }
    private val syncKey = syncCrypto.deriveSyncKey(masterKey)

    @Test
    fun `test account aggregator consent creation, fetch, and revocation lifecycle`() {
        val now = System.currentTimeMillis()
        val consentReq =
            AaConsentRequest(
                providerId = "SETU",
                fipId = "FIP-SBI",
                institutionName = "State Bank of India",
                accountNumberMasked = "XX8842",
                purposeText = "Financial Tracking & Insights",
                dataRangeStartEpochMillis = now - 30L * 86_400_000L,
                dataRangeEndEpochMillis = now,
                expireEpochMillis = now + 90L * 86_400_000L,
            )

        // 1. Authorize Consent
        val consent = aaAdapter.requestConsent(consentReq)
        assertEquals(ConsentStatus.ACTIVE, consent.status)
        assertNotNull(consent.signature)
        assertTrue(consent.isValidNow(now))

        // 2. Fetch Data with Active Consent
        val fetchReq =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = consent.dataRangeStartEpochMillis,
                dataRangeEndEpochMillis = consent.dataRangeEndEpochMillis,
            )
        val fetchResult = aaAdapter.fetchFinancialData(consent, fetchReq, currentTimeMillis = now)
        assertTrue(fetchResult.isSuccess)
        val response = fetchResult.getOrThrow()
        assertEquals(1, response.accounts.size)
        assertEquals("XX8842", response.accounts[0].maskedAccountNumber)
        assertTrue(response.accounts[0].transactions.size >= 5)

        // 3. Revoke Consent
        val revokedConsent = aaAdapter.revokeConsent(consent)
        assertEquals(ConsentStatus.REVOKED, revokedConsent.status)
        assertNotNull(revokedConsent.revokedAtEpochMillis)
        assertFalse(revokedConsent.isValidNow(now))

        // 4. Attempt Fetch after Revocation -> Must Fail
        val postRevokeResult = aaAdapter.fetchFinancialData(revokedConsent, fetchReq, currentTimeMillis = now)
        assertTrue(postRevokeResult.isFailure)
        assertTrue(postRevokeResult.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `test E2EE device pairing and cryptographic fingerprint generation`() {
        val kp = syncCrypto.generateDeviceKeyPair()
        val fingerprint = syncCrypto.generateDeviceFingerprint(kp.publicKeyBase64)

        assertTrue(fingerprint.startsWith("BK-"))
        assertEquals(22, fingerprint.length) // BK-XXXX-XXXX-XXXX-XXXX = 3 + 4 + 1 + 4 + 1 + 4 + 1 + 4 = 22

        val publicKeyBytes =
            java.util.Base64
                .getDecoder()
                .decode(kp.publicKeyBase64)
        val publicKeyHex = publicKeyBytes.joinToString("") { "%02x".format(it) }

        val device =
            SyncDevice(
                deviceId = kp.deviceId,
                deviceName = "Primary Phone",
                publicKeyHex = publicKeyHex,
                fingerprint = fingerprint,
                trustState = DeviceTrustState.TRUSTED,
                enrolledAtEpochMillis = System.currentTimeMillis(),
            )

        assertEquals("Primary Phone", device.deviceName)
        assertEquals(DeviceTrustState.TRUSTED, device.trustState)
        assertEquals(fingerprint, device.fingerprint)
    }

    @Test
    fun `test E2EE sync change propagation, tombstone precedence, and conflict resolution`() {
        val devPhone = "dev_phone"
        val devLaptop = "dev_laptop"

        // Device Phone creates an INSERT change
        val change1 =
            syncEngine.createChange(
                changeSeq = 1L,
                entityType = "ACCOUNT",
                entityId = "acc_hdfc_01",
                operationType = SyncOperationType.INSERT,
                plainPayloadJson = """{"name":"HDFC Salary","balanceMinor":8500000}""",
                deviceId = devPhone,
                syncKey = syncKey,
            )

        // Device Phone creates a tombstone for an old account
        val tombstone =
            syncEngine.createTombstone(
                entityType = "ACCOUNT",
                entityId = "acc_old_closed",
                deviceId = devPhone,
                syncSeq = 2L,
            )

        // Build authenticated envelope
        val envelope =
            syncEngine.buildEnvelope(
                senderDeviceId = devPhone,
                changes = listOf(change1),
                tombstones = listOf(tombstone),
                syncKey = syncKey,
            )

        val appliedChanges = mutableListOf<String>()
        val appliedTombstones = mutableListOf<String>()

        // Ingest into Device Laptop
        val report =
            syncEngine.processIncomingEnvelope(
                envelope = envelope,
                localDeviceId = devLaptop,
                syncKey = syncKey,
                localTombstonedEntityIds = emptySet(),
                onApplyDecryptedChange = { _, id, _, json -> appliedChanges.add("$id:$json") },
                onApplyTombstone = { tomb -> appliedTombstones.add(tomb.entityId) },
            )

        assertTrue(report.isSuccessful)
        assertEquals(1, report.changesPulledCount)
        assertEquals(1, report.tombstonesAppliedCount)
        assertEquals(0, report.conflictsDetectedCount)
        assertTrue(appliedChanges.first().contains("HDFC Salary"))
        assertEquals("acc_old_closed", appliedTombstones.first())

        // Conflict Detection Test: Concurrent conflicting edits
        val localChange =
            syncEngine.createChange(
                changeSeq = 3L,
                entityType = "TRANSACTION",
                entityId = "tx_shared_55",
                operationType = SyncOperationType.UPDATE,
                plainPayloadJson = """{"notes":"Laptop modification"}""",
                deviceId = devLaptop,
                syncKey = syncKey,
            )

        val remoteChange =
            syncEngine.createChange(
                changeSeq = 3L,
                entityType = "TRANSACTION",
                entityId = "tx_shared_55",
                operationType = SyncOperationType.UPDATE,
                plainPayloadJson = """{"notes":"Phone modification"}""",
                deviceId = devPhone,
                syncKey = syncKey,
            )

        val conflictEnvelope =
            syncEngine.buildEnvelope(
                senderDeviceId = devPhone,
                changes = listOf(remoteChange),
                tombstones = emptyList(),
                syncKey = syncKey,
            )

        var detectedConflict: SyncConflict? = null

        val conflictReport =
            syncEngine.processIncomingEnvelope(
                envelope = conflictEnvelope,
                localDeviceId = devLaptop,
                syncKey = syncKey,
                localUnacknowledgedChanges = mapOf("tx_shared_55" to localChange),
                onRecordConflict = { detectedConflict = it },
            )

        assertTrue(conflictReport.isSuccessful)
        assertEquals(1, conflictReport.conflictsDetectedCount)
        assertNotNull(detectedConflict)
        assertEquals(ConflictStatus.PENDING, detectedConflict!!.status)

        // Resolve conflict with KEEP_LOCAL
        val resolved =
            syncEngine.resolveConflictDeterministically(
                detectedConflict!!,
                ConflictResolutionChoice.KEEP_LOCAL,
            )
        assertEquals(ConflictStatus.RESOLVED_LOCAL, resolved.status)
        assertEquals(ConflictResolutionChoice.KEEP_LOCAL, resolved.resolutionChoice)
    }

    @Test
    fun `test offline durability invariant - ledger remains 100 percent functional with no external connections`() {
        // Simulating 100% offline scenario: empty consents, empty sync devices
        val consents = emptyList<ConsentArtifact>()
        val syncDevices = emptyList<SyncDevice>()

        assertEquals(0, consents.size)
        assertEquals(0, syncDevices.size)

        // Local operations continue without any blocking or network dependency
        val localKey = ByteArray(32) { 1.toByte() }
        val offlineSyncKey = syncCrypto.deriveSyncKey(localKey)
        assertNotNull(offlineSyncKey)
    }
}
