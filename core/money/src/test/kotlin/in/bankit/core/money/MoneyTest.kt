package `in`.bankit.core.money

import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyTest {
    @Test
    fun `adds matching currency minor units exactly`() {
        val result = Money(10_050, CurrencyCode.INR) + Money(950, CurrencyCode.INR)

        assertEquals(Money(11_000, CurrencyCode.INR), result)
    }

    @Test
    fun `rejects arithmetic across currencies`() {
        val usd = CurrencyCode.of("USD")

        assertThrows(IllegalArgumentException::class.java) {
            Money(100, CurrencyCode.INR) + Money(100, usd)
        }
    }

    @Test
    fun `throws instead of overflowing`() {
        assertThrows(ArithmeticException::class.java) {
            Money(Long.MAX_VALUE, CurrencyCode.INR) + Money(1, CurrencyCode.INR)
        }
    }

    @Test
    fun `parses decimal into minor units without floating point`() {
        assertEquals(
            Money(12_345, CurrencyCode.INR),
            MoneyParser.parseMajorUnits("123.45", CurrencyCode.INR),
        )
    }

    @Test
    fun `rejects excess decimal precision`() {
        assertThrows(ArithmeticException::class.java) {
            MoneyParser.parseMajorUnits("1.001", CurrencyCode.INR)
        }
    }
}
