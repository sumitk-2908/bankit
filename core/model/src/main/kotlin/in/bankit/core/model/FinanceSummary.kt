package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class FinanceSummary(
    val totalAssets: Money,
    val totalLiabilities: Money,
    val netWorth: Money,
    val monthlySpending: Money,
    val monthlyIncome: Money,
    val netCashFlow: Money,
    val savingsRatePercentage: Double,
) {
    companion object {
        fun zero(currency: CurrencyCode = CurrencyCode.INR): FinanceSummary =
            FinanceSummary(
                totalAssets = Money.zero(currency),
                totalLiabilities = Money.zero(currency),
                netWorth = Money.zero(currency),
                monthlySpending = Money.zero(currency),
                monthlyIncome = Money.zero(currency),
                netCashFlow = Money.zero(currency),
                savingsRatePercentage = 0.0,
            )
    }
}
