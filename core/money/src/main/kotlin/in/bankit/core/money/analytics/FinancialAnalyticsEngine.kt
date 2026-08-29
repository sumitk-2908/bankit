package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetPacing
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.InsightBasis
import `in`.bankit.core.model.InsightSeverity
import `in`.bankit.core.model.InsightType
import `in`.bankit.core.model.MerchantFrequency
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.MonthComparison
import `in`.bankit.core.model.MonthlyTrend
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.model.UpcomingPayment
import `in`.bankit.core.model.UpcomingPaymentType
import `in`.bankit.core.money.FinanceEngine
import `in`.bankit.core.money.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object FinancialAnalyticsEngine {
    fun computeMonthlyTrends(
        transactions: List<Transaction>,
        monthsBack: Int = 6,
        currency: CurrencyCode = CurrencyCode.INR,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): List<MonthlyTrend> {
        val calendar =
            Calendar.getInstance().apply {
                timeInMillis = nowEpochMillis
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

        val trends = mutableListOf<MonthlyTrend>()
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)

        for (i in 0 until monthsBack) {
            val startCal = calendar.clone() as Calendar
            val endCal = calendar.clone() as Calendar
            endCal.add(Calendar.MONTH, 1)
            val startMillis = startCal.timeInMillis
            val endMillis = endCal.timeInMillis - 1
            val key = monthFormat.format(startCal.time)

            var income = Money.zero(currency)
            var expense = Money.zero(currency)
            val catSpending = mutableMapOf<String, Money>()
            val merchSpending = mutableMapOf<String, Money>()
            var txCount = 0

            val reversedIds = getReversedTransactionIds(transactions)

            for (tx in transactions) {
                if (tx.amount.currency != currency) continue
                if (tx.timestampEpochMillis !in startMillis..endMillis) continue
                if (reversedIds.contains(tx.id)) continue

                val isRefund = tx.links.any { it.linkType == TransactionLinkType.REFUND_OF }

                when (tx.type) {
                    TransactionType.EXPENSE -> {
                        expense += tx.amount
                        txCount++
                        val catId = tx.categoryId ?: "uncategorized"
                        catSpending[catId] = catSpending.getOrDefault(catId, Money.zero(currency)) + tx.amount
                        val merchKey = tx.merchantId ?: tx.description.take(20)
                        merchSpending[merchKey] = merchSpending.getOrDefault(merchKey, Money.zero(currency)) + tx.amount
                    }
                    TransactionType.INCOME -> {
                        if (isRefund) {
                            expense -= tx.amount
                            if (expense.minorUnits < 0) expense = Money.zero(currency)
                        } else {
                            income += tx.amount
                            txCount++
                        }
                    }
                    else -> Unit
                }
            }

            val netSavings = income - expense
            val savingsRate =
                if (income.minorUnits > 0 && netSavings.minorUnits > 0) {
                    (netSavings.minorUnits.toDouble() / income.minorUnits.toDouble()) * 100.0
                } else {
                    0.0
                }

            trends.add(
                MonthlyTrend(
                    yearMonthKey = key,
                    startEpochMillis = startMillis,
                    endEpochMillis = endMillis,
                    totalIncome = income,
                    totalExpense = expense,
                    netSavings = netSavings,
                    savingsRatePercentage = savingsRate,
                    topCategories = catSpending,
                    topMerchants = merchSpending,
                    transactionCount = txCount,
                ),
            )

            calendar.add(Calendar.MONTH, -1)
        }

        return trends.reversed()
    }

    fun computeMonthComparison(
        currentTxs: List<Transaction>,
        previousTxs: List<Transaction>,
        categories: List<Category> = emptyList(),
        currency: CurrencyCode = CurrencyCode.INR,
    ): MonthComparison {
        val currentSummary =
            FinanceEngine.computeSummary(
                accounts = emptyList(),
                transactions = currentTxs,
                periodStartEpochMillis = 0,
                periodEndEpochMillis = Long.MAX_VALUE,
                currency = currency,
            )

        val previousSummary =
            FinanceEngine.computeSummary(
                accounts = emptyList(),
                transactions = previousTxs,
                periodStartEpochMillis = 0,
                periodEndEpochMillis = Long.MAX_VALUE,
                currency = currency,
            )

        val expenseDelta =
            if (previousSummary.monthlySpending.minorUnits > 0) {
                (
                    (currentSummary.monthlySpending.minorUnits - previousSummary.monthlySpending.minorUnits).toDouble() /
                        previousSummary.monthlySpending.minorUnits.toDouble()
                ) * 100.0
            } else {
                0.0
            }

        val incomeDelta =
            if (previousSummary.monthlyIncome.minorUnits > 0) {
                (
                    (currentSummary.monthlyIncome.minorUnits - previousSummary.monthlyIncome.minorUnits).toDouble() /
                        previousSummary.monthlyIncome.minorUnits.toDouble()
                ) * 100.0
            } else {
                0.0
            }

        // Find top increased category
        val currentCatSpend = FinanceEngine.computeCategorySpending(currentTxs, 0, Long.MAX_VALUE, currency)
        val previousCatSpend = FinanceEngine.computeCategorySpending(previousTxs, 0, Long.MAX_VALUE, currency)
        val categoriesById = categories.associateBy { it.id }

        var topIncreasedCatName: String? = null
        var maxIncreaseMinor = 0L

        for ((catId, currentAmt) in currentCatSpend) {
            val prevAmt = previousCatSpend.getOrDefault(catId, Money.zero(currency))
            val diff = currentAmt.minorUnits - prevAmt.minorUnits
            if (diff > maxIncreaseMinor && diff >= 50000L) {
                maxIncreaseMinor = diff
                topIncreasedCatName = categoriesById[catId]?.name ?: catId
            }
        }

        val monthFormat = SimpleDateFormat("MMM yyyy", Locale.US)
        val now = Calendar.getInstance()
        val currentLabel = monthFormat.format(now.time)
        now.add(Calendar.MONTH, -1)
        val prevLabel = monthFormat.format(now.time)

        return MonthComparison(
            currentPeriodKey = currentLabel,
            previousPeriodKey = prevLabel,
            currentExpense = currentSummary.monthlySpending,
            previousExpense = previousSummary.monthlySpending,
            expenseDeltaPercentage = expenseDelta,
            currentIncome = currentSummary.monthlyIncome,
            previousIncome = previousSummary.monthlyIncome,
            incomeDeltaPercentage = incomeDelta,
            currentSavingsRate = currentSummary.savingsRatePercentage,
            previousSavingsRate = previousSummary.savingsRatePercentage,
            topIncreasedCategoryName = topIncreasedCatName,
            topIncreasedCategoryDelta = if (maxIncreaseMinor > 0) Money(maxIncreaseMinor, currency) else null,
        )
    }

    fun computeBudgetPacings(
        budgets: List<Budget>,
        transactions: List<Transaction>,
        currentEpochMillis: Long = System.currentTimeMillis(),
    ): List<BudgetPacing> {
        val calendar = Calendar.getInstance().apply { timeInMillis = currentEpochMillis }
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val percentDaysElapsed = (dayOfMonth.toDouble() / daysInMonth.toDouble()) * 100.0

        val calendarStart =
            Calendar.getInstance().apply {
                timeInMillis = currentEpochMillis
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        val monthStartMillis = calendarStart.timeInMillis

        val calendarEnd =
            (calendarStart.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
            }
        val monthEndMillis = calendarEnd.timeInMillis - 1

        return budgets.map { budget ->
            val start = budget.startDateEpochMillis ?: monthStartMillis
            val end = budget.endDateEpochMillis ?: monthEndMillis
            val progress = FinanceEngine.computeBudgetProgress(budget, transactions, start, end)

            val spent = progress.spentAmount
            val limit = budget.amount
            val currency = limit.currency

            val burnRatePerDay =
                if (dayOfMonth > 0) {
                    Money((spent.minorUnits / dayOfMonth.toDouble()).roundToLong(), currency)
                } else {
                    Money.zero(currency)
                }

            val projectedSpendMinor = (burnRatePerDay.minorUnits * daysInMonth).toLong()
            val projectedSpend = Money(projectedSpendMinor, currency)

            val remainingDays = max(1, daysInMonth - dayOfMonth)
            val remainingBudgetMinor = max(0L, limit.minorUnits - spent.minorUnits)
            val recommendedDailySpend = Money((remainingBudgetMinor / remainingDays.toDouble()).roundToLong(), currency)

            val isPacingAhead = progress.percentUsed > percentDaysElapsed

            val overspendDay: Int? =
                if (burnRatePerDay.minorUnits > 0 && projectedSpendMinor > limit.minorUnits) {
                    val day = (limit.minorUnits.toDouble() / burnRatePerDay.minorUnits.toDouble()).roundToInt()
                    min(daysInMonth, max(1, day))
                } else {
                    null
                }

            BudgetPacing(
                budgetId = budget.id,
                budgetName = budget.name,
                periodDaysTotal = daysInMonth,
                periodDaysElapsed = dayOfMonth,
                percentDaysElapsed = percentDaysElapsed,
                budgetLimit = limit,
                spentAmount = spent,
                percentBudgetUsed = progress.percentUsed,
                projectedMonthEndSpend = projectedSpend,
                projectedOverspendDayOfMonth = overspendDay,
                burnRatePerDay = burnRatePerDay,
                recommendedRemainingDailySpend = recommendedDailySpend,
                isPacingAheadOfTarget = isPacingAhead,
            )
        }
    }

    fun computeMerchantFrequencies(
        transactions: List<Transaction>,
        minCount: Int = 2,
        currency: CurrencyCode = CurrencyCode.INR,
    ): List<MerchantFrequency> {
        val reversedIds = getReversedTransactionIds(transactions)
        val merchantTxs = mutableMapOf<String, MutableList<Transaction>>()

        for (tx in transactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            if (tx.amount.currency != currency) continue
            if (reversedIds.contains(tx.id)) continue

            val key =
                tx.merchantId ?: tx.description
                    .trim()
                    .lowercase()
                    .take(25)
            merchantTxs.getOrPut(key) { mutableListOf() }.add(tx)
        }

        val frequencies = mutableListOf<MerchantFrequency>()

        for ((key, txs) in merchantTxs) {
            if (txs.size < minCount) continue

            val totalMinor = txs.sumOf { it.amount.minorUnits }
            val totalMoney = Money(totalMinor, currency)
            val avgMinor = totalMinor / txs.size
            val avgMoney = Money(avgMinor, currency)
            val lastTx = txs.maxByOrNull { it.timestampEpochMillis }

            frequencies.add(
                MerchantFrequency(
                    merchantId = key,
                    merchantName = key.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } },
                    totalSpent = totalMoney,
                    transactionCount = txs.size,
                    averageTicketSize = avgMoney,
                    lastTransactionEpochMillis = lastTx?.timestampEpochMillis ?: 0L,
                ),
            )
        }

        return frequencies.sortedByDescending { it.totalSpent.minorUnits }
    }

    fun computeUpcomingPayments(
        recurringSeries: List<RecurringSeries>,
        subscriptions: List<Subscription>,
        horizonDays: Int = 14,
        currentEpochMillis: Long = System.currentTimeMillis(),
    ): List<UpcomingPayment> {
        val upcoming = mutableListOf<UpcomingPayment>()
        val horizonMillis = currentEpochMillis + (horizonDays * 24 * 60 * 60 * 1000L)

        // Active recurring series
        for (series in recurringSeries.filter { it.status == RecurringStatus.ACTIVE }) {
            val dueDate = series.nextExpectedDateEpochMillis
            val diffDays = ((dueDate - currentEpochMillis) / (24 * 60 * 60 * 1000L)).toInt()
            val isOverdue = dueDate < currentEpochMillis

            if (dueDate <= horizonMillis || isOverdue) {
                upcoming.add(
                    UpcomingPayment(
                        id = "up_rec_" + series.id,
                        name = series.name,
                        amount = series.expectedAmount,
                        dueDateEpochMillis = dueDate,
                        daysRemaining = diffDays,
                        type = UpcomingPaymentType.RECURRING_BILL,
                        categoryId = series.categoryId,
                        accountId = series.accountId,
                        isOverdue = isOverdue,
                    ),
                )
            }
        }

        // Active subscriptions
        for (sub in subscriptions.filter { it.status == SubscriptionStatus.ACTIVE }) {
            val dueDate = sub.nextRenewalDateEpochMillis
            val diffDays = ((dueDate - currentEpochMillis) / (24 * 60 * 60 * 1000L)).toInt()
            val isOverdue = dueDate < currentEpochMillis

            if (dueDate <= horizonMillis || isOverdue) {
                // Deduplicate if already present from recurring series
                if (upcoming.none { it.name.equals(sub.name, ignoreCase = true) }) {
                    upcoming.add(
                        UpcomingPayment(
                            id = "up_sub_" + sub.id,
                            name = sub.name,
                            amount = sub.amount,
                            dueDateEpochMillis = dueDate,
                            daysRemaining = diffDays,
                            type = UpcomingPaymentType.SUBSCRIPTION,
                            categoryId = sub.categoryId,
                            accountId = sub.accountId,
                            isOverdue = isOverdue,
                        ),
                    )
                }
            }
        }

        return upcoming.sortedBy { it.dueDateEpochMillis }
    }

    fun generateInsights(
        transactions: List<Transaction>,
        accounts: List<Account>,
        budgets: List<Budget>,
        categories: List<Category>,
        recurringSeries: List<RecurringSeries> = emptyList(),
        subscriptions: List<Subscription> = emptyList(),
        dismissedInsightIds: Set<String> = emptySet(),
        currentEpochMillis: Long = System.currentTimeMillis(),
    ): List<FinancialInsight> {
        val insights = mutableListOf<FinancialInsight>()

        // 1. Unusual Spend Anomaly Signals
        val unusualInsights =
            UnusualSpendDetector.detectUnusualSpend(
                transactions = transactions,
                categories = categories,
            )
        insights.addAll(unusualInsights)

        // 2. Detected Recurring & Subscription Candidates
        val recurringCandidates = RecurringDetector.detectRecurringCandidates(transactions, recurringSeries)
        for (candidate in recurringCandidates.take(3)) {
            val formattedAmt = MoneyFormatter.format(candidate.expectedAmount)
            insights.add(
                FinancialInsight(
                    id = "insight_rec_cand_" + candidate.name.lowercase().replace(" ", "_"),
                    type = InsightType.RECURRING_CANDIDATE,
                    title = "Recurring expense detected: ${candidate.name}",
                    message =
                        "We noticed ${candidate.occurrenceCount} regular payments of ~$formattedAmt every " +
                            "${candidate.intervalDays} days.",
                    explanation =
                        "Detected interval cadence of ${candidate.cadence.name.lowercase()} with high amount stability " +
                            "(${(candidate.confidenceScore * 100).toInt()}% confidence).",
                    basis =
                        InsightBasis(
                            metricName = "Cadence Interval Regularity",
                            formulaDescription =
                                "Interval median: ${candidate.intervalDays} days, Occurrences: " +
                                    "${candidate.occurrenceCount}, Confidence: ${String.format(
                                        Locale.US,
                                        "%.2f",
                                        candidate.confidenceScore,
                                    )}",
                            sampleSize = candidate.occurrenceCount,
                            baselineValue = "$formattedAmt / ${candidate.intervalDays}d",
                            currentValue = candidate.name,
                            deviationMultiplier = 1.0,
                        ),
                    severity = InsightSeverity.INFO,
                    confidenceScore = candidate.confidenceScore,
                    targetEntityId = candidate.id,
                    actionLabel = "Confirm Recurring",
                ),
            )
        }

        // 3. Budget Pacing Risk
        val pacings = computeBudgetPacings(budgets, transactions, currentEpochMillis)
        for (pacing in pacings) {
            if (pacing.isPacingAheadOfTarget && pacing.percentBudgetUsed > 70.0 && pacing.projectedOverspendDayOfMonth != null) {
                val formattedLimit = MoneyFormatter.format(pacing.budgetLimit)
                val formattedBurn = MoneyFormatter.format(pacing.burnRatePerDay)
                insights.add(
                    FinancialInsight(
                        id = "insight_budget_pacing_" + pacing.budgetId,
                        type = InsightType.BUDGET_PACING_RISK,
                        title = "Budget pacing alert: ${pacing.budgetName}",
                        message =
                            "At your current spend of $formattedBurn/day, you will exceed your $formattedLimit budget " +
                                "around day ${pacing.projectedOverspendDayOfMonth} of the month.",
                        explanation = "You have used ${String.format(
                            Locale.US,
                            "%.0f",
                            pacing.percentBudgetUsed,
                        )}% of your budget while only ${String.format(
                            Locale.US,
                            "%.0f",
                            pacing.percentDaysElapsed,
                        )}% of the month has passed.",
                        basis =
                            InsightBasis(
                                metricName = "Budget Burn Rate Projection",
                                formulaDescription =
                                    "Burn Rate: $formattedBurn/day * ${pacing.periodDaysTotal} days = " +
                                        "${MoneyFormatter.format(pacing.projectedMonthEndSpend)} projected spend vs $formattedLimit limit.",
                                sampleSize = pacing.periodDaysElapsed,
                                baselineValue = formattedLimit,
                                currentValue = MoneyFormatter.format(pacing.spentAmount),
                                deviationMultiplier =
                                    pacing.projectedMonthEndSpend.minorUnits.toDouble() / pacing.budgetLimit.minorUnits.toDouble(),
                            ),
                        severity = InsightSeverity.WARNING,
                        confidenceScore = 0.90,
                        targetEntityId = pacing.budgetId,
                        actionLabel = "View Budget",
                    ),
                )
            }
        }

        // 4. Month-over-month trend changes
        val trends = computeMonthlyTrends(transactions, monthsBack = 2, nowEpochMillis = currentEpochMillis)
        if (trends.size >= 2) {
            val curr = trends[1]
            val prev = trends[0]

            if (prev.totalExpense.minorUnits > 0) {
                val expenseChange =
                    ((curr.totalExpense.minorUnits - prev.totalExpense.minorUnits).toDouble() / prev.totalExpense.minorUnits.toDouble()) *
                        100.0
                if (expenseChange <= -15.0 && curr.totalExpense.minorUnits > 0) {
                    insights.add(
                        FinancialInsight(
                            id = "insight_spend_reduction_" + curr.yearMonthKey,
                            type = InsightType.MONTHLY_COMPARISON,
                            title = "Spending decreased by ${String.format(Locale.US, "%.0f", abs(expenseChange))}%",
                            message = "Great progress! Your spending this month (${MoneyFormatter.format(
                                curr.totalExpense,
                            )}) is down compared to last month (${MoneyFormatter.format(prev.totalExpense)}).",
                            explanation = "Month-over-month spending dropped by ${MoneyFormatter.format(
                                prev.totalExpense - curr.totalExpense,
                            )}.",
                            basis =
                                InsightBasis(
                                    metricName = "Month-over-Month Expense Comparison",
                                    formulaDescription = "Current: ${MoneyFormatter.format(
                                        curr.totalExpense,
                                    )}, Previous: ${MoneyFormatter.format(
                                        prev.totalExpense,
                                    )}, Delta: ${String.format(Locale.US, "%.1f", expenseChange)}%",
                                    sampleSize = curr.transactionCount + prev.transactionCount,
                                    baselineValue = MoneyFormatter.format(prev.totalExpense),
                                    currentValue = MoneyFormatter.format(curr.totalExpense),
                                    deviationMultiplier = expenseChange / 100.0,
                                ),
                            severity = InsightSeverity.POSITIVE,
                            confidenceScore = 0.95,
                        ),
                    )
                }
            }
        }

        return insights
            .filter { !dismissedInsightIds.contains(it.id) }
            .sortedWith(compareByDescending<FinancialInsight> { it.severity.ordinal }.thenByDescending { it.confidenceScore })
    }

    private fun getReversedTransactionIds(transactions: List<Transaction>): Set<String> {
        val reversed = mutableSetOf<String>()
        for (tx in transactions) {
            for (link in tx.links) {
                if (link.linkType == TransactionLinkType.REVERSAL_OF) {
                    reversed.add(link.targetTransactionId)
                }
            }
        }
        return reversed
    }
}
