package `in`.bankit.core.money.ingestion

object BankitCsvParser {
    const val MAX_ROWS = 5000
    const val MAX_ROW_LENGTH = 8192
    const val MAX_TOTAL_BYTES = 5 * 1024 * 1024 // 5 MB limit for untrusted input

    /**
     * Parses untrusted CSV content into a list of row tokens safely.
     * Enforces limits on rows and bytes, trims and sanitizes potential formula injection characters.
     */
    fun parse(
        content: String,
        explicitDelimiter: Char? = null,
        sanitizeFormulas: Boolean = true,
    ): List<List<String>> {
        if (content.length > MAX_TOTAL_BYTES) {
            throw IllegalArgumentException("CSV content exceeds maximum allowed size of 5MB")
        }

        val delimiter = explicitDelimiter ?: detectDelimiter(content)
        val rows = mutableListOf<List<String>>()

        var currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = content.length

        while (i < len) {
            if (rows.size >= MAX_ROWS) {
                break
            }

            val c = content[i]

            if (inQuotes) {
                if (c == '"') {
                    // Check for escaped quote ""
                    if (i + 1 < len && content[i + 1] == '"') {
                        currentField.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                        i++
                        continue
                    }
                } else {
                    currentField.append(c)
                    i++
                    continue
                }
            } else {
                when (c) {
                    '"' -> {
                        inQuotes = true
                        i++
                    }
                    delimiter -> {
                        currentRow.add(finalizeField(currentField.toString(), sanitizeFormulas))
                        currentField.clear()
                        i++
                    }
                    '\r' -> {
                        if (i + 1 < len && content[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(finalizeField(currentField.toString(), sanitizeFormulas))
                        currentField.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow)
                        }
                        currentRow = mutableListOf()
                        i++
                    }
                    '\n' -> {
                        currentRow.add(finalizeField(currentField.toString(), sanitizeFormulas))
                        currentField.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow)
                        }
                        currentRow = mutableListOf()
                        i++
                    }
                    else -> {
                        if (currentField.length < MAX_ROW_LENGTH) {
                            currentField.append(c)
                        }
                        i++
                    }
                }
            }
        }

        // Add last field and row if any
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(finalizeField(currentField.toString(), sanitizeFormulas))
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow)
            }
        }

        return rows
    }

    /**
     * Detects delimiter by inspecting candidate characters in the first few non-blank lines.
     */
    fun detectDelimiter(content: String): Char {
        val lines =
            content
                .lineSequence()
                .filter { it.isNotBlank() }
                .take(5)
                .toList()
        if (lines.isEmpty()) return ','

        val candidates = charArrayOf(',', ';', '\t', '|')
        var bestChar = ','
        var maxCount = -1

        for (candidate in candidates) {
            val count = lines.first().count { it == candidate }
            if (count > maxCount) {
                maxCount = count
                bestChar = candidate
            }
        }

        return if (maxCount > 0) bestChar else ','
    }

    fun sanitizeField(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return trimmed
        val firstChar = trimmed[0]
        return if (firstChar == '=' ||
            firstChar == '+' ||
            (firstChar == '-' && !trimmed.matches(Regex("^-[0-9.,]+$"))) ||
            firstChar == '@'
        ) {
            "'$trimmed"
        } else {
            trimmed
        }
    }

    private fun finalizeField(
        value: String,
        sanitizeFormulas: Boolean,
    ): String {
        val trimmed = value.trim()
        if (!sanitizeFormulas || trimmed.isEmpty()) {
            return trimmed
        }
        return sanitizeField(trimmed)
    }
}
