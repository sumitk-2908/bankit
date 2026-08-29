package `in`.bankit.core.money.ingestion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserSecurityTest {
    @Test
    fun isAllowedPackage_rejectsUnauthorizedOrSpoofedPackageNames() {
        assertFalse(NotificationFinanceParser.isAllowedPackage("com.evil.malware"))
        assertFalse(NotificationFinanceParser.isAllowedPackage("com.google.android.apps.nbu.paisa.fake"))
        assertFalse(NotificationFinanceParser.isAllowedPackage("com.whatsapp"))
        assertFalse(NotificationFinanceParser.isAllowedPackage("org.telegram.messenger"))

        assertTrue(NotificationFinanceParser.isAllowedPackage("com.google.android.apps.nbu.paisa.user"))
        assertTrue(NotificationFinanceParser.isAllowedPackage("com.phonepe.app"))
        assertTrue(NotificationFinanceParser.isAllowedPackage("net.one97.paytm"))
    }

    @Test
    fun parseNotification_rejectsOtpAndTwoFactorCodes() {
        val otpAlert1 =
            NotificationFinanceParser.parseNotification(
                packageName = "com.sbi.lotusintouch",
                title = "SBI Banking Alert",
                text = "Your OTP for transaction of Rs. 5000 is 123456. Do not share with anyone.",
            )
        assertNull("OTP notifications must be strictly discarded", otpAlert1)

        val otpAlert2 =
            NotificationFinanceParser.parseNotification(
                packageName = "com.hdfcbank.mobilebanking",
                title = "One Time Password",
                text = "Verification code: 998877 for your payment of Rs 1,200.00",
            )
        assertNull("Verification codes must be strictly discarded", otpAlert2)
    }

    @Test
    fun parseNotification_rejectsPromotionalAlerts() {
        val promo1 =
            NotificationFinanceParser.parseNotification(
                packageName = "com.phonepe.app",
                title = "Cashback Offer!",
                text = "Congratulations! Get up to Rs. 100 cashback on your next bill payment.",
            )
        assertNull("Promotional alerts must be ignored", promo1)

        val promo2 =
            NotificationFinanceParser.parseNotification(
                packageName = "net.one97.paytm",
                title = "Deal of the Day",
                text = "Flat 50% discount on food orders via Paytm.",
            )
        assertNull("Marketing notifications must be ignored", promo2)
    }

    @Test
    fun parseNotification_handlesExtremelyLongOrMalformedInputGracefully() {
        val longString = "A".repeat(20000)
        val result =
            NotificationFinanceParser.parseNotification(
                packageName = "com.google.android.apps.nbu.paisa.user",
                title = longString,
                text = longString,
            )
        assertNull(result)
    }
}
