package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.DuplicateMatchResult
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.ImportCandidate
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.Transaction
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max

object TransactionFingerprinter {
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    fun computeFingerprint(
        accountId: String,
        timestampEpochMillis: Long,
        amountMinor: Long,
        currencyCode: String,
        type: String,
        referenceNumber: String?,
        description: String,
    ): String {
        val dayBucket = timestampEpochMillis / DAY_MILLIS
        val cleanRef = referenceNumber?.filter { it.isLetterOrDigit() }?.lowercase().orEmpty()
        val cleanDesc =
            description
                .lowercase()
                .replace(Regex("[^a-z0-9]"), " ")
                .trim()
                .split("\\s+".toRegex())
                .take(4)
                .joinToString(" ")

        val rawInput = "$accountId|$dayBucket|$amountMinor|$currencyCode|$type|$cleanRef|$cleanDesc"
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(rawInput.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

object DeduplicationEngine {
    private const val TWO_DAYS_MILLIS = 2 * 24 * 60 * 60 * 1000L

    fun evaluateRecord(
        parsed: ParsedRecord,
        targetAccountId: String,
        existingTransactions: List<Transaction>,
        existingFingerprints: Set<String> = emptySet(),
    ): ImportCandidate {
        val fingerprint =
            TransactionFingerprinter.computeFingerprint(
                accountId = targetAccountId,
                timestampEpochMillis = parsed.timestampEpochMillis,
                amountMinor = parsed.amount.minorUnits,
                currencyCode = parsed.amount.currency.value,
                type = parsed.type.name,
                referenceNumber = parsed.referenceNumber,
                description = parsed.description,
            )

        // 1. Check if fingerprint was already ingested in existing sessions
        if (existingFingerprints.contains(fingerprint)) {
            return ImportCandidate(
                parsedRecord = parsed,
                fingerprint = fingerprint,
                duplicateMatch =
                    DuplicateMatchResult(
                        status = DuplicateMatchStatus.STRONG_FINGERPRINT_MATCH,
                        score = 0.99,
                        reason = "Identical transaction fingerprint already exists in vault",
                    ),
                isSelected = false,
            )
        }

        // 2. Check existing transactions for exact or fingerprint match
        for (tx in existingTransactions) {
            val txFingerprint =
                TransactionFingerprinter.computeFingerprint(
                    accountId = targetAccountId,
                    timestampEpochMillis = tx.timestampEpochMillis,
                    amountMinor = tx.amount.minorUnits,
                    currencyCode = tx.amount.currency.value,
                    type = tx.type.name,
                    referenceNumber = null,
                    description = tx.description,
                )

            if (txFingerprint == fingerprint) {
                return ImportCandidate(
                    parsedRecord = parsed,
                    fingerprint = fingerprint,
                    duplicateMatch =
                        DuplicateMatchResult(
                            status = DuplicateMatchStatus.STRONG_FINGERPRINT_MATCH,
                            matchedTransactionId = tx.id,
                            score = 0.95,
                            reason = "Matches existing transaction '${tx.description}' (Same date & amount)",
                        ),
                    isSelected = false,
                )
            }

            // Check exact amount + exact description within 24 hours
            val timeDiff = abs(tx.timestampEpochMillis - parsed.timestampEpochMillis)
            if (tx.amount.minorUnits == parsed.amount.minorUnits &&
                timeDiff <= (24 * 60 * 60 * 1000L) &&
                tx.description.equals(parsed.description, ignoreCase = true)
            ) {
                return ImportCandidate(
                    parsedRecord = parsed,
                    fingerprint = fingerprint,
                    duplicateMatch =
                        DuplicateMatchResult(
                            status = DuplicateMatchStatus.EXACT_MATCH,
                            matchedTransactionId = tx.id,
                            score = 1.0,
                            reason = "Exact match on amount, description and date",
                        ),
                    isSelected = false,
                )
            }
        }

        // 3. Check fuzzy matching (same amount within 2 days, similar description)
        var bestFuzzyMatch: Transaction? = null
        var highestFuzzyScore = 0.0

        for (tx in existingTransactions) {
            val timeDiff = abs(tx.timestampEpochMillis - parsed.timestampEpochMillis)
            if (timeDiff <= TWO_DAYS_MILLIS && tx.amount.minorUnits == parsed.amount.minorUnits && tx.type == parsed.type) {
                val similarity = calculateStringSimilarity(tx.description, parsed.description)
                if (similarity > 0.60 && similarity > highestFuzzyScore) {
                    highestFuzzyScore = similarity
                    bestFuzzyMatch = tx
                }
            }
        }

        if (bestFuzzyMatch != null) {
            return ImportCandidate(
                parsedRecord = parsed,
                fingerprint = fingerprint,
                duplicateMatch =
                    DuplicateMatchResult(
                        status = DuplicateMatchStatus.FUZZY_CANDIDATE,
                        matchedTransactionId = bestFuzzyMatch.id,
                        score = highestFuzzyScore,
                        reason = "Possible match with '${bestFuzzyMatch.description}' (${(highestFuzzyScore * 100).toInt()}% similarity)",
                    ),
                isSelected = false,
            )
        }

        // 4. Unique
        return ImportCandidate(
            parsedRecord = parsed,
            fingerprint = fingerprint,
            duplicateMatch =
                DuplicateMatchResult(
                    status = DuplicateMatchStatus.UNIQUE,
                    score = 0.0,
                    reason = "New unique transaction",
                ),
            isSelected = true,
        )
    }

    /**
     * Normalized Levenshtein similarity score between 0.0 and 1.0.
     */
    fun calculateStringSimilarity(
        s1: String,
        s2: String,
    ): Double {
        val str1 = s1.lowercase().trim()
        val str2 = s2.lowercase().trim()
        if (str1 == str2) return 1.0
        if (str1.isEmpty() || str2.isEmpty()) return 0.0

        val distance = levenshteinDistance(str1, str2)
        val maxLen = max(str1.length, str2.length)
        return 1.0 - (distance.toDouble() / maxLen.toDouble())
    }

    private fun levenshteinDistance(
        s1: String,
        s2: String,
    ): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }

        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] =
                    minOf(
                        dp[i - 1][j] + 1, // deletion
                        dp[i][j - 1] + 1, // insertion
                        dp[i - 1][j - 1] + cost, // substitution
                    )
            }
        }

        return dp[s1.length][s2.length]
    }
}
