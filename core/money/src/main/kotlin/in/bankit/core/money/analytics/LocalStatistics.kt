package `in`.bankit.core.money.analytics

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

object LocalStatistics {
    fun medianLong(values: List<Long>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val size = sorted.size
        return if (size % 2 == 0) {
            (sorted[size / 2 - 1] + sorted[size / 2]) / 2.0
        } else {
            sorted[size / 2].toDouble()
        }
    }

    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val size = sorted.size
        return if (size % 2 == 0) {
            (sorted[size / 2 - 1] + sorted[size / 2]) / 2.0
        } else {
            sorted[size / 2]
        }
    }

    /**
     * Median Absolute Deviation: median(|x_i - median(X)|)
     */
    fun madLong(
        values: List<Long>,
        precomputedMedian: Double = medianLong(values),
    ): Double {
        if (values.size <= 1) return 0.0
        val absoluteDeviations = values.map { abs(it - precomputedMedian) }
        return median(absoluteDeviations)
    }

    fun mad(
        values: List<Double>,
        precomputedMedian: Double = median(values),
    ): Double {
        if (values.size <= 1) return 0.0
        val absoluteDeviations = values.map { abs(it - precomputedMedian) }
        return median(absoluteDeviations)
    }

    /**
     * Computes the robust z-score: 0.6745 * (x - median) / MAD
     * Constant 0.6745 is the 75th percentile of the standard normal distribution.
     * Returns 0.0 if MAD is zero.
     */
    fun robustZScore(
        value: Double,
        median: Double,
        mad: Double,
    ): Double {
        if (mad <= 0.0001) return 0.0
        return 0.6745 * (value - median) / mad
    }

    fun meanLong(values: List<Long>): Double {
        if (values.isEmpty()) return 0.0
        return values.sum().toDouble() / values.size
    }

    fun mean(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        return values.sum() / values.size
    }

    fun standardDeviation(
        values: List<Double>,
        mean: Double = mean(values),
    ): Double {
        if (values.size <= 1) return 0.0
        val sumSquaredDiffs = values.sumOf { (it - mean).pow(2) }
        return sqrt(sumSquaredDiffs / (values.size - 1))
    }

    fun standardDeviationLong(
        values: List<Long>,
        mean: Double = meanLong(values),
    ): Double {
        if (values.size <= 1) return 0.0
        val sumSquaredDiffs = values.sumOf { (it - mean).pow(2) }
        return sqrt(sumSquaredDiffs / (values.size - 1))
    }
}
