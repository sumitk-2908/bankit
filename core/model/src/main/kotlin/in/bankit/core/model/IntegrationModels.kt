package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ConsentStatus {
    PENDING,
    ACTIVE,
    REVOKED,
    EXPIRED,
}

@Serializable
enum class FetchType {
    ONETIME,
    PERIODIC,
}

@Serializable
enum class FrequencyUnit {
    DAY,
    WEEK,
    MONTH,
    YEAR,
}

@Serializable
data class ConsentArtifact(
    val id: String,
    val consentHandle: String,
    val providerId: String,
    val fipId: String,
    val institutionName: String,
    val accountNumberMasked: String? = null,
    val status: ConsentStatus,
    val dataRangeStartEpochMillis: Long,
    val dataRangeEndEpochMillis: Long,
    val expireEpochMillis: Long,
    val frequencyUnit: FrequencyUnit = FrequencyUnit.MONTH,
    val frequencyValue: Int = 1,
    val purposeText: String,
    val fetchType: FetchType = FetchType.PERIODIC,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val revokedAtEpochMillis: Long? = null,
    val signature: String? = null,
) {
    fun isValidNow(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        return status == ConsentStatus.ACTIVE &&
            revokedAtEpochMillis == null &&
            currentTimeMillis < expireEpochMillis
    }
}

@Serializable
data class AaFetchRequest(
    val consentId: String,
    val dataRangeStartEpochMillis: Long,
    val dataRangeEndEpochMillis: Long,
)

@Serializable
data class AaTransactionData(
    val transactionRef: String,
    val timestampEpochMillis: Long,
    val amountMinor: Long,
    val currency: String = "INR",
    val type: String, // "DEBIT" or "CREDIT"
    val narration: String,
    val balanceAfterMinor: Long? = null,
    val referenceNumber: String? = null,
    val mode: String? = null, // "UPI", "NEFT", "IMPS", "CARD", "ATM"
)

@Serializable
data class AaAccountData(
    val accountRef: String,
    val maskedAccountNumber: String,
    val accountType: String, // "SAVINGS", "CURRENT", "CREDIT_CARD"
    val institutionName: String,
    val currency: String = "INR",
    val currentBalanceMinor: Long,
    val transactions: List<AaTransactionData> = emptyList(),
)

@Serializable
data class AaFetchResponse(
    val fetchId: String,
    val consentId: String,
    val accounts: List<AaAccountData>,
    val fetchedAtEpochMillis: Long = System.currentTimeMillis(),
    val status: String = "SUCCESS",
    val errorMessage: String? = null,
)

// --- E2EE Sync Protocol Models ---

@Serializable
enum class DeviceTrustState {
    TRUSTED,
    UNTRUSTED,
    PENDING_VERIFICATION,
}

@Serializable
data class SyncDevice(
    val deviceId: String,
    val deviceName: String,
    val publicKeyHex: String,
    val fingerprint: String = "",
    val enrolledAtEpochMillis: Long = System.currentTimeMillis(),
    val lastSeenEpochMillis: Long = System.currentTimeMillis(),
    val isRevoked: Boolean = false,
    val trustState: DeviceTrustState = DeviceTrustState.TRUSTED,
)

@Serializable
enum class SyncOperationType {
    INSERT,
    UPDATE,
    DELETE,
}

@Serializable
data class SyncChange(
    val id: String,
    val changeSeq: Long,
    val entityType: String, // "TRANSACTION", "ACCOUNT", "BUDGET", "GOAL", "CATEGORY", "MERCHANT"
    val entityId: String,
    val operationType: SyncOperationType,
    val encryptedPayload: String, // Base64 ciphertext
    val nonceHex: String,
    val authTagHex: String,
    val deviceId: String,
    val createdEpochMillis: Long = System.currentTimeMillis(),
    val isAcknowledged: Boolean = false,
)

@Serializable
data class SyncTombstone(
    val id: String,
    val entityType: String,
    val entityId: String,
    val deletedAtEpochMillis: Long = System.currentTimeMillis(),
    val deviceId: String,
    val syncSeq: Long,
)

@Serializable
enum class ConflictType {
    CONCURRENT_UPDATE,
    UPDATE_AFTER_DELETE,
}

@Serializable
enum class ConflictStatus {
    PENDING,
    RESOLVED_LOCAL,
    RESOLVED_REMOTE,
    RESOLVED_MERGE,
}

@Serializable
enum class ConflictResolutionChoice {
    KEEP_LOCAL,
    ACCEPT_REMOTE,
    MERGE,
}

@Serializable
data class SyncConflict(
    val id: String,
    val entityType: String,
    val entityId: String,
    val localChangeId: String,
    val remoteChangeId: String,
    val conflictType: ConflictType,
    val localStateJson: String,
    val remoteStateJson: String,
    val status: ConflictStatus = ConflictStatus.PENDING,
    val detectedAtEpochMillis: Long = System.currentTimeMillis(),
    val resolvedAtEpochMillis: Long? = null,
    val resolutionChoice: ConflictResolutionChoice? = null,
)

@Serializable
data class SyncEnvelope(
    val envelopeId: String,
    val senderDeviceId: String,
    val targetDeviceId: String? = null,
    val minSeq: Long,
    val maxSeq: Long,
    val changes: List<SyncChange> = emptyList(),
    val tombstones: List<SyncTombstone> = emptyList(),
    val sentAtEpochMillis: Long = System.currentTimeMillis(),
    val signatureHex: String? = null,
)

@Serializable
data class SyncSessionReport(
    val sessionId: String,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long,
    val changesPushedCount: Int,
    val changesPulledCount: Int,
    val conflictsDetectedCount: Int,
    val tombstonesAppliedCount: Int,
    val isSuccessful: Boolean,
    val errorMessage: String? = null,
)
