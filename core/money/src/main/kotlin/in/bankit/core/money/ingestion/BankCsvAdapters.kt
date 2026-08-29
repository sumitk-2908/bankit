package `in`.bankit.core.money.ingestion

import `in`.bankit.core.model.Account
import `in`.bankit.core.model.CsvColumnMapping
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.ParsedRecord
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.MoneyParser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

interface BankCsvAdapter {
    val adapterId: String
    val bankName: String
    val parserVersion: Int

    fun canParse(headerRow: List<String>): Boolean

    fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord>
}

object CsvDateHelper {
    private val DATE_FORMATS =
        listOf(
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "dd/MM/yy",
            "dd-MM-yy",
            "yyyy-MM-dd",
            "dd MMM yyyy",
            "dd-MMM-yyyy",
            "dd MMM, yyyy",
            "MM/dd/yyyy",
        )

    fun parseDate(
        dateStr: String,
        customFormat: String? = null,
    ): Long {
        val clean = dateStr.trim()
        if (clean.isEmpty()) return System.currentTimeMillis()

        if (!customFormat.isNullOrBlank()) {
            try {
                val sdf =
                    SimpleDateFormat(customFormat, Locale.ENGLISH).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }
                val date = sdf.parse(clean)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }

        for (format in DATE_FORMATS) {
            try {
                val sdf =
                    SimpleDateFormat(format, Locale.ENGLISH).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }
                val date = sdf.parse(clean)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }

        return System.currentTimeMillis()
    }

    fun parseAmount(
        amountStr: String,
        defaultCurrency: CurrencyCode = CurrencyCode.INR,
    ): Money {
        val clean =
            amountStr
                .trim()
                .replace(",", "")
                .replace("₹", "")
                .replace("Rs.", "")
                .replace("Rs", "")
                .trim()
        if (clean.isEmpty()) return Money.zero(defaultCurrency)
        return try {
            MoneyParser.parseMajorUnits(clean, defaultCurrency)
        } catch (_: Exception) {
            val doubleVal = clean.toDoubleOrNull() ?: 0.0
            val minor = (doubleVal * 100).toLong()
            Money(minor, defaultCurrency)
        }
    }
}

class HdfcBankCsvAdapter : BankCsvAdapter {
    override val adapterId: String = "hdfc_bank_csv"
    override val bankName: String = "HDFC Bank"
    override val parserVersion: Int = 1

    override fun canParse(headerRow: List<String>): Boolean {
        val normalized = headerRow.map { it.lowercase().trim() }
        val hasDate = normalized.any { it.contains("date") || it.contains("dt") }
        val hasNarration = normalized.any { it.contains("narration") }
        val hasWithdrawal = normalized.any { it.contains("withdrawal") }
        val hasDeposit = normalized.any { it.contains("deposit") }
        return hasDate && hasNarration && (hasWithdrawal || hasDeposit)
    }

    override fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord> {
        if (rows.isEmpty()) return emptyList()

        // Find header index
        var headerIndex = -1
        for (i in rows.indices) {
            val row = rows[i]
            val norm = row.map { it.lowercase().trim() }
            if (norm.any { it.contains("date") } && norm.any { it.contains("narration") || it.contains("description") }) {
                headerIndex = i
                break
            }
        }

        if (headerIndex == -1) return emptyList()

        val headers = rows[headerIndex].map { it.lowercase().trim() }
        val dateCol = headers.indexOfFirst { it.contains("date") }
        val descCol = headers.indexOfFirst { it.contains("narration") || it.contains("description") || it.contains("particular") }
        val refCol = headers.indexOfFirst { it.contains("chq") || it.contains("ref") }
        val debitCol = headers.indexOfFirst { it.contains("withdrawal") || it.contains("debit") || it == "dr" }
        val creditCol = headers.indexOfFirst { it.contains("deposit") || it.contains("credit") || it == "cr" }
        val balCol = headers.indexOfFirst { it.contains("balance") || it.contains("closing") || it == "bal" }

        val records = mutableListOf<ParsedRecord>()

        for (rowIndex in (headerIndex + 1) until rows.size) {
            val row = rows[rowIndex]
            if (row.size <= maxOf(dateCol, descCol)) continue

            val dateStr = if (dateCol in row.indices) row[dateCol] else ""
            val desc = if (descCol in row.indices) row[descCol] else ""
            if (dateStr.isBlank() && desc.isBlank()) continue

            val ref = if (refCol in row.indices && row[refCol].isNotBlank()) row[refCol] else null
            val debitStr = if (debitCol in row.indices) row[debitCol] else ""
            val creditStr = if (creditCol in row.indices) row[creditCol] else ""
            val balStr = if (balCol in row.indices) row[balCol] else ""

            val debitMoney = CsvDateHelper.parseAmount(debitStr, targetAccount.currency)
            val creditMoney = CsvDateHelper.parseAmount(creditStr, targetAccount.currency)

            val (amount, type) =
                when {
                    debitMoney.minorUnits > 0 -> Pair(debitMoney, TransactionType.EXPENSE)
                    creditMoney.minorUnits > 0 -> Pair(creditMoney, TransactionType.INCOME)
                    else -> continue
                }

            val balanceMoney = if (balStr.isNotBlank()) CsvDateHelper.parseAmount(balStr, targetAccount.currency) else null
            val ts = CsvDateHelper.parseDate(dateStr)

            records.add(
                ParsedRecord(
                    rawIndex = rowIndex,
                    timestampEpochMillis = ts,
                    description = desc.ifBlank { "HDFC Transaction" },
                    amount = amount,
                    type = type,
                    referenceNumber = ref,
                    balanceRaw = balanceMoney,
                    rawContent = row.joinToString(","),
                ),
            )
        }

        return records
    }
}

class SbiBankCsvAdapter : BankCsvAdapter {
    override val adapterId: String = "sbi_bank_csv"
    override val bankName: String = "State Bank of India (SBI)"
    override val parserVersion: Int = 1

    override fun canParse(headerRow: List<String>): Boolean {
        val normalized = headerRow.map { it.lowercase().trim() }
        val hasTxnDate = normalized.any { it.contains("txn date") || it.contains("transaction date") }
        val hasDesc = normalized.any { it.contains("description") || it.contains("narration") }
        val hasDebitCredit =
            normalized.any { it == "debit" || it.contains("debit") } && normalized.any { it == "credit" || it.contains("credit") }
        return (hasTxnDate || normalized.any { it.contains("date") }) && hasDesc && hasDebitCredit
    }

    override fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord> {
        if (rows.isEmpty()) return emptyList()

        var headerIndex = -1
        for (i in rows.indices) {
            val norm = rows[i].map { it.lowercase().trim() }
            if (norm.any { it.contains("date") } && (norm.any { it.contains("description") } || norm.any { it.contains("narration") })) {
                headerIndex = i
                break
            }
        }
        if (headerIndex == -1) return emptyList()

        val headers = rows[headerIndex].map { it.lowercase().trim() }
        val dateCol = headers.indexOfFirst { it.contains("txn date") || it.contains("transaction date") || it == "date" }
        val descCol = headers.indexOfFirst { it.contains("description") || it.contains("narration") || it.contains("particular") }
        val refCol = headers.indexOfFirst { it.contains("ref") || it.contains("cheque") }
        val debitCol = headers.indexOfFirst { it.contains("debit") || it == "dr" }
        val creditCol = headers.indexOfFirst { it.contains("credit") || it == "cr" }
        val balCol = headers.indexOfFirst { it.contains("balance") }

        val records = mutableListOf<ParsedRecord>()

        for (rowIndex in (headerIndex + 1) until rows.size) {
            val row = rows[rowIndex]
            if (row.size <= maxOf(dateCol, descCol)) continue

            val dateStr = if (dateCol in row.indices) row[dateCol] else ""
            val desc = if (descCol in row.indices) row[descCol] else ""
            if (dateStr.isBlank() && desc.isBlank()) continue

            val ref = if (refCol in row.indices && row[refCol].isNotBlank()) row[refCol] else null
            val debitStr = if (debitCol in row.indices) row[debitCol] else ""
            val creditStr = if (creditCol in row.indices) row[creditCol] else ""
            val balStr = if (balCol in row.indices) row[balCol] else ""

            val debitMoney = CsvDateHelper.parseAmount(debitStr, targetAccount.currency)
            val creditMoney = CsvDateHelper.parseAmount(creditStr, targetAccount.currency)

            val (amount, type) =
                when {
                    debitMoney.minorUnits > 0 -> Pair(debitMoney, TransactionType.EXPENSE)
                    creditMoney.minorUnits > 0 -> Pair(creditMoney, TransactionType.INCOME)
                    else -> continue
                }

            val balanceMoney = if (balStr.isNotBlank()) CsvDateHelper.parseAmount(balStr, targetAccount.currency) else null
            val ts = CsvDateHelper.parseDate(dateStr)

            records.add(
                ParsedRecord(
                    rawIndex = rowIndex,
                    timestampEpochMillis = ts,
                    description = desc.ifBlank { "SBI Transaction" },
                    amount = amount,
                    type = type,
                    referenceNumber = ref,
                    balanceRaw = balanceMoney,
                    rawContent = row.joinToString(","),
                ),
            )
        }

        return records
    }
}

class IciciBankCsvAdapter : BankCsvAdapter {
    override val adapterId: String = "icici_bank_csv"
    override val bankName: String = "ICICI Bank"
    override val parserVersion: Int = 1

    override fun canParse(headerRow: List<String>): Boolean {
        val normalized = headerRow.map { it.lowercase().trim() }
        val hasRemarks = normalized.any { it.contains("transaction remarks") || it.contains("remarks") }
        val hasWithdrawal = normalized.any { it.contains("withdrawal amount") || it.contains("withdrawal") }
        return hasRemarks && hasWithdrawal
    }

    override fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord> {
        if (rows.isEmpty()) return emptyList()

        var headerIndex = -1
        for (i in rows.indices) {
            val norm = rows[i].map { it.lowercase().trim() }
            if (norm.any { it.contains("remarks") || it.contains("narration") } && norm.any { it.contains("date") }) {
                headerIndex = i
                break
            }
        }
        if (headerIndex == -1) return emptyList()

        val headers = rows[headerIndex].map { it.lowercase().trim() }
        val dateCol = headers.indexOfFirst { it.contains("transaction date") || it.contains("value date") || it == "date" }
        val descCol = headers.indexOfFirst { it.contains("transaction remarks") || it.contains("remarks") || it.contains("description") }
        val refCol = headers.indexOfFirst { it.contains("cheque number") || it.contains("ref") }
        val debitCol = headers.indexOfFirst { it.contains("withdrawal amount") || it.contains("debit") }
        val creditCol = headers.indexOfFirst { it.contains("deposit amount") || it.contains("credit") }
        val balCol = headers.indexOfFirst { it.contains("balance") }

        val records = mutableListOf<ParsedRecord>()

        for (rowIndex in (headerIndex + 1) until rows.size) {
            val row = rows[rowIndex]
            if (row.size <= maxOf(dateCol, descCol)) continue

            val dateStr = if (dateCol in row.indices) row[dateCol] else ""
            val desc = if (descCol in row.indices) row[descCol] else ""
            if (dateStr.isBlank() && desc.isBlank()) continue

            val ref = if (refCol in row.indices && row[refCol].isNotBlank()) row[refCol] else null
            val debitStr = if (debitCol in row.indices) row[debitCol] else ""
            val creditStr = if (creditCol in row.indices) row[creditCol] else ""
            val balStr = if (balCol in row.indices) row[balCol] else ""

            val debitMoney = CsvDateHelper.parseAmount(debitStr, targetAccount.currency)
            val creditMoney = CsvDateHelper.parseAmount(creditStr, targetAccount.currency)

            val (amount, type) =
                when {
                    debitMoney.minorUnits > 0 -> Pair(debitMoney, TransactionType.EXPENSE)
                    creditMoney.minorUnits > 0 -> Pair(creditMoney, TransactionType.INCOME)
                    else -> continue
                }

            val balanceMoney = if (balStr.isNotBlank()) CsvDateHelper.parseAmount(balStr, targetAccount.currency) else null
            val ts = CsvDateHelper.parseDate(dateStr)

            records.add(
                ParsedRecord(
                    rawIndex = rowIndex,
                    timestampEpochMillis = ts,
                    description = desc.ifBlank { "ICICI Transaction" },
                    amount = amount,
                    type = type,
                    referenceNumber = ref,
                    balanceRaw = balanceMoney,
                    rawContent = row.joinToString(","),
                ),
            )
        }

        return records
    }
}

class AxisBankCsvAdapter : BankCsvAdapter {
    override val adapterId: String = "axis_bank_csv"
    override val bankName: String = "Axis Bank"
    override val parserVersion: Int = 1

    override fun canParse(headerRow: List<String>): Boolean {
        val normalized = headerRow.map { it.lowercase().trim() }
        val hasTranDate = normalized.any { it.contains("tran date") || it.contains("tran_date") }
        val hasParticular = normalized.any { it.contains("particular") || it.contains("particulars") }
        val hasDrCr = normalized.any { it == "dr" || it.contains("dr amount") } && normalized.any { it == "cr" || it.contains("cr amount") }
        return (hasTranDate || normalized.any { it.contains("date") }) && hasParticular && hasDrCr
    }

    override fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord> {
        if (rows.isEmpty()) return emptyList()

        var headerIndex = -1
        for (i in rows.indices) {
            val norm = rows[i].map { it.lowercase().trim() }
            if (norm.any { it.contains("particular") || it.contains("narration") } && norm.any { it.contains("date") }) {
                headerIndex = i
                break
            }
        }
        if (headerIndex == -1) return emptyList()

        val headers = rows[headerIndex].map { it.lowercase().trim() }
        val dateCol = headers.indexOfFirst { it.contains("tran date") || it.contains("date") }
        val descCol = headers.indexOfFirst { it.contains("particular") || it.contains("narration") || it.contains("description") }
        val refCol = headers.indexOfFirst { it.contains("chqno") || it.contains("chq") || it.contains("ref") }
        val debitCol = headers.indexOfFirst { it == "dr" || it.contains("debit") || it.contains("dr amount") }
        val creditCol = headers.indexOfFirst { it == "cr" || it.contains("credit") || it.contains("cr amount") }
        val balCol = headers.indexOfFirst { it == "bal" || it.contains("balance") }

        val records = mutableListOf<ParsedRecord>()

        for (rowIndex in (headerIndex + 1) until rows.size) {
            val row = rows[rowIndex]
            if (row.size <= maxOf(dateCol, descCol)) continue

            val dateStr = if (dateCol in row.indices) row[dateCol] else ""
            val desc = if (descCol in row.indices) row[descCol] else ""
            if (dateStr.isBlank() && desc.isBlank()) continue

            val ref = if (refCol in row.indices && row[refCol].isNotBlank()) row[refCol] else null
            val debitStr = if (debitCol in row.indices) row[debitCol] else ""
            val creditStr = if (creditCol in row.indices) row[creditCol] else ""
            val balStr = if (balCol in row.indices) row[balCol] else ""

            val debitMoney = CsvDateHelper.parseAmount(debitStr, targetAccount.currency)
            val creditMoney = CsvDateHelper.parseAmount(creditStr, targetAccount.currency)

            val (amount, type) =
                when {
                    debitMoney.minorUnits > 0 -> Pair(debitMoney, TransactionType.EXPENSE)
                    creditMoney.minorUnits > 0 -> Pair(creditMoney, TransactionType.INCOME)
                    else -> continue
                }

            val balanceMoney = if (balStr.isNotBlank()) CsvDateHelper.parseAmount(balStr, targetAccount.currency) else null
            val ts = CsvDateHelper.parseDate(dateStr)

            records.add(
                ParsedRecord(
                    rawIndex = rowIndex,
                    timestampEpochMillis = ts,
                    description = desc.ifBlank { "Axis Transaction" },
                    amount = amount,
                    type = type,
                    referenceNumber = ref,
                    balanceRaw = balanceMoney,
                    rawContent = row.joinToString(","),
                ),
            )
        }

        return records
    }
}

class GenericCsvAdapter(
    val mapping: CsvColumnMapping = CsvColumnMapping(),
) : BankCsvAdapter {
    override val adapterId: String = "generic_csv"
    override val bankName: String = "Custom / Generic CSV"
    override val parserVersion: Int = 1

    override fun canParse(headerRow: List<String>): Boolean = true

    override fun parse(
        rows: List<List<String>>,
        targetAccount: Account,
    ): List<ParsedRecord> {
        if (rows.isEmpty()) return emptyList()

        val headerRowIdx = mapping.skipHeaderRows
        if (headerRowIdx !in rows.indices) return emptyList()

        val headers = rows[headerRowIdx].map { it.lowercase().trim() }

        fun findCol(colName: String?): Int {
            if (colName.isNullOrBlank()) return -1
            val target = colName.lowercase().trim()
            val exact = headers.indexOf(target)
            if (exact != -1) return exact
            return headers.indexOfFirst { it.contains(target) }
        }

        val dateCol = findCol(mapping.dateColumn).let { if (it != -1) it else 0 }
        val descCol = findCol(mapping.descriptionColumn).let { if (it != -1) it else 1 }
        val refCol = findCol(mapping.referenceColumn)
        val debitCol = findCol(mapping.debitColumn)
        val creditCol = findCol(mapping.creditColumn)
        val amountCol = findCol(mapping.amountColumn)
        val balCol = findCol(mapping.balanceColumn)

        val records = mutableListOf<ParsedRecord>()

        for (rowIndex in (headerRowIdx + 1) until rows.size) {
            val row = rows[rowIndex]
            if (row.isEmpty()) continue

            val dateStr = if (dateCol in row.indices) row[dateCol] else ""
            val desc = if (descCol in row.indices) row[descCol] else ""
            if (dateStr.isBlank() && desc.isBlank()) continue

            val ref = if (refCol in row.indices && row[refCol].isNotBlank()) row[refCol] else null
            val balStr = if (balCol in row.indices) row[balCol] else ""

            var amount = Money.zero(targetAccount.currency)
            var type = TransactionType.EXPENSE

            if (debitCol != -1 || creditCol != -1) {
                val debitStr = if (debitCol in row.indices) row[debitCol] else ""
                val creditStr = if (creditCol in row.indices) row[creditCol] else ""
                val debitMoney = CsvDateHelper.parseAmount(debitStr, targetAccount.currency)
                val creditMoney = CsvDateHelper.parseAmount(creditStr, targetAccount.currency)

                if (debitMoney.minorUnits > 0) {
                    amount = debitMoney
                    type = TransactionType.EXPENSE
                } else if (creditMoney.minorUnits > 0) {
                    amount = creditMoney
                    type = TransactionType.INCOME
                } else {
                    continue
                }
            } else if (amountCol != -1 && amountCol in row.indices) {
                val amtStr = row[amountCol]
                val parsed = CsvDateHelper.parseAmount(amtStr, targetAccount.currency)
                if (parsed.minorUnits < 0) {
                    amount = Money(-parsed.minorUnits, parsed.currency)
                    type = TransactionType.EXPENSE
                } else if (parsed.minorUnits > 0) {
                    amount = parsed
                    type = TransactionType.INCOME
                } else {
                    continue
                }
            } else {
                continue
            }

            val balanceMoney = if (balStr.isNotBlank()) CsvDateHelper.parseAmount(balStr, targetAccount.currency) else null
            val ts = CsvDateHelper.parseDate(dateStr, mapping.dateFormat)

            records.add(
                ParsedRecord(
                    rawIndex = rowIndex,
                    timestampEpochMillis = ts,
                    description = desc.ifBlank { "Imported Transaction" },
                    amount = amount,
                    type = type,
                    referenceNumber = ref,
                    balanceRaw = balanceMoney,
                    rawContent = row.joinToString(","),
                ),
            )
        }

        return records
    }
}

object CsvAdapterRegistry {
    val adapters: List<BankCsvAdapter> =
        listOf(
            HdfcBankCsvAdapter(),
            SbiBankCsvAdapter(),
            IciciBankCsvAdapter(),
            AxisBankCsvAdapter(),
            GenericCsvAdapter(),
        )

    fun detectAdapter(rows: List<List<String>>): BankCsvAdapter {
        if (rows.isEmpty()) return GenericCsvAdapter()
        val firstFewRows = rows.take(10)

        for (row in firstFewRows) {
            for (adapter in adapters) {
                if (adapter !is GenericCsvAdapter && adapter.canParse(row)) {
                    return adapter
                }
            }
        }

        return GenericCsvAdapter()
    }

    fun getAdapterById(
        adapterId: String,
        customMapping: CsvColumnMapping? = null,
    ): BankCsvAdapter =
        when (adapterId) {
            "hdfc_bank_csv" -> HdfcBankCsvAdapter()
            "sbi_bank_csv" -> SbiBankCsvAdapter()
            "icici_bank_csv" -> IciciBankCsvAdapter()
            "axis_bank_csv" -> AxisBankCsvAdapter()
            else -> GenericCsvAdapter(customMapping ?: CsvColumnMapping())
        }
}
