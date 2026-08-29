package `in`.bankit.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Cadence {
    DAILY,
    WEEKLY,
    BIWEEKLY,
    MONTHLY,
    QUARTERLY,
    YEARLY,
    CUSTOM,
}

@Serializable
enum class RecurringStatus {
    CANDIDATE,
    ACTIVE,
    PAUSED,
    DISMISSED,
}

@Serializable
data class RecurringSeries(
    val id: String,
    val name: String,
    val cadence: Cadence = Cadence.MONTHLY,
    val expectedAmount: Money,
    val toleranceDays: Int = 3,
    val toleranceMinor: Long = 0L,
    val nextExpectedDateEpochMillis: Long,
    val lastOccurredEpochMillis: Long,
    val categoryId: String? = null,
    val merchantId: String? = null,
    val accountId: String? = null,
    val status: RecurringStatus = RecurringStatus.CANDIDATE,
    val confidenceScore: Double = 0.8,
    val notes: String? = null,
    val intervalDays: Int = 30,
    val occurrenceCount: Int = 2,
)

@Serializable
enum class SubscriptionBillingCycle {
    WEEKLY,
    MONTHLY,
    QUARTERLY,
    YEARLY,
}

@Serializable
enum class SubscriptionStatus {
    CANDIDATE,
    ACTIVE,
    CANCELLED,
    PAUSED,
}

@Serializable
data class Subscription(
    val id: String,
    val name: String,
    val merchantId: String? = null,
    val accountId: String? = null,
    val categoryId: String? = null,
    val billingCycle: SubscriptionBillingCycle = SubscriptionBillingCycle.MONTHLY,
    val amount: Money,
    val nextRenewalDateEpochMillis: Long,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val confidenceScore: Double = 0.9,
    val reminderDaysBefore: Int = 2,
    val notes: String? = null,
)

@Serializable
enum class UpcomingPaymentType {
    RECURRING_BILL,
    SUBSCRIPTION,
}

@Serializable
data class UpcomingPayment(
    val id: String,
    val name: String,
    val amount: Money,
    val dueDateEpochMillis: Long,
    val daysRemaining: Int,
    val type: UpcomingPaymentType,
    val categoryId: String? = null,
    val accountId: String? = null,
    val isOverdue: Boolean = false,
)

@Serializable
enum class InsightType {
    UNUSUAL_SPEND,
    RECURRING_CANDIDATE,
    SUBSCRIPTION_CANDIDATE,
    BUDGET_PACING_RISK,
    SAVINGS_RATE_SPIKE,
    SAVINGS_RATE_DROP,
    MONTHLY_COMPARISON,
    MERCHANT_SPIKE,
}

@Serializable
enum class InsightSeverity {
    INFO,
    POSITIVE,
    WARNING,
    CRITICAL,
}

@Serializable
data class InsightBasis(
    val metricName: String,
    val formulaDescription: String,
    val sampleSize: Int = 0,
    val baselineValue: String = "",
    val currentValue: String = "",
    val deviationMultiplier: Double = 0.0,
    val contributingTransactionIds: List<String> = emptyList(),
)

@Serializable
data class FinancialInsight(
    val id: String,
    val type: InsightType,
    val title: String,
    val message: String,
    val explanation: String,
    val basis: InsightBasis,
    val severity: InsightSeverity = InsightSeverity.INFO,
    val confidenceScore: Double = 1.0,
    val isDismissed: Boolean = false,
    val isActioned: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val targetEntityId: String? = null,
    val actionLabel: String? = null,
)

@Serializable
data class MonthlyTrend(
    val yearMonthKey: String, // e.g. "2026-08"
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val totalIncome: Money,
    val totalExpense: Money,
    val netSavings: Money,
    val savingsRatePercentage: Double,
    val topCategories: Map<String, Money> = emptyMap(),
    val topMerchants: Map<String, Money> = emptyMap(),
    val transactionCount: Int = 0,
)

@Serializable
data class MonthComparison(
    val currentPeriodKey: String,
    val previousPeriodKey: String,
    val currentExpense: Money,
    val previousExpense: Money,
    val expenseDeltaPercentage: Double,
    val currentIncome: Money,
    val previousIncome: Money,
    val incomeDeltaPercentage: Double,
    val currentSavingsRate: Double,
    val previousSavingsRate: Double,
    val topIncreasedCategoryName: String? = null,
    val topIncreasedCategoryDelta: Money? = null,
)

@Serializable
data class BudgetPacing(
    val budgetId: String,
    val budgetName: String,
    val periodDaysTotal: Int,
    val periodDaysElapsed: Int,
    val percentDaysElapsed: Double,
    val budgetLimit: Money,
    val spentAmount: Money,
    val percentBudgetUsed: Double,
    val projectedMonthEndSpend: Money,
    val projectedOverspendDayOfMonth: Int? = null,
    val burnRatePerDay: Money,
    val recommendedRemainingDailySpend: Money,
    val isPacingAheadOfTarget: Boolean,
)

@Serializable
data class MerchantFrequency(
    val merchantId: String,
    val merchantName: String,
    val totalSpent: Money,
    val transactionCount: Int,
    val averageTicketSize: Money,
    val lastTransactionEpochMillis: Long,
)
