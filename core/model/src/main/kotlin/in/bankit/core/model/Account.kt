package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AccountType {
    CHECKING,
    SAVINGS,
    CREDIT_CARD,
    CASH,
    WALLET,
    LOAN,
    INVESTMENT,
}

@Serializable
enum class AccountCategory {
    ASSET,
    LIABILITY,
}

@Serializable
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val category: AccountCategory =
        when (type) {
            AccountType.CREDIT_CARD, AccountType.LOAN -> AccountCategory.LIABILITY
            else -> AccountCategory.ASSET
        },
    val currency: CurrencyCode = CurrencyCode.INR,
    val openingBalance: Money = Money.zero(currency),
    val currentBalance: Money = openingBalance,
    val isArchived: Boolean = false,
    val institutionName: String? = null,
    val colorHex: String? = null,
)
