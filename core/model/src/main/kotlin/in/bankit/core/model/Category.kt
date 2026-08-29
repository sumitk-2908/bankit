package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class CategoryType {
    EXPENSE,
    INCOME,
    TRANSFER,
}

@Serializable
data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val icon: String,
    val colorHex: String,
    val isSystem: Boolean = false,
    val parentCategoryId: String? = null,
) {
    companion object {
        val DEFAULT_CATEGORIES: List<Category> =
            listOf(
                def("cat_groceries", "Groceries & Daily", CategoryType.EXPENSE, "shopping_cart", "#4CAF50"),
                def("cat_dining", "Dining & Food", CategoryType.EXPENSE, "restaurant", "#FF9800"),
                def("cat_utilities", "Bills & Utilities", CategoryType.EXPENSE, "bolt", "#2196F3"),
                def("cat_housing", "Rent & Housing", CategoryType.EXPENSE, "home", "#9C27B0"),
                def("cat_transport", "Transport & Fuel", CategoryType.EXPENSE, "directions_car", "#00BCD4"),
                def("cat_shopping", "Shopping & Fashion", CategoryType.EXPENSE, "shopping_bag", "#E91E63"),
                def("cat_health", "Health & Medical", CategoryType.EXPENSE, "local_hospital", "#F44336"),
                def("cat_entertainment", "Entertainment & Leisure", CategoryType.EXPENSE, "movie", "#673AB7"),
                def("cat_personal_care", "Personal Care", CategoryType.EXPENSE, "spa", "#009688"),
                def("cat_education", "Education & Fees", CategoryType.EXPENSE, "school", "#3F51B5"),
                def("cat_salary", "Salary & Wages", CategoryType.INCOME, "account_balance_wallet", "#2E7D32"),
                def("cat_business", "Business & Freelance", CategoryType.INCOME, "work", "#1565C0"),
                def("cat_investments", "Investments & Dividends", CategoryType.INCOME, "trending_up", "#00838F"),
                def("cat_other_income", "Other Income", CategoryType.INCOME, "attach_money", "#388E3C"),
                def("cat_transfer", "Internal Transfer", CategoryType.TRANSFER, "swap_horiz", "#607D8B"),
            )

        private fun def(
            id: String,
            name: String,
            type: CategoryType,
            icon: String,
            colorHex: String,
        ): Category =
            Category(
                id = id,
                name = name,
                type = type,
                icon = icon,
                colorHex = colorHex,
                isSystem = true,
            )
    }
}
