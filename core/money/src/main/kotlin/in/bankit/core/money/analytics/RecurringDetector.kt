package `in`.bankit.core.money.analytics

import `in`.bankit.core.model.Cadence
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.RecurringStatus
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.model.SubscriptionStatus
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionLinkType
import `in`.bankit.core.model.TransactionType
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object RecurringDetector {
    private val SUBSCRIPTION_KEYWORDS =
        listOf(
            "netflix",
            "spotify",
            "prime",
            "amazon prime",
            "youtube",
            "hotstar",
            "disney",
            "apple",
            "icloud",
            "google",
            "gym",
            "cult",
            "fitness",
            "broadband",
            "wifi",
            "airtel",
            "jio",
            "vi",
            "vodafone",
            "tata play",
            "electricity",
            "bescom",
            "gas",
            "newspaper",
            "magazine",
            "chatgpt",
            "openai",
            "github",
            "figma",
            "notion",
            "adobe",
            "playstation",
            "xbox",
            "game pass",
            "swiggy one",
            "zomato gold",
            "times prime",
        )

    fun detectRecurringCandidates(
        transactions: List<Transaction>,
        existingSeries: List<RecurringSeries> = emptyList(),
    ): List<RecurringSeries> {
        val nonReversed = filterEligibleTransactions(transactions)
        val grouped = groupTransactionsByEntity(nonReversed)
        val candidates = mutableListOf<RecurringSeries>()

        for ((groupKey, groupTxs) in grouped) {
            if (groupTxs.size < 2) continue

            val sorted = groupTxs.sortedBy { it.timestampEpochMillis }
            val intervals = computeDayIntervals(sorted)
            if (intervals.isEmpty()) continue

            val medianInterval = LocalStatistics.median(intervals.map { it.toDouble() })
            val cadence = matchCadence(medianInterval) ?: continue

            val amountsMinor = sorted.map { it.amount.minorUnits }
            val medianAmountMinor = LocalStatistics.medianLong(amountsMinor).roundToLong()
            val amountVariance = computeMaxAmountVariance(amountsMinor, medianAmountMinor)

            // If amounts vary by more than 30%, it is unlikely a recurring fixed cadence
            if (amountVariance > 0.30) continue

            val intervalStdDev = LocalStatistics.standardDeviation(intervals.map { it.toDouble() })
            val confidence =
                calculateConfidence(
                    sampleCount = sorted.size,
                    intervalStdDev = intervalStdDev,
                    amountVariance = amountVariance,
                )

            if (confidence < 0.50) continue

            val lastTx = sorted.last()
            val cadenceDays = cadenceToDays(cadence, medianInterval.toInt())
            val nextDate = lastTx.timestampEpochMillis + (cadenceDays * 86400000L)

            val existing = existingSeries.find { it.name.equals(groupKey, ignoreCase = true) || it.merchantId == lastTx.merchantId }
            if (existing != null && (existing.status == RecurringStatus.ACTIVE || existing.status == RecurringStatus.DISMISSED)) {
                continue // Already managed or dismissed
            }

            val series =
                RecurringSeries(
                    id = existing?.id ?: ("rec_" + UUID.randomUUID().toString().take(8)),
                    name = cleanDisplayName(groupKey),
                    cadence = cadence,
                    expectedAmount = Money(medianAmountMinor, lastTx.amount.currency),
                    toleranceDays = if (intervalStdDev > 2) 4 else 2,
                    toleranceMinor = (medianAmountMinor * amountVariance).roundToLong(),
                    nextExpectedDateEpochMillis = nextDate,
                    lastOccurredEpochMillis = lastTx.timestampEpochMillis,
                    categoryId = lastTx.categoryId,
                    merchantId = lastTx.merchantId,
                    accountId = lastTx.legs.firstOrNull()?.accountId,
                    status = RecurringStatus.CANDIDATE,
                    confidenceScore = confidence,
                    intervalDays = cadenceDays,
                    occurrenceCount = sorted.size,
                )
            candidates.add(series)
        }

        return candidates.sortedByDescending { it.confidenceScore }
    }

    fun detectSubscriptionCandidates(
        transactions: List<Transaction>,
        existingSubscriptions: List<Subscription> = emptyList(),
    ): List<Subscription> {
        val recurringCandidates = detectRecurringCandidates(transactions)
        val subscriptions = mutableListOf<Subscription>()

        for (candidate in recurringCandidates) {
            val isKnownSubKeyword = SUBSCRIPTION_KEYWORDS.any { candidate.name.contains(it, ignoreCase = true) }
            val isMonthlyOrAnnual =
                candidate.cadence == Cadence.MONTHLY || candidate.cadence == Cadence.YEARLY || candidate.cadence == Cadence.QUARTERLY

            if (isKnownSubKeyword || isMonthlyOrAnnual) {
                val cycle =
                    when (candidate.cadence) {
                        Cadence.WEEKLY, Cadence.BIWEEKLY -> SubscriptionBillingCycle.WEEKLY
                        Cadence.MONTHLY -> SubscriptionBillingCycle.MONTHLY
                        Cadence.QUARTERLY -> SubscriptionBillingCycle.QUARTERLY
                        Cadence.YEARLY -> SubscriptionBillingCycle.YEARLY
                        else -> SubscriptionBillingCycle.MONTHLY
                    }

                val existing = existingSubscriptions.find { it.name.equals(candidate.name, ignoreCase = true) }
                if (existing != null && (existing.status == SubscriptionStatus.ACTIVE || existing.status == SubscriptionStatus.CANCELLED)) {
                    continue
                }

                subscriptions.add(
                    Subscription(
                        id = existing?.id ?: ("sub_" + UUID.randomUUID().toString().take(8)),
                        name = candidate.name,
                        merchantId = candidate.merchantId,
                        accountId = candidate.accountId,
                        categoryId = candidate.categoryId,
                        billingCycle = cycle,
                        amount = candidate.expectedAmount,
                        nextRenewalDateEpochMillis = candidate.nextExpectedDateEpochMillis,
                        status = SubscriptionStatus.CANDIDATE,
                        confidenceScore = candidate.confidenceScore,
                        reminderDaysBefore = 2,
                    ),
                )
            }
        }

        return subscriptions
    }

    private fun filterEligibleTransactions(transactions: List<Transaction>): List<Transaction> {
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

    private fun groupTransactionsByEntity(transactions: List<Transaction>): Map<String, List<Transaction>> {
        val groups = mutableMapOf<String, MutableList<Transaction>>()

        for (tx in transactions) {
            val key = normalizeEntityKey(tx)
            if (key.isNotBlank()) {
                groups.getOrPut(key) { mutableListOf() }.add(tx)
            }
        }

        return groups
    }

    private fun normalizeEntityKey(tx: Transaction): String {
        val base = tx.description.trim().lowercase()
        // Strip common noise prefixes / suffixes e.g. "UPI-", "POS ", "AUTOPAY ", "DEBIT ", digits
        var cleaned =
            base
                .replace(Regex("^(upi|pos|ach|e-mandate|autopay|standing instruction|neft|rtgs|imps)[-_/ ]*"), "")
                .replace(Regex("[0-9]{5,}"), "") // strip account / ref numbers
                .replace(Regex("@.*"), "") // strip upi handles
                .trim()

        val merch = tx.merchantId
        if (cleaned.length < 3 && merch != null) {
            cleaned = merch.lowercase()
        }

        return cleaned.ifBlank { tx.description.trim().take(20) }
    }

    private fun cleanDisplayName(rawKey: String): String =
        rawKey
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

    private fun computeDayIntervals(sortedTxs: List<Transaction>): List<Int> {
        val intervals = mutableListOf<Int>()
        for (i in 0 until sortedTxs.size - 1) {
            val diffMillis = sortedTxs[i + 1].timestampEpochMillis - sortedTxs[i].timestampEpochMillis
            val days = (diffMillis / (24 * 60 * 60 * 1000L)).toInt()
            if (days > 0) {
                intervals.add(days)
            }
        }
        return intervals
    }

    private fun matchCadence(medianIntervalDays: Double): Cadence? =
        when {
            medianIntervalDays in 5.0..9.0 -> Cadence.WEEKLY
            medianIntervalDays in 12.0..16.0 -> Cadence.BIWEEKLY
            medianIntervalDays in 26.0..35.0 -> Cadence.MONTHLY
            medianIntervalDays in 80.0..105.0 -> Cadence.QUARTERLY
            medianIntervalDays in 345.0..385.0 -> Cadence.YEARLY
            else -> null
        }

    private fun cadenceToDays(
        cadence: Cadence,
        fallbackDays: Int,
    ): Int =
        when (cadence) {
            Cadence.DAILY -> 1
            Cadence.WEEKLY -> 7
            Cadence.BIWEEKLY -> 14
            Cadence.MONTHLY -> 30
            Cadence.QUARTERLY -> 90
            Cadence.YEARLY -> 365
            Cadence.CUSTOM -> fallbackDays
        }

    private fun computeMaxAmountVariance(
        amounts: List<Long>,
        median: Long,
    ): Double {
        if (median == 0L) return 0.0
        val maxDiff = amounts.maxOf { abs(it - median) }
        return maxDiff.toDouble() / median.toDouble()
    }

    private fun calculateConfidence(
        sampleCount: Int,
        intervalStdDev: Double,
        amountVariance: Double,
    ): Double {
        val sampleScore =
            when {
                sampleCount >= 4 -> 0.95
                sampleCount == 3 -> 0.80
                else -> 0.65
            }

        val intervalScore =
            when {
                intervalStdDev <= 2.0 -> 1.0
                intervalStdDev <= 4.0 -> 0.88
                intervalStdDev <= 7.0 -> 0.72
                else -> 0.50
            }

        val amountScore =
            when {
                amountVariance <= 0.02 -> 1.0
                amountVariance <= 0.10 -> 0.90
                amountVariance <= 0.20 -> 0.75
                else -> 0.55
            }

        val total = sampleScore * 0.40 + intervalScore * 0.35 + amountScore * 0.25
        return min(0.99, max(0.10, total))
    }
}
