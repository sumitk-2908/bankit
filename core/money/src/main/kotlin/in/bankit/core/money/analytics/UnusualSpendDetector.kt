package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.Category
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.InsightBasis
import `in`.bankit.core.model.InsightSeverity
import `in`.bankit.core.model.InsightType
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.MoneyFormatter
import java.util.Locale

object UnusualSpendDetector {
    const val MIN_MERCHANT_SAMPLE_SIZE = 3
    const val MIN_CATEGORY_SAMPLE_SIZE = 5

    fun detectUnusualSpend(
        transactions: List<Transaction>,
        categories: List<Category> = emptyList(),
        recentPeriodStartEpochMillis: Long = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000),
    ): List<FinancialInsight> {
        val nonReversed = filterEligibleExpenses(transactions)
        val recentTransactions = nonReversed.filter { it.timestampEpochMillis >= recentPeriodStartEpochMillis }

        val insights = mutableListOf<FinancialInsight>()
        val categoriesById = categories.associateBy { it.id }

        // Group history by merchant and by category
        val txsByMerchant = mutableMapOf<String, MutableList<Transaction>>()
        val txsByCategory = mutableMapOf<String, MutableList<Transaction>>()

        for (tx in nonReversed) {
            val merchantKey =
                tx.merchantId ?: tx.description
                    .trim()
                    .lowercase()
                    .take(25)
            txsByMerchant.getOrPut(merchantKey) { mutableListOf() }.add(tx)

            tx.categoryId?.let { catId ->
                txsByCategory.getOrPut(catId) { mutableListOf() }.add(tx)
            }
        }

        for (recentTx in recentTransactions) {
            val merchantKey =
                recentTx.merchantId ?: recentTx.description
                    .trim()
                    .lowercase()
                    .take(25)
            val merchantHistory = txsByMerchant[merchantKey]?.filter { it.id != recentTx.id } ?: emptyList()

            var flagged = false

            // Check Merchant-level anomaly
            if (merchantHistory.size >= MIN_MERCHANT_SAMPLE_SIZE) {
                val pastAmounts = merchantHistory.map { it.amount.minorUnits }
                val median = LocalStatistics.medianLong(pastAmounts)
                val mad = LocalStatistics.madLong(pastAmounts, median)
                val currentAmount = recentTx.amount.minorUnits.toDouble()

                val zScore = LocalStatistics.robustZScore(currentAmount, median, mad)
                val multiplier = if (median > 0) currentAmount / median else 1.0

                // Flag if zScore >= 2.5 or (multiplier >= 2.0 and absolute diff >= 500 INR / 50,000 minor)
                val absDiff = currentAmount - median
                if ((zScore >= 2.5 || multiplier >= 2.0) && absDiff >= 50000.0) {
                    val formattedCurrent = MoneyFormatter.format(recentTx.amount)
                    val formattedMedian = MoneyFormatter.format(recentTx.amount.copy(minorUnits = median.toLong()))
                    val merchantName = recentTx.merchantId ?: recentTx.description

                    insights.add(
                        FinancialInsight(
                            id = "insight_unusual_merch_" + recentTx.id,
                            type = InsightType.UNUSUAL_SPEND,
                            title = "Unusual spend: $merchantName",
                            message = "$formattedCurrent is ${String.format(
                                Locale.US,
                                "%.1f",
                                multiplier,
                            )}x higher than your typical $formattedMedian at $merchantName.",
                            explanation =
                                "This transaction is significantly above your historical median " +
                                    "($formattedMedian across ${merchantHistory.size} transactions).",
                            basis =
                                InsightBasis(
                                    metricName = "Median Absolute Deviation (MAD)",
                                    formulaDescription = "Robust Z-score: ${String.format(
                                        Locale.US,
                                        "%.2f",
                                        zScore,
                                    )} (threshold: 2.5), Historical Median: $formattedMedian, MAD: ${String.format(
                                        Locale.US,
                                        "%.0f",
                                        mad,
                                    )}.",
                                    sampleSize = merchantHistory.size,
                                    baselineValue = formattedMedian,
                                    currentValue = formattedCurrent,
                                    deviationMultiplier = multiplier,
                                    contributingTransactionIds = listOf(recentTx.id) + merchantHistory.take(5).map { it.id },
                                ),
                            severity = if (multiplier >= 3.0) InsightSeverity.WARNING else InsightSeverity.INFO,
                            confidenceScore = if (zScore >= 3.0) 0.95 else 0.80,
                            targetEntityId = recentTx.id,
                            actionLabel = "View Transaction",
                        ),
                    )
                    flagged = true
                }
            }

            // If not flagged at merchant level, check Category-level anomaly
            if (!flagged && recentTx.categoryId != null) {
                val catId = recentTx.categoryId
                val categoryHistory = txsByCategory[catId]?.filter { it.id != recentTx.id } ?: emptyList()

                if (categoryHistory.size >= MIN_CATEGORY_SAMPLE_SIZE) {
                    val pastAmounts = categoryHistory.map { it.amount.minorUnits }
                    val median = LocalStatistics.medianLong(pastAmounts)
                    val mad = LocalStatistics.madLong(pastAmounts, median)
                    val currentAmount = recentTx.amount.minorUnits.toDouble()

                    val zScore = LocalStatistics.robustZScore(currentAmount, median, mad)
                    val multiplier = if (median > 0) currentAmount / median else 1.0
                    val absDiff = currentAmount - median

                    if ((zScore >= 2.8 || multiplier >= 2.5) && absDiff >= 100000.0) {
                        val catName = categoriesById[catId]?.name ?: "Category"
                        val formattedCurrent = MoneyFormatter.format(recentTx.amount)
                        val formattedMedian = MoneyFormatter.format(recentTx.amount.copy(minorUnits = median.toLong()))

                        insights.add(
                            FinancialInsight(
                                id = "insight_unusual_cat_" + recentTx.id,
                                type = InsightType.UNUSUAL_SPEND,
                                title = "High $catName expense",
                                message = "$formattedCurrent on '${recentTx.description}' is ${String.format(
                                    Locale.US,
                                    "%.1f",
                                    multiplier,
                                )}x higher than typical $catName expenses.",
                                explanation =
                                    "Your typical expense in $catName is $formattedMedian " +
                                        "based on ${categoryHistory.size} past transactions.",
                                basis =
                                    InsightBasis(
                                        metricName = "Category Robust Z-Score",
                                        formulaDescription = "Robust Z-score: ${String.format(
                                            Locale.US,
                                            "%.2f",
                                            zScore,
                                        )}, Category Median: $formattedMedian, MAD: ${String.format(Locale.US, "%.0f", mad)}.",
                                        sampleSize = categoryHistory.size,
                                        baselineValue = formattedMedian,
                                        currentValue = formattedCurrent,
                                        deviationMultiplier = multiplier,
                                        contributingTransactionIds = listOf(recentTx.id) + categoryHistory.take(5).map { it.id },
                                    ),
                                severity = if (multiplier >= 3.0) InsightSeverity.WARNING else InsightSeverity.INFO,
                                confidenceScore = if (zScore >= 3.0) 0.90 else 0.75,
                                targetEntityId = recentTx.id,
                                actionLabel = "View Transaction",
                            ),
                        )
                    }
                }
            }
        }

        return insights.sortedByDescending { it.confidenceScore }
    }

    private fun filterEligibleExpenses(transactions: List<Transaction>): List<Transaction> {
        val reversedIds = mutableSetOf<String>()
        for (tx in transactions) {
            for (link in tx.links) {
                if (link.linkType == TransactionLinkType.REVERSAL_OF) {
                    reversedIds.add(link.targetTransactionId)
                }
            }
        }

        return transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                !reversedIds.contains(tx.id) &&
                tx.links.none { it.linkType == TransactionLinkType.REFUND_OF }
        }
    }
}
