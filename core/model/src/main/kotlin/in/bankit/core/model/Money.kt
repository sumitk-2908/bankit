package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Money(
    val minorUnits: Long,
    val currency: CurrencyCode,
) {
    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = Math.addExact(minorUnits, other.minorUnits))
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = Math.subtractExact(minorUnits, other.minorUnits))
    }

    operator fun unaryMinus(): Money = copy(minorUnits = Math.negateExact(minorUnits))

    fun isZero(): Boolean = minorUnits == 0L

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) { "Money arithmetic requires matching currencies" }
    }

    companion object {
        fun zero(currency: CurrencyCode): Money = Money(0L, currency)
    }
}
