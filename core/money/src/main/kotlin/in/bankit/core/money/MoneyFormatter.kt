package `in`.bankit.core.money

import `in`.bankit.core.model.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

class MoneyFormatter(
    private val locale: Locale = Locale.forLanguageTag("en-IN"),
) {
    companion object {
        val DEFAULT = MoneyFormatter()

        fun format(
            money: Money,
            fractionDigits: Int = 2,
        ): String = DEFAULT.format(money, fractionDigits)
    }

    fun format(
        money: Money,
        fractionDigits: Int = 2,
    ): String {
        val formatter =
            NumberFormat.getCurrencyInstance(locale).apply {
                currency = Currency.getInstance(money.currency.value)
                minimumFractionDigits = fractionDigits
                maximumFractionDigits = fractionDigits
            }
        val majorUnits = BigDecimal.valueOf(money.minorUnits, fractionDigits)
        return formatter.format(majorUnits)
    }
}
