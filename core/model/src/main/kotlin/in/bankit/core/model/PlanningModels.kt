package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BudgetPeriod {
    MONTHLY,
    WEEKLY,
    YEARLY,
    CUSTOM,
}

@Serializable
data class Budget(
    val id: String,
    val name: String,
    val amount: Money,
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val categoryIds: List<String> = emptyList(),
    val accountIds: List<String> = emptyList(),
    val startDateEpochMillis: Long? = null,
    val endDateEpochMillis: Long? = null,
    val rolloverEnabled: Boolean = false,
)

@Serializable
data class BudgetProgress(
    val budget: Budget,
    val spentAmount: Money,
    val remainingAmount: Money,
    val percentUsed: Double,
    val isOverBudget: Boolean,
    val contributingTransactionCount: Int,
)

@Serializable
enum class GoalStatus {
    IN_PROGRESS,
    COMPLETED,
    PAUSED,
}

@Serializable
data class Goal(
    val id: String,
    val name: String,
    val targetAmount: Money,
    val currentAmount: Money = Money.zero(targetAmount.currency),
    val targetDateEpochMillis: Long? = null,
    val linkedAccountId: String? = null,
    val linkedCategoryId: String? = null,
    val status: GoalStatus = GoalStatus.IN_PROGRESS,
    val notes: String? = null,
)

@Serializable
data class GoalProgress(
    val goal: Goal,
    val progressPercentage: Double,
    val remainingAmount: Money,
    val projectedMonthlyContributionNeeded: Money? = null,
)
