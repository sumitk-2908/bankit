package `in`.bankit.core.database

import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConflictStatus
import `in`.bankit.core.model.ConflictType
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.DeviceTrustState
import `in`.bankit.core.model.FetchType
import `in`.bankit.core.model.FrequencyUnit
import `in`.bankit.core.model.SyncChange
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import `in`.bankit.core.model.SyncOperationType
import `in`.bankit.core.model.SyncTombstone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalIntegrationsDatabaseMigrationTest {
    @Test
    fun consentArtifact_entityMapperRoundTrip_succeeds() {
        val domain =
            ConsentArtifact(
                id = "consent_123",
                consentHandle = "handle_xyz",
                providerId = "SETU",
                fipId = "FIP-HDFC",
                institutionName = "HDFC Bank",
                accountNumberMasked = "XX1234",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1700000000000L,
                dataRangeEndEpochMillis = 1700500000000L,
                expireEpochMillis = 1710000000000L,
                frequencyUnit = FrequencyUnit.MONTH,
                frequencyValue = 1,
                purposeText = "Financial Planning & Personal Ledger",
                fetchType = FetchType.PERIODIC,
                createdAtEpochMillis = 1700000000000L,
                revokedAtEpochMillis = null,
                signature = "sig_token_abc",
            )

        val entity = domain.toEntity()
        assertEquals("consent_123", entity.id)
        assertEquals("ACTIVE", entity.status)
        assertEquals("HDFC Bank", entity.institutionName)

        val backToDomain = entity.toDomain()
        assertEquals(domain, backToDomain)
        assertTrue(backToDomain.isValidNow(1705000000000L))
    }

    @Test
    fun consentArtifact_validityChecks_behaveCorrectly() {
        val activeConsent =
            ConsentArtifact(
                id = "c1",
                consentHandle = "h1",
                providerId = "FINVU",
                fipId = "FIP-SBI",
                institutionName = "SBI",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 5000L,
                purposeText = "Tax reconciliation",
            )
        assertTrue(activeConsent.isValidNow(3000L))
        assertFalse(activeConsent.isValidNow(6000L)) // Expired

        val revokedConsent =
            activeConsent.copy(
                status = ConsentStatus.REVOKED,
                revokedAtEpochMillis = 2500L,
            )
        assertFalse(revokedConsent.isValidNow(2000L))
    }

    @Test
    fun syncDevice_entityMapperRoundTrip_succeeds() {
        val domain =
            SyncDevice(
                deviceId = "dev_12345",
                deviceName = "Pixel 9 Pro",
                publicKeyHex = "abcd1234ef5678",
                enrolledAtEpochMillis = 1700000000000L,
                lastSeenEpochMillis = 1700010000000L,
                isRevoked = false,
                trustState = DeviceTrustState.TRUSTED,
            )

        val entity = domain.toEntity()
        val backToDomain = entity.toDomain()
        assertEquals(domain, backToDomain)
    }

    @Test
    fun syncChange_entityMapperRoundTrip_succeeds() {
        val domain =
            SyncChange(
                id = "chg_999",
                changeSeq = 42L,
                entityType = "TRANSACTION",
                entityId = "tx_888",
                operationType = SyncOperationType.INSERT,
                encryptedPayload = "dGVzdF9jaXBoZXJ0ZXh0",
                nonceHex = "0102030405060708090a0b0c",
                authTagHex = "1112131415161718191a1b1c1d1e1f20",
                deviceId = "dev_12345",
                createdEpochMillis = 1700000000000L,
                isAcknowledged = false,
            )

        val entity = domain.toEntity()
        val backToDomain = entity.toDomain()
        assertEquals(domain, backToDomain)
    }

    @Test
    fun syncTombstone_entityMapperRoundTrip_succeeds() {
        val domain =
            SyncTombstone(
                id = "tomb_111",
                entityType = "ACCOUNT",
                entityId = "acc_old",
                deletedAtEpochMillis = 1700000000000L,
                deviceId = "dev_12345",
                syncSeq = 50L,
            )

        val entity = domain.toEntity()
        val backToDomain = entity.toDomain()
        assertEquals(domain, backToDomain)
    }

    @Test
    fun syncConflict_entityMapperRoundTrip_succeeds() {
        val domain =
            SyncConflict(
                id = "conf_1",
                entityType = "TRANSACTION",
                entityId = "tx_conflict",
                localChangeId = "chg_local",
                remoteChangeId = "chg_remote",
                conflictType = ConflictType.CONCURRENT_UPDATE,
                localStateJson = """{"amountMinor":1000}""",
                remoteStateJson = """{"amountMinor":2000}""",
                status = ConflictStatus.RESOLVED_MERGE,
                detectedAtEpochMillis = 1700000000000L,
                resolvedAtEpochMillis = 1700000500000L,
                resolutionChoice = ConflictResolutionChoice.MERGE,
            )

        val entity = domain.toEntity()
        val backToDomain = entity.toDomain()
        assertEquals(domain, backToDomain)
    }

    @Test
    fun schemaVersion_isSeven() {
        assertEquals(7, BankitDatabase.SCHEMA_VERSION)
        assertNotNull(BankitDatabase.MIGRATION_6_7)
        assertEquals(6, BankitDatabase.MIGRATION_6_7.startVersion)
        assertEquals(7, BankitDatabase.MIGRATION_6_7.endVersion)
    }
}
