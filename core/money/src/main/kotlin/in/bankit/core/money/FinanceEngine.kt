package `in`.bankit.core.money

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.BalanceSnapshot
import `in`.bankit.core.model.Budget
import `in`.bankit.core.model.BudgetProgress
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.FinanceSummary
import `in`.bankit.core.model.Goal
import `in`.bankit.core.model.GoalProgress
import `in`.bankit.core.model.LegDirection
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.ReconciliationSummary
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionType
import kotlin.math.max

object FinanceEngine {
    fun validateSplitIntegrity(transaction: Transaction): Boolean {
        if (transaction.splits.isEmpty()) return true
        var sum = Money.zero(transaction.amount.currency)
        for (split in transaction.splits) {
            if (split.amount.currency != transaction.amount.currency) return false
            sum += split.amount
        }
        return sum == transaction.amount
    }

    fun computeSummary(
        accounts: List<Account>,
        transactions: List<Transaction>,
        periodStartEpochMillis: Long,
        periodEndEpochMillis: Long,
        currency: CurrencyCode = CurrencyCode.INR,
    ): FinanceSummary {
        var totalAssets = Money.zero(currency)
        var totalLiabilities = Money.zero(currency)

        for (account in accounts) {
            if (account.isArchived) continue
            if (account.currency != currency) continue

            when (account.category) {
                AccountCategory.ASSET -> totalAssets += account.currentBalance
                AccountCategory.LIABILITY -> totalLiabilities += account.currentBalance
            }
        }

        var monthlySpending = Money.zero(currency)
        var monthlyIncome = Money.zero(currency)

        // Identify reversed transaction IDs
        val reversedTxIds = mutableSetOf<String>()
        for (tx in transactions) {
            for (link in tx.links) {
                if (link.linkType == TransactionLinkType.REVERSAL_OF) {
                    reversedTxIds.add(link.targetTransactionId)
                }
            }
        }

        for (tx in transactions) {
            if (tx.amount.currency != currency) continue
            if (tx.timestampEpochMillis < periodStartEpochMillis || tx.timestampEpochMillis > periodEndEpochMillis) {
                continue
            }
            if (reversedTxIds.contains(tx.id)) {
                continue // Skip reversed transactions
            }

            // Check if this transaction is a refund of an earlier expense
            val isRefund =
                tx.links.any { it.linkType == TransactionLinkType.REFUND_OF }

            when (tx.type) {
                TransactionType.EXPENSE -> {
                    monthlySpending += tx.amount
                }
                TransactionType.INCOME -> {
                    if (isRefund) {
                        // Refunds net against spending in the reporting period
                        monthlySpending -= tx.amount
                        if (monthlySpending.minorUnits < 0) {
                            monthlySpending = Money.zero(currency)
                        }
                    } else {
                        monthlyIncome += tx.amount
                    }
                }
                TransactionType.TRANSFER,
                TransactionType.CARD_PAYMENT,
                TransactionType.CASH_WITHDRAWAL,
                -> Unit // Transfers do not count as spend or income
            }
        }

        val netWorth = totalAssets - totalLiabilities
        val netCashFlow = monthlyIncome - monthlySpending
        val savingsRate =
            if (monthlyIncome.minorUnits > 0) {
                val savedMinor = monthlyIncome.minorUnits - monthlySpending.minorUnits
                if (savedMinor > 0) (savedMinor.toDouble() / monthlyIncome.minorUnits.toDouble()) * 100.0 else 0.0
            } else {
                0.0
            }

        return FinanceSummary(
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            monthlySpending = monthlySpending,
            monthlyIncome = monthlyIncome,
            netCashFlow = netCashFlow,
            savingsRatePercentage = savingsRate,
        )
    }

    fun computeAccountBalance(
        account: Account,
        transactions: List<Transaction>,
        upToTimestampEpochMillis: Long = Long.MAX_VALUE,
    ): Money {
        var balance = account.openingBalance

        for (tx in transactions) {
            if (tx.timestampEpochMillis > upToTimestampEpochMillis) continue

            for (leg in tx.legs) {
                if (leg.accountId == account.id) {
                    balance =
                        when (account.category) {
                            AccountCategory.ASSET -> {
                                when (leg.direction) {
                                    LegDirection.DEBIT -> balance - leg.amount
                                    LegDirection.CREDIT -> balance + leg.amount
                                }
                            }
                            AccountCategory.LIABILITY -> {
                                when (leg.direction) {
                                    LegDirection.DEBIT -> balance + leg.amount
                                    LegDirection.CREDIT -> balance - leg.amount
                                }
                            }
                        }
                }
            }
        }

        return balance
    }

    fun computeCategorySpending(
        transactions: List<Transaction>,
        periodStartEpochMillis: Long,
        periodEndEpochMillis: Long,
        currency: CurrencyCode = CurrencyCode.INR,
    ): Map<String, Money> {
        val spendingByCategory = mutableMapOf<String, Money>()

        for (tx in transactions) {
            if (tx.amount.currency != currency) continue
            if (tx.timestampEpochMillis < periodStartEpochMillis || tx.timestampEpochMillis > periodEndEpochMillis) {
                continue
            }
            if (tx.type != TransactionType.EXPENSE) continue

            if (tx.splits.isNotEmpty()) {
                for (split in tx.splits) {
                    val catId = split.categoryId ?: "uncategorized"
                    val current = spendingByCategory.getOrDefault(catId, Money.zero(currency))
                    spendingByCategory[catId] = current + split.amount
                }
            } else {
                val catId = tx.categoryId ?: "uncategorized"
                val current = spendingByCategory.getOrDefault(catId, Money.zero(currency))
                spendingByCategory[catId] = current + tx.amount
            }
        }

        return spendingByCategory
    }

    fun computeBudgetProgress(
        budget: Budget,
        transactions: List<Transaction>,
        periodStartEpochMillis: Long,
        periodEndEpochMillis: Long,
    ): BudgetProgress {
        val currency = budget.amount.currency
        var totalSpent = Money.zero(currency)
        var contributingCount = 0

        for (tx in transactions) {
            if (tx.amount.currency != currency) continue
            if (tx.timestampEpochMillis < periodStartEpochMillis || tx.timestampEpochMillis > periodEndEpochMillis) {
                continue
            }
            if (tx.type != TransactionType.EXPENSE) continue

            if (budget.accountIds.isNotEmpty()) {
                val matchesAccount = tx.legs.any { it.accountId in budget.accountIds }
                if (!matchesAccount) continue
            }

            if (budget.categoryIds.isEmpty()) {
                // All expenses count
                totalSpent += tx.amount
                contributingCount++
            } else if (tx.splits.isNotEmpty()) {
                var matchedInSplits = false
                for (split in tx.splits) {
                    if (split.categoryId in budget.categoryIds) {
                        totalSpent += split.amount
                        matchedInSplits = true
                    }
                }
                if (matchedInSplits) contributingCount++
            } else {
                if (tx.categoryId in budget.categoryIds) {
                    totalSpent += tx.amount
                    contributingCount++
                }
            }
        }

        val remainingMinor = budget.amount.minorUnits - totalSpent.minorUnits
        val remaining = Money(max(0L, remainingMinor), currency)
        val percentUsed =
            if (budget.amount.minorUnits > 0) {
                (totalSpent.minorUnits.toDouble() / budget.amount.minorUnits.toDouble()) * 100.0
            } else {
                0.0
            }

        return BudgetProgress(
            budget = budget,
            spentAmount = totalSpent,
            remainingAmount = remaining,
            percentUsed = percentUsed,
            isOverBudget = totalSpent.minorUnits > budget.amount.minorUnits,
            contributingTransactionCount = contributingCount,
        )
    }

    fun computeGoalProgress(
        goal: Goal,
        accounts: List<Account>,
        transactions: List<Transaction>,
        currentEpochMillis: Long = System.currentTimeMillis(),
    ): GoalProgress {
        val currentAmount: Money =
            if (goal.linkedAccountId != null) {
                val acc = accounts.find { it.id == goal.linkedAccountId }
                if (acc != null) {
                    if (acc.currentBalance.minorUnits > 0) acc.currentBalance else Money.zero(goal.targetAmount.currency)
                } else {
                    goal.currentAmount
                }
            } else {
                goal.currentAmount
            }

        val remainingMinor = max(0L, goal.targetAmount.minorUnits - currentAmount.minorUnits)
        val remaining = Money(remainingMinor, goal.targetAmount.currency)
        val percent =
            if (goal.targetAmount.minorUnits > 0) {
                (currentAmount.minorUnits.toDouble() / goal.targetAmount.minorUnits.toDouble()) * 100.0
            } else {
                0.0
            }

        val targetDate = goal.targetDateEpochMillis
        val monthlyNeeded: Money? =
            if (targetDate != null && targetDate > currentEpochMillis && remainingMinor > 0) {
                val millisRemaining = targetDate - currentEpochMillis
                val monthsRemaining = max(1.0, millisRemaining.toDouble() / (30.44 * 24 * 60 * 60 * 1000))
                val monthlyMinor = (remainingMinor / monthsRemaining).toLong()
                Money(monthlyMinor, goal.targetAmount.currency)
            } else {
                null
            }

        return GoalProgress(
            goal = goal,
            progressPercentage = percent,
            remainingAmount = remaining,
            projectedMonthlyContributionNeeded = monthlyNeeded,
        )
    }

    fun computeReconciliation(
        account: Account,
        transactions: List<Transaction>,
        snapshot: BalanceSnapshot,
    ): ReconciliationSummary {
        val calculatedBalance = computeAccountBalance(account, transactions, snapshot.timestampEpochMillis)
        val discrepancy = calculatedBalance - snapshot.balance
        return ReconciliationSummary(
            accountId = account.id,
            calculatedLedgerBalance = calculatedBalance,
            snapshotBalance = snapshot.balance,
            discrepancy = discrepancy,
            isReconciled = discrepancy.minorUnits == 0L,
            snapshotTimestampEpochMillis = snapshot.timestampEpochMillis,
        )
    }
}
