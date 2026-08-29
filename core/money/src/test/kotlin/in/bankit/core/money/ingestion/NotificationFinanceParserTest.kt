package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationFinanceParserTest {
    @Test
    fun rejectsDisallowedPackages() {
        val result =
            NotificationFinanceParser.parseNotification(
                packageName = "com.whatsapp",
                title = "Mom",
                text = "Sent you Rs 500",
            )
        assertNull(result)
    }

    @Test
    fun rejectsOtpAndPromoAlerts() {
        val otpResult =
            NotificationFinanceParser.parseNotification(
                packageName = "com.hdfcbank.mobilebanking",
                title = "HDFC Bank OTP",
                text = "Your OTP for transaction of Rs. 1500 is 987654. Do not share with anyone.",
            )
        assertNull(otpResult)

        val promoResult =
            NotificationFinanceParser.parseNotification(
                packageName = "com.phonepe.app",
                title = "Cashback Offer!",
                text = "Win up to Rs 500 cashback on your next recharge! Click here.",
            )
        assertNull(promoResult)
    }

    @Test
    fun parsesDebitBankingNotification() {
        val parsed =
            NotificationFinanceParser.parseNotification(
                packageName = "com.hdfcbank.mobilebanking",
                title = "HDFC Bank Alert",
                text = "Rs 450.00 spent on HDFC Card ending 1234 at SWIGGY on 27-AUG-26. Bal: INR 45200.00",
            )
        assertNotNull(parsed)
        assertEquals(45000L, parsed!!.amount.minorUnits)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("SWIGGY", parsed.description)
    }

    @Test
    fun parsesUpiDebitNotification() {
        val parsed =
            NotificationFinanceParser.parseNotification(
                packageName = "com.google.android.apps.nbu.paisa.user",
                title = "Google Pay",
                text = "Paid ₹350.00 to Zomato UPI. Ref no: 423456789012",
            )
        assertNotNull(parsed)
        assertEquals(35000L, parsed!!.amount.minorUnits)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("423456789012", parsed.referenceNumber)
    }

    @Test
    fun parsesCreditNotification() {
        val parsed =
            NotificationFinanceParser.parseNotification(
                packageName = "com.phonepe.app",
                title = "PhonePe",
                text = "Received Rs. 1,200.00 from John Doe via UPI",
            )
        assertNotNull(parsed)
        assertEquals(120000L, parsed!!.amount.minorUnits)
        assertEquals(TransactionType.INCOME, parsed.type)
    }
}
