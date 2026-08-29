package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.AccountType
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BankCsvAdaptersTest {
    private val testAccount =
        Account(
            id = "acc_hdfc_1",
            name = "HDFC Salary",
            type = AccountType.CHECKING,
            category = AccountCategory.ASSET,
            currency = CurrencyCode.INR,
            openingBalance = Money.zero(CurrencyCode.INR),
            currentBalance = Money.zero(CurrencyCode.INR),
        )

    @Test
    fun hdfcAdapterParsesDebitAndCredit() {
        val csv =
            """
            Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
            25/08/2026,UPI-SWIGGY-423456789012,423456789012,25/08/2026,450.00,,45200.00
            26/08/2026,SALARY CREDIT FROM ACME CORP,SAL987654,26/08/2026,,75000.00,120200.00
            """.trimIndent()

        val rows = BankitCsvParser.parse(csv)
        val adapter = HdfcBankCsvAdapter()
        val records = adapter.parse(rows, testAccount)

        assertEquals(2, records.size)

        // Expense check
        assertEquals("UPI-SWIGGY-423456789012", records[0].description)
        assertEquals(45000L, records[0].amount.minorUnits)
        assertEquals(TransactionType.EXPENSE, records[0].type)
        assertEquals("423456789012", records[0].referenceNumber)

        // Income check
        assertEquals("SALARY CREDIT FROM ACME CORP", records[1].description)
        assertEquals(7500000L, records[1].amount.minorUnits)
        assertEquals(TransactionType.INCOME, records[1].type)
        assertEquals("SAL987654", records[1].referenceNumber)
    }

    @Test
    fun sbiAdapterParsesCorrectly() {
        val csv =
            """
            Txn Date,Value Date,Description,Ref No./Cheque No.,Debit,Credit,Balance
            25-08-2026,25-08-2026,TRANSFER TO ZOMATO UPI,UPI456789012345,350.00,,32000.00
            26-08-2026,26-08-2026,DIVIDEND RECEIVED TCS,DIV123456,,1200.00,33200.00
            """.trimIndent()

        val rows = BankitCsvParser.parse(csv)
        val adapter = SbiBankCsvAdapter()
        val records = adapter.parse(rows, testAccount)

        assertEquals(2, records.size)
        assertEquals("TRANSFER TO ZOMATO UPI", records[0].description)
        assertEquals(35000L, records[0].amount.minorUnits)
        assertEquals(TransactionType.EXPENSE, records[0].type)

        assertEquals("DIVIDEND RECEIVED TCS", records[1].description)
        assertEquals(120000L, records[1].amount.minorUnits)
        assertEquals(TransactionType.INCOME, records[1].type)
    }

    @Test
    fun autoDetectsBankCsvFormat() {
        val hdfcHeader = listOf("Date", "Narration", "Chq./Ref.No.", "Value Dt", "Withdrawal Amt.", "Deposit Amt.", "Closing Balance")
        val sbiHeader = listOf("Txn Date", "Value Date", "Description", "Ref No./Cheque No.", "Debit", "Credit", "Balance")
        val iciciHeader =
            listOf(
                "Transaction Date",
                "Value Date",
                "Cheque Number",
                "Transaction Remarks",
                "Withdrawal Amount (INR)",
                "Deposit Amount (INR)",
            )
        val axisHeader = listOf("Tran Date", "CHQNO", "PARTICULAR", "DR", "CR", "BAL")

        assertTrue(CsvAdapterRegistry.detectAdapter(listOf(hdfcHeader)) is HdfcBankCsvAdapter)
        assertTrue(CsvAdapterRegistry.detectAdapter(listOf(sbiHeader)) is SbiBankCsvAdapter)
        assertTrue(CsvAdapterRegistry.detectAdapter(listOf(iciciHeader)) is IciciBankCsvAdapter)
        assertTrue(CsvAdapterRegistry.detectAdapter(listOf(axisHeader)) is AxisBankCsvAdapter)
    }
}
