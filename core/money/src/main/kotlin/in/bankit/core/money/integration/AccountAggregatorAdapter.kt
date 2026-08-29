package `in`.bankit.core.money.integration

import `in`.bankit.core.model.AaAccountData
import `in`.bankit.core.model.AaFetchRequest
import `in`.bankit.core.model.AaFetchResponse
import `in`.bankit.core.model.AaTransactionData
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.FetchType
import `in`.bankit.core.model.FrequencyUnit
import java.util.UUID

data class AaConsentRequest(
    val providerId: String,
    val fipId: String,
    val institutionName: String,
    val accountNumberMasked: String? = null,
    val purposeText: String,
    val dataRangeStartEpochMillis: Long,
    val dataRangeEndEpochMillis: Long,
    val expireEpochMillis: Long,
    val frequencyUnit: FrequencyUnit = FrequencyUnit.MONTH,
    val frequencyValue: Int = 1,
    val fetchType: FetchType = FetchType.PERIODIC,
)

interface AccountAggregatorAdapter {
    fun requestConsent(request: AaConsentRequest): ConsentArtifact

    fun fetchFinancialData(
        consent: ConsentArtifact,
        request: AaFetchRequest,
        currentTimeMillis: Long = System.currentTimeMillis(),
    ): Result<AaFetchResponse>

    fun revokeConsent(consent: ConsentArtifact): ConsentArtifact
}

class SandboxAccountAggregatorAdapter : AccountAggregatorAdapter {
    override fun requestConsent(request: AaConsentRequest): ConsentArtifact {
        val now = System.currentTimeMillis()
        val consentId = "consent_${UUID.randomUUID().toString().take(12)}"
        val consentHandle = "handle_${UUID.randomUUID().toString().take(16)}"
        val signature = "sig_rebit_${UUID.randomUUID().toString().replace("-", "").take(32)}"

        return ConsentArtifact(
            id = consentId,
            consentHandle = consentHandle,
            providerId = request.providerId,
            fipId = request.fipId,
            institutionName = request.institutionName,
            accountNumberMasked = request.accountNumberMasked ?: "XX${(1000..9999).random()}",
            status = ConsentStatus.ACTIVE,
            dataRangeStartEpochMillis = request.dataRangeStartEpochMillis,
            dataRangeEndEpochMillis = request.dataRangeEndEpochMillis,
            expireEpochMillis = request.expireEpochMillis,
            frequencyUnit = request.frequencyUnit,
            frequencyValue = request.frequencyValue,
            purposeText = request.purposeText,
            fetchType = request.fetchType,
            createdAtEpochMillis = now,
            revokedAtEpochMillis = null,
            signature = signature,
        )
    }

    override fun fetchFinancialData(
        consent: ConsentArtifact,
        request: AaFetchRequest,
        currentTimeMillis: Long,
    ): Result<AaFetchResponse> =
        runCatching {
            // Enforce Consent Validity Pre-Conditions (ReBIT / RBI conformance)
            if (consent.status != ConsentStatus.ACTIVE || consent.revokedAtEpochMillis != null) {
                throw IllegalStateException("Consent artifact is REVOKED or not active (id=${consent.id})")
            }

            if (currentTimeMillis >= consent.expireEpochMillis) {
                throw IllegalStateException("Consent artifact has EXPIRED on ${consent.expireEpochMillis}")
            }

            if (request.dataRangeStartEpochMillis < consent.dataRangeStartEpochMillis ||
                request.dataRangeEndEpochMillis > consent.dataRangeEndEpochMillis
            ) {
                throw IllegalArgumentException(
                    "Requested data range [${request.dataRangeStartEpochMillis}..${request.dataRangeEndEpochMillis}] " +
                        "exceeds consent artifact bounds [${consent.dataRangeStartEpochMillis}..${consent.dataRangeEndEpochMillis}]",
                )
            }

            val fetchId = "fetch_${UUID.randomUUID().toString().take(12)}"
            val accounts = generateSandboxAccounts(consent, request)

            AaFetchResponse(
                fetchId = fetchId,
                consentId = consent.id,
                accounts = accounts,
                fetchedAtEpochMillis = currentTimeMillis,
                status = "SUCCESS",
                errorMessage = null,
            )
        }

    override fun revokeConsent(consent: ConsentArtifact): ConsentArtifact {
        val now = System.currentTimeMillis()
        return consent.copy(
            status = ConsentStatus.REVOKED,
            revokedAtEpochMillis = now,
        )
    }

    private fun generateSandboxAccounts(
        consent: ConsentArtifact,
        request: AaFetchRequest,
    ): List<AaAccountData> {
        val maskedAcc = consent.accountNumberMasked ?: "XX8842"
        val start = request.dataRangeStartEpochMillis
        val end = request.dataRangeEndEpochMillis
        val duration = (end - start).coerceAtLeast(1000L)
        val step = duration / 6

        var currentBalance = 45000_00L // Rs 45,000.00

        val tx1 =
            AaTransactionData(
                transactionRef = "TXN_AA_001_${start + step}",
                timestampEpochMillis = start + step,
                amountMinor = 35000_00L,
                currency = "INR",
                type = "CREDIT",
                narration = "SALARY CREDIT - ACME CORP",
                balanceAfterMinor = currentBalance + 35000_00L,
                referenceNumber = "REF_SAL_001",
                mode = "NEFT",
            ).also { currentBalance += 35000_00L }

        val tx2 =
            AaTransactionData(
                transactionRef = "TXN_AA_002_${start + step * 2}",
                timestampEpochMillis = start + step * 2,
                amountMinor = 450_00L,
                currency = "INR",
                type = "DEBIT",
                narration = "UPI/SWIGGY/PAYTM/food@icici",
                balanceAfterMinor = currentBalance - 450_00L,
                referenceNumber = "UPI_SWIGGY_102",
                mode = "UPI",
            ).also { currentBalance -= 450_00L }

        val tx3 =
            AaTransactionData(
                transactionRef = "TXN_AA_003_${start + step * 3}",
                timestampEpochMillis = start + step * 3,
                amountMinor = 2100_00L,
                currency = "INR",
                type = "DEBIT",
                narration = "AMAZON RETAIL INDIA PVT LTD",
                balanceAfterMinor = currentBalance - 2100_00L,
                referenceNumber = "CARD_POS_4492",
                mode = "CARD",
            ).also { currentBalance -= 2100_00L }

        val tx4 =
            AaTransactionData(
                transactionRef = "TXN_AA_004_${start + step * 4}",
                timestampEpochMillis = start + step * 4,
                amountMinor = 1850_00L,
                currency = "INR",
                type = "DEBIT",
                narration = "ELECTRICITY BILL PAYMENT BESCOM",
                balanceAfterMinor = currentBalance - 1850_00L,
                referenceNumber = "BILL_BESCOM_99",
                mode = "UPI",
            ).also { currentBalance -= 1850_00L }

        val tx5 =
            AaTransactionData(
                transactionRef = "TXN_AA_005_${start + step * 5}",
                timestampEpochMillis = start + step * 5,
                amountMinor = 500_00L,
                currency = "INR",
                type = "CREDIT",
                narration = "CASHBACK RECEIVED CRED",
                balanceAfterMinor = currentBalance + 500_00L,
                referenceNumber = "CB_CRED_77",
                mode = "UPI",
            ).also { currentBalance += 500_00L }

        val account =
            AaAccountData(
                accountRef = "ACC_REF_${consent.fipId}_$maskedAcc",
                maskedAccountNumber = maskedAcc,
                accountType = "SAVINGS",
                institutionName = consent.institutionName,
                currency = "INR",
                currentBalanceMinor = currentBalance,
                transactions = listOf(tx1, tx2, tx3, tx4, tx5),
            )

        return listOf(account)
    }
}
