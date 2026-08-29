package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.TransactionType

object NotificationFinanceParser {
    private val ALLOWED_PACKAGES =
        setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app", // PhonePe
            "net.one97.paytm", // Paytm
            "in.org.npci.upiapp", // BHIM
            "com.dreamplug.androidapp", // CRED
            "com.hdfcbank.mobilebanking", // HDFC
            "com.sbi.lotusintouch", // SBI YONO
            "com.csam.icici.bank.imobile", // ICICI iMobile
            "com.axis.mobile", // Axis Mobile
        )

    private val OTP_OR_PROMO_REGEX =
        Regex(
            "(?i)(otp|one time password|verification code|login code|promo|" +
                "discount|cashback offer|congratulations|deal of the day|is due on|remind)",
        )

    private val AMOUNT_PATTERNS =
        listOf(
            // "Paid Rs. 150 to Swiggy", "Paid ₹340.00 to ...", "Debited by INR 1,500.00"
            Regex("(?i)(?:paid|debited|spent|sent|transferred|withdrawn)\\s+(?:by|of)?\\s*(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"),
            // "Credited with Rs. 5,000.00", "Received ₹1,200.00 from ..."
            Regex("(?i)(?:received|credited|deposited|added)\\s+(?:by|of|with)?\\s*(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"),
            // "INR 850.00 spent on ...", "Rs 450.00 debited from ..."
            Regex("(?i)(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:debited|spent|paid|withdrawn)"),
            // "INR 5,000.00 credited to ..."
            Regex("(?i)(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:credited|received|deposited)"),
        )

    private val COUNTERPARTY_PATTERNS =
        listOf(
            Regex("(?i)(?:to|at|towards)\\s+([A-Za-z0-9&._\\-\\s]{2,30}?)(?:\\s+(?:using|on|via|ref|upi|avl|bal|a/c)|$)"),
            Regex("(?i)(?:from|by)\\s+([A-Za-z0-9&._\\-\\s]{2,30}?)(?:\\s+(?:on|via|ref|upi|avl|bal|a/c)|$)"),
        )

    private val REFERENCE_PATTERNS =
        listOf(
            Regex("(?i)(?:upi\\s*ref(?:\\s*no)?|txn(?:\\s*id)?|ref(?:\\s*no)?)[\\s:]*([0-9a-zA-Z]{6,20})"),
        )

    fun isAllowedPackage(packageName: String): Boolean = ALLOWED_PACKAGES.contains(packageName.lowercase().trim())

    /**
     * Parses notification text and title. If non-financial, returns null immediately so caller can discard it.
     */
    fun parseNotification(
        packageName: String,
        title: String?,
        text: String?,
        timestampEpochMillis: Long = System.currentTimeMillis(),
    ): ParsedRecord? {
        val fullContent = "${title.orEmpty()} ${text.orEmpty()}".trim()
        if (fullContent.isBlank()) return null

        // Discard OTPs, promotions, or non-transaction alerts
        if (OTP_OR_PROMO_REGEX.containsMatchIn(fullContent)) {
            return null
        }

        val (amount, isExpense) = extractAmountAndDirection(fullContent) ?: return null
        val counterparty = extractCounterparty(fullContent)
        val reference = extractReference(fullContent)

        val description =
            when {
                !counterparty.isNullOrBlank() -> counterparty.trim()
                !title.isNullOrBlank() -> title.trim()
                else -> "Notification Transaction"
            }

        return ParsedRecord(
            rawIndex = 0,
            timestampEpochMillis = timestampEpochMillis,
            description = description,
            amount = amount,
            type = if (isExpense) TransactionType.EXPENSE else TransactionType.INCOME,
            referenceNumber = reference,
            merchantRaw = counterparty,
            rawContent = "$packageName | $fullContent",
        )
    }

    private fun extractAmountAndDirection(content: String): Pair<Money, Boolean>? {
        for (pattern in AMOUNT_PATTERNS) {
            val match = pattern.find(content)
            if (match != null) {
                val amtGroup = match.groupValues[1]
                val money = CsvDateHelper.parseAmount(amtGroup, CurrencyCode.INR)
                if (money.minorUnits > 0) {
                    val isExpense = content.contains(Regex("(?i)(paid|debited|spent|sent|transferred|withdrawn)"))
                    return Pair(money, isExpense)
                }
            }
        }
        return null
    }

    private fun extractCounterparty(content: String): String? {
        for (pattern in COUNTERPARTY_PATTERNS) {
            val match = pattern.find(content)
            if (match != null) {
                val candidate = match.groupValues[1].trim()
                if (candidate.length in 2..30 && !candidate.matches(Regex("(?i)(bank|account|a/c|card|your|rs|inr)"))) {
                    return candidate
                }
            }
        }
        return null
    }

    private fun extractReference(content: String): String? {
        for (pattern in REFERENCE_PATTERNS) {
            val match = pattern.find(content)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return null
    }
}
