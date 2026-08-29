package `in`.bankit.core.money.ingestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankitCsvParserTest {
    @Test
    fun parseStandardCommaCsv() {
        val csv =
            """
            Date,Narration,Amount
            25/08/2026,Swiggy Order,450.00
            26/08/2026,Salary,75000.00
            """.trimIndent()

        val rows = BankitCsvParser.parse(csv)
        assertEquals(3, rows.size)
        assertEquals(listOf("Date", "Narration", "Amount"), rows[0])
        assertEquals(listOf("25/08/2026", "Swiggy Order", "450.00"), rows[1])
        assertEquals(listOf("26/08/2026", "Salary", "75000.00"), rows[2])
    }

    @Test
    fun parseQuotedFieldsWithCommas() {
        val csv =
            """
            Date,Description,Amount
            "25/08/2026","Swiggy, Bangalore IN","450.00"
            "26/08/2026","Acme, Inc.","75,000.00"
            """.trimIndent()

        val rows = BankitCsvParser.parse(csv)
        assertEquals(3, rows.size)
        assertEquals("Swiggy, Bangalore IN", rows[1][1])
        assertEquals("Acme, Inc.", rows[2][1])
    }

    @Test
    fun parseSemicolonAndTabDelimited() {
        val semicolonCsv = "Date;Narration;Amount\n25/08/2026;Swiggy;450"
        val tabCsv = "Date\tNarration\tAmount\n25/08/2026\tSwiggy\t450"

        val semiRows = BankitCsvParser.parse(semicolonCsv)
        assertEquals(2, semiRows.size)
        assertEquals(3, semiRows[0].size)

        val tabRows = BankitCsvParser.parse(tabCsv)
        assertEquals(2, tabRows.size)
        assertEquals(3, tabRows[0].size)
    }

    @Test
    fun sanitizesCsvFormulaInjection() {
        val malicious = "=cmd|' /C calc'!A0"
        val sanitized = BankitCsvParser.sanitizeField(malicious)
        assertTrue(sanitized.startsWith("'="))
        assertFalse(sanitized.startsWith("=cmd"))

        val plusMalicious = "+12345"
        val sanitizedPlus = BankitCsvParser.sanitizeField(plusMalicious)
        assertTrue(sanitizedPlus.startsWith("'+"))
    }
}
