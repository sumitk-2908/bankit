package `in`.bankit.core.database

import org.junit.Assert.assertEquals
import org.junit.Test

class ExportSanitizationSecurityTest {

    @Test
    fun sanitizeCsvField_withFormulaPrefixes_escapesProperly() {
        assertEquals("'=1+1", FinanceRepository.sanitizeCsvField("=1+1"))
        assertEquals("'+2+2", FinanceRepository.sanitizeCsvField("+2+2"))
        assertEquals("'-calc.exe", FinanceRepository.sanitizeCsvField("-calc.exe"))
        assertEquals("'@SUM(A1:A10)", FinanceRepository.sanitizeCsvField("@SUM(A1:A10)"))
        assertEquals("'|evil_pipe", FinanceRepository.sanitizeCsvField("|evil_pipe"))
        assertEquals("'%0A_newline", FinanceRepository.sanitizeCsvField("%0A_newline"))
        assertEquals("'\ttab_cmd", FinanceRepository.sanitizeCsvField("\ttab_cmd"))
    }

    @Test
    fun sanitizeCsvField_withValidNegativeNumber_doesNotEscape() {
        assertEquals("-150.00", FinanceRepository.sanitizeCsvField("-150.00"))
        assertEquals("-50", FinanceRepository.sanitizeCsvField("-50"))
        assertEquals("\"-1,500.50\"", FinanceRepository.sanitizeCsvField("-1,500.50"))
    }

    @Test
    fun sanitizeCsvField_withCommasAndQuotes_quotesSafely() {
        assertEquals("\"Dinner, Drinks\"", FinanceRepository.sanitizeCsvField("Dinner, Drinks"))
        assertEquals("\"Swiggy \"\"Express\"\"\"", FinanceRepository.sanitizeCsvField("Swiggy \"Express\""))
    }
}
