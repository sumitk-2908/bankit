package `in`.bankit.core.money

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import java.math.BigDecimal
import java.math.RoundingMode

object MoneyParser {
    fun parseMajorUnits(
        value: String,
        currency: CurrencyCode,
        fractionDigits: Int = 2,
    ): Money {
        require(fractionDigits in 0..9) { "Fraction digits must be between 0 and 9" }
        val normalized = value.trim().replace(",", "")
        require(DECIMAL.matches(normalized)) { "Amount is not a valid decimal number" }

        val scale = BigDecimal.TEN.pow(fractionDigits)
        val minorUnits =
            BigDecimal(normalized)
                .multiply(scale)
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact()
        return Money(minorUnits, currency)
    }

    fun parseMinorUnits(
        value: String,
        fractionDigits: Int = 2,
    ): Long? {
        val normalized = value.trim().replace(",", "")
        if (!DECIMAL.matches(normalized)) return null
        return runCatching {
            val scale = BigDecimal.TEN.pow(fractionDigits)
            BigDecimal(normalized)
                .multiply(scale)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        }.getOrNull()
    }

    private val DECIMAL = Regex("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)")
}
