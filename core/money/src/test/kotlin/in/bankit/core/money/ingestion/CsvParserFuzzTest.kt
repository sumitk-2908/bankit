package `in`.bankit.core.money.ingestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvParserFuzzTest {
    @Test
    fun parse_exceedingMaxSize_throwsIllegalArgumentException() {
        val oversizedContent = "A".repeat(5 * 1024 * 1024 + 10)
        assertThrows(IllegalArgumentException::class.java) {
            BankitCsvParser.parse(oversizedContent)
        }
    }

    @Test
    fun parse_formulaInjectionCharacters_areSanitizedWithSingleQuote() {
        val maliciousCsv =
            """
            Date,Description,Amount
            2026-08-01,=cmd|' /C calc'!A0,100
            2026-08-02,+SUM(1+1),200
            2026-08-03,-cmd.exe,300
            2026-08-04,@IMPORT('http://evil.com'),400
            2026-08-05,-150.50,500
            """.trimIndent()

        val parsed = BankitCsvParser.parse(maliciousCsv, sanitizeFormulas = true)
        assertEquals(6, parsed.size)

        // Header
        assertEquals(listOf("Date", "Description", "Amount"), parsed[0])

        // Row 1: =cmd -> '=cmd
        assertEquals("'=cmd|' /C calc'!A0", parsed[1][1])

        // Row 2: +SUM -> '+SUM
        assertEquals("'+SUM(1+1)", parsed[2][1])

        // Row 3: -cmd -> '-cmd
        assertEquals("'-cmd.exe", parsed[3][1])

        // Row 4: @IMPORT -> '@IMPORT
        assertEquals("'@IMPORT('http://evil.com')", parsed[4][1])

        // Row 5: Negative number is valid numeric and NOT escaped with '
        assertEquals("-150.50", parsed[5][1])
    }

    @Test
    fun parse_malformedUnicodeAndNullBytes_doesNotCrash() {
        val malformedCsv = "Date,Desc,Amount\n2026-01-01,\u0000NullByte\uD83D\uDE00,100\n2026-01-02,BrokenSurrogate\uD800,200\n"
        val parsed = BankitCsvParser.parse(malformedCsv)
        assertEquals(3, parsed.size)
        assertTrue(parsed[1][1].contains("NullByte"))
    }

    @Test
    fun parse_unbalancedQuotesAndSpecialCharacters_recoversGracefully() {
        val jaggedCsv =
            """
            "Date","Merchant","Amount"
            "2026-08-01","Unclosed Quote,100
            "2026-08-02","Normal",200
            """.trimIndent()

        val parsed = BankitCsvParser.parse(jaggedCsv)
        assertNotNull(parsed)
        assertTrue(parsed.isNotEmpty())
    }

    @Test
    fun parse_enforcesMaxRowsLimit() {
        val builder = StringBuilder()
        builder.append("Header1,Header2,Header3\n")
        for (i in 1..6000) {
            builder.append("2026-08-01,Test Row $i,10.00\n")
        }

        val parsed = BankitCsvParser.parse(builder.toString())
        assertTrue(parsed.size <= BankitCsvParser.MAX_ROWS)
    }

    @Test
    fun parse_fuzzedDelimiters_detectsCorrectly() {
        val pipeCsv = "Date|Desc|Amount\n2026-08-01|Swiggy|150\n2026-08-02|Uber|300"
        val parsed = BankitCsvParser.parse(pipeCsv)
        assertEquals(3, parsed.size)
        assertEquals(listOf("Date", "Desc", "Amount"), parsed[0])
        assertEquals(listOf("2026-08-01", "Swiggy", "150"), parsed[1])
    }
}
