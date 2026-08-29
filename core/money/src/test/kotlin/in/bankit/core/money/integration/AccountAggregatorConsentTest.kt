package `in`.bankit.core.money.integration

import `in`.bankit.core.model.AaFetchRequest
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.FetchType
import `in`.bankit.core.model.FrequencyUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAggregatorConsentTest {
    private val adapter = SandboxAccountAggregatorAdapter()

    @Test
    fun requestConsent_createsActiveConsentArtifactWithSignature() {
        val request =
            AaConsentRequest(
                providerId = "SETU",
                fipId = "FIP-HDFC",
                institutionName = "HDFC Bank",
                accountNumberMasked = "XX4321",
                purposeText = "Financial Insights and Categorization",
                dataRangeStartEpochMillis = 1700000000000L,
                dataRangeEndEpochMillis = 1705000000000L,
                expireEpochMillis = 1710000000000L,
                frequencyUnit = FrequencyUnit.MONTH,
                frequencyValue = 1,
                fetchType = FetchType.PERIODIC,
            )

        val consent = adapter.requestConsent(request)

        assertTrue(consent.id.startsWith("consent_"))
        assertTrue(consent.consentHandle.startsWith("handle_"))
        assertEquals(ConsentStatus.ACTIVE, consent.status)
        assertNull(consent.revokedAtEpochMillis)
        assertNotNull(consent.signature)
        assertTrue(consent.signature!!.startsWith("sig_rebit_"))
        assertEquals("HDFC Bank", consent.institutionName)
        assertEquals("XX4321", consent.accountNumberMasked)
    }

    @Test
    fun consentValidity_activeAndWithinTimeWindow_isValid() {
        val consent =
            ConsentArtifact(
                id = "c1",
                consentHandle = "h1",
                providerId = "SETU",
                fipId = "FIP-SBI",
                institutionName = "SBI",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 5000L,
                purposeText = "Personal Finance Tracking",
            )

        assertTrue(consent.isValidNow(currentTimeMillis = 3000L))
        assertFalse(consent.isValidNow(currentTimeMillis = 5000L)) // At expiry
        assertFalse(consent.isValidNow(currentTimeMillis = 6000L)) // After expiry
    }

    @Test
    fun revokeConsent_immediatelySetsStatusAndInvalidates() {
        val consent =
            ConsentArtifact(
                id = "c1",
                consentHandle = "h1",
                providerId = "SETU",
                fipId = "FIP-SBI",
                institutionName = "SBI",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 5000L,
                purposeText = "Personal Finance Tracking",
            )

        assertTrue(consent.isValidNow(3000L))

        val revoked = adapter.revokeConsent(consent)
        assertEquals(ConsentStatus.REVOKED, revoked.status)
        assertNotNull(revoked.revokedAtEpochMillis)
        assertFalse(revoked.isValidNow(3000L))
    }

    @Test
    fun fetchFinancialData_withRevokedConsent_failsStrictly() {
        val consent =
            ConsentArtifact(
                id = "c_revoked",
                consentHandle = "h_revoked",
                providerId = "SETU",
                fipId = "FIP-ICICI",
                institutionName = "ICICI Bank",
                status = ConsentStatus.REVOKED,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 5000L,
                purposeText = "Personal Finance Tracking",
                revokedAtEpochMillis = 1500L,
            )

        val request =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
            )

        val result = adapter.fetchFinancialData(consent, request, currentTimeMillis = 1600L)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("REVOKED"))
    }

    @Test
    fun fetchFinancialData_withExpiredConsent_failsStrictly() {
        val consent =
            ConsentArtifact(
                id = "c_expired",
                consentHandle = "h_expired",
                providerId = "SETU",
                fipId = "FIP-ICICI",
                institutionName = "ICICI Bank",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 3000L,
                purposeText = "Personal Finance Tracking",
            )

        val request =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
            )

        val result = adapter.fetchFinancialData(consent, request, currentTimeMillis = 3500L)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("EXPIRED"))
    }

    @Test
    fun fetchFinancialData_exceedingAuthorizedDateRange_failsStrictly() {
        val consent =
            ConsentArtifact(
                id = "c_bounded",
                consentHandle = "h_bounded",
                providerId = "SETU",
                fipId = "FIP-ICICI",
                institutionName = "ICICI Bank",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1000L,
                dataRangeEndEpochMillis = 2000L,
                expireEpochMillis = 5000L,
                purposeText = "Personal Finance Tracking",
            )

        // Requesting data from 500L (before authorized start 1000L)
        val requestBefore =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = 500L,
                dataRangeEndEpochMillis = 1500L,
            )
        val resultBefore = adapter.fetchFinancialData(consent, requestBefore, currentTimeMillis = 1500L)
        assertTrue(resultBefore.isFailure)
        assertTrue(resultBefore.exceptionOrNull() is IllegalArgumentException)

        // Requesting data up to 2500L (after authorized end 2000L)
        val requestAfter =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = 1200L,
                dataRangeEndEpochMillis = 2500L,
            )
        val resultAfter = adapter.fetchFinancialData(consent, requestAfter, currentTimeMillis = 1500L)
        assertTrue(resultAfter.isFailure)
        assertTrue(resultAfter.exceptionOrNull() is IllegalArgumentException)
    }
}
