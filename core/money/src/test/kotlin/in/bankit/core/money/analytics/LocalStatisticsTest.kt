package `in`.bankit.core.money.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalStatisticsTest {

    @Test
    fun computesMedianAccurately() {
        val odd = listOf(10.0, 50.0, 20.0)
        assertEquals(20.0, LocalStatistics.median(odd), 0.001)

        val even = listOf(10.0, 20.0, 30.0, 40.0)
        assertEquals(25.0, LocalStatistics.median(even), 0.001)

        val single = listOf(99.0)
        assertEquals(99.0, LocalStatistics.median(single), 0.001)

        val empty = emptyList<Double>()
        assertEquals(0.0, LocalStatistics.median(empty), 0.001)
    }

    @Test
    fun computesMedianAbsoluteDeviation() {
        // Dataset: 1, 2, 3, 4, 5, 6, 7, 8, 9
        // Median = 5
        // Absolute deviations from 5: 4, 3, 2, 1, 0, 1, 2, 3, 4 -> Sorted: 0, 1, 1, 2, 2, 3, 3, 4, 4
        // Median of deviations = 2.0
        val data = listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0)
        val mad = LocalStatistics.mad(data)
        assertEquals(2.0, mad, 0.001)
    }

    @Test
    fun computesRobustZScore() {
        val median = 100.0
        val mad = 20.0
        val value = 160.0

        // robust z = 0.6745 * (160 - 100) / 20 = 0.6745 * 3 = 2.0235
        val z = LocalStatistics.robustZScore(value, median, mad)
        assertEquals(2.0235, z, 0.001)

        // Zero MAD returns 0.0 safely
        val zZeroMad = LocalStatistics.robustZScore(value, median, 0.0)
        assertEquals(0.0, zZeroMad, 0.001)
    }

    @Test
    fun computesMeanAndStandardDeviation() {
        val data = listOf(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0)
        val mean = LocalStatistics.mean(data)
        assertEquals(5.0, mean, 0.001)

        val stdDev = LocalStatistics.standardDeviation(data, mean)
        assertTrue(stdDev > 2.0 && stdDev < 2.2)
    }
}
