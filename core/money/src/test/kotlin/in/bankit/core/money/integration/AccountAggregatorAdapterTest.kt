package `in`.bankit.core.money.integration

import `in`.bankit.core.model.AaFetchRequest
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAggregatorAdapterTest {
    private val adapter = SandboxAccountAggregatorAdapter()

    @Test
    fun fetchFinancialData_validConsent_returnsStructuredAccountData() {
        val consent =
            ConsentArtifact(
                id = "consent_valid",
                consentHandle = "handle_1",
                providerId = "SETU",
                fipId = "FIP-SBI",
                institutionName = "State Bank of India",
                accountNumberMasked = "XX9921",
                status = ConsentStatus.ACTIVE,
                dataRangeStartEpochMillis = 1700000000000L,
                dataRangeEndEpochMillis = 1705000000000L,
                expireEpochMillis = 1710000000000L,
                purposeText = "Financial Planning",
            )

        val request =
            AaFetchRequest(
                consentId = consent.id,
                dataRangeStartEpochMillis = 1700000000000L,
                dataRangeEndEpochMillis = 1705000000000L,
            )

        val result = adapter.fetchFinancialData(consent, request, currentTimeMillis = 1702000000000L)
        assertTrue(result.isSuccess)

        val response = result.getOrThrow()
        assertEquals("SUCCESS", response.status)
        assertEquals("consent_valid", response.consentId)
        assertEquals(1, response.accounts.size)

        val account = response.accounts[0]
        assertEquals("XX9921", account.maskedAccountNumber)
        assertEquals("State Bank of India", account.institutionName)
        assertEquals("INR", account.currency)
        assertTrue(account.currentBalanceMinor > 0)
        assertTrue(account.transactions.isNotEmpty())

        for (tx in account.transactions) {
            assertNotNull(tx.transactionRef)
            assertTrue(tx.amountMinor > 0)
            assertEquals("INR", tx.currency)
            assertTrue(tx.type == "DEBIT" || tx.type == "CREDIT")
            assertNotNull(tx.narration)
            assertNotNull(tx.mode)
            assertTrue(tx.timestampEpochMillis in 1700000000000L..1705000000000L)
        }
    }
}
