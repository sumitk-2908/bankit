package `in`.bankit.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CsvColumnMapping
import `in`.bankit.core.model.DuplicateMatchStatus
import `in`.bankit.core.model.ImportCandidate
import `in`.bankit.core.model.TransactionType
import kotlinx.coroutines.launch

private enum class WizardStep {
    SELECT_SOURCE,
    INPUT_CSV,
    COLUMN_MAPPING,
    PREVIEW_REVIEW,
    COMMIT_SUMMARY,
}

private val HDFC_SAMPLE =
    """
Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
25/08/2026,UPI-SWIGGY-423456789012,423456789012,25/08/2026,450.00,,45200.00
26/08/2026,SALARY CREDIT FROM ACME CORP,SAL987654,26/08/2026,,75000.00,120200.00
27/08/2026,AMAZON PAY INDIA UPI,987654321098,27/08/2026,1299.00,,118901.00
    """.trimIndent()

private val SBI_SAMPLE =
    """
Txn Date,Value Date,Description,Ref No./Cheque No.,Debit,Credit,Balance
25-08-2026,25-08-2026,TRANSFER TO ZOMATO UPI,UPI456789012345,350.00,,32000.00
26-08-2026,26-08-2026,DIVIDEND RECEIVED TCS,DIV123456,,1200.00,33200.00
27-08-2026,27-08-2026,UBER RIDE BANGALORE,TXN78901234,420.00,,32780.00
    """.trimIndent()

private val ICICI_SAMPLE =
    """
Transaction Date,Value Date,Cheque Number,Transaction Remarks,Withdrawal Amount (INR),Deposit Amount (INR),Balance (INR)
25/08/2026,25/08/2026,000000,UPI/BLINKIT/987654,650.00,,24500.00
26/08/2026,26/08/2026,000000,INTEREST CREDIT,,350.00,24850.00
    """.trimIndent()

private val AXIS_SAMPLE =
    """
Tran Date,CHQNO,PARTICULAR,DR,CR,BAL
25-08-2026,-,NETFLIX SUBSCRIPTION,649.00,,18500.00
26-08-2026,-,CASH DEPOSIT CDM,,5000.00,23500.00
    """.trimIndent()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportWizardDialog(
    accounts: List<Account>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onParseCsv: suspend (csvText: String, adapterId: String, targetAccountId: String, mapping: CsvColumnMapping?) -> List<ImportCandidate>,
    onCommitCandidates: suspend (targetAccountId: String, sourceName: String, candidates: List<ImportCandidate>, fileHash: String?) -> Unit,
    isMasked: Boolean = false,
) {
    val coroutineScope = rememberCoroutineScope()
    var currentStep by remember { mutableStateOf(WizardStep.SELECT_SOURCE) }

    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var selectedAdapterId by remember { mutableStateOf("hdfc_bank_csv") }
    var csvInputText by remember { mutableStateOf(HDFC_SAMPLE) }
    var customMapping by remember { mutableStateOf(CsvColumnMapping()) }

    var candidates by remember { mutableStateOf<List<ImportCandidate>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var commitSuccessCount by remember { mutableStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header & Step Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Import Statement (CSV)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Step ${currentStep.ordinal + 1} of 5: ${currentStep.name.replace("_", " ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = errorMessage!!,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        when (currentStep) {
                            WizardStep.SELECT_SOURCE -> {
                                StepSelectSource(
                                    accounts = accounts,
                                    selectedAccountId = selectedAccountId,
                                    onSelectAccountId = { selectedAccountId = it },
                                    selectedAdapterId = selectedAdapterId,
                                    onSelectAdapterId = {
                                        selectedAdapterId = it
                                        csvInputText =
                                            when (it) {
                                                "hdfc_bank_csv" -> HDFC_SAMPLE
                                                "sbi_bank_csv" -> SBI_SAMPLE
                                                "icici_bank_csv" -> ICICI_SAMPLE
                                                "axis_bank_csv" -> AXIS_SAMPLE
                                                else -> HDFC_SAMPLE
                                            }
                                    },
                                )
                            }
                            WizardStep.INPUT_CSV -> {
                                StepInputCsv(
                                    csvText = csvInputText,
                                    onCsvTextChange = { csvInputText = it },
                                    onLoadSample = { sample -> csvInputText = sample },
                                )
                            }
                            WizardStep.COLUMN_MAPPING -> {
                                StepColumnMapping(
                                    mapping = customMapping,
                                    onMappingChange = { customMapping = it },
                                )
                            }
                            WizardStep.PREVIEW_REVIEW -> {
                                StepPreviewReview(
                                    candidates = candidates,
                                    categories = categories,
                                    isMasked = isMasked,
                                    onToggleCandidate = { index ->
                                        val updated = candidates.toMutableList()
                                        updated[index] = updated[index].copy(isSelected = !updated[index].isSelected)
                                        candidates = updated
                                    },
                                    onUpdateCategory = { index, catId ->
                                        val updated = candidates.toMutableList()
                                        updated[index] = updated[index].copy(suggestedCategoryId = catId)
                                        candidates = updated
                                    },
                                )
                            }
                            WizardStep.COMMIT_SUMMARY -> {
                                StepCommitSummary(
                                    successCount = commitSuccessCount,
                                    duplicateCount = candidates.count { it.duplicateMatch.status != DuplicateMatchStatus.UNIQUE },
                                    totalParsed = candidates.size,
                                    onDone = onDismiss,
                                )
                            }
                        }
                    }
                }

                // Footer Navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentStep != WizardStep.SELECT_SOURCE && currentStep != WizardStep.COMMIT_SUMMARY) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                currentStep =
                                    when (currentStep) {
                                        WizardStep.INPUT_CSV -> WizardStep.SELECT_SOURCE
                                        WizardStep.COLUMN_MAPPING -> WizardStep.INPUT_CSV
                                        WizardStep.PREVIEW_REVIEW ->
                                            if (selectedAdapterId ==
                                                "generic_csv"
                                            ) {
                                                WizardStep.COLUMN_MAPPING
                                            } else {
                                                WizardStep.INPUT_CSV
                                            }
                                        else -> WizardStep.SELECT_SOURCE
                                    }
                            },
                        ) {
                            Text("Back")
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }

                    when (currentStep) {
                        WizardStep.SELECT_SOURCE -> {
                            Button(
                                onClick = {
                                    if (selectedAccountId.isBlank()) {
                                        errorMessage = "Please select a target account"
                                        return@Button
                                    }
                                    errorMessage = null
                                    currentStep = WizardStep.INPUT_CSV
                                },
                            ) {
                                Text("Next: Input CSV")
                            }
                        }
                        WizardStep.INPUT_CSV -> {
                            Button(
                                onClick = {
                                    if (csvInputText.isBlank()) {
                                        errorMessage = "Please provide CSV text or load sample"
                                        return@Button
                                    }
                                    errorMessage = null
                                    if (selectedAdapterId == "generic_csv") {
                                        currentStep = WizardStep.COLUMN_MAPPING
                                    } else {
                                        coroutineScope.launch {
                                            isLoading = true
                                            try {
                                                candidates = onParseCsv(csvInputText, selectedAdapterId, selectedAccountId, null)
                                                if (candidates.isEmpty()) {
                                                    errorMessage = "No valid records could be parsed. Check CSV headers."
                                                } else {
                                                    currentStep = WizardStep.PREVIEW_REVIEW
                                                }
                                            } catch (e: Exception) {
                                                errorMessage = e.message ?: "Failed to parse CSV"
                                            } finally {
                                                isLoading = false
                                            }
                                        }
                                    }
                                },
                            ) {
                                Text("Parse & Preview")
                            }
                        }
                        WizardStep.COLUMN_MAPPING -> {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    coroutineScope.launch {
                                        isLoading = true
                                        try {
                                            candidates = onParseCsv(csvInputText, selectedAdapterId, selectedAccountId, customMapping)
                                            if (candidates.isEmpty()) {
                                                errorMessage = "No valid records could be parsed with these column mappings."
                                            } else {
                                                currentStep = WizardStep.PREVIEW_REVIEW
                                            }
                                        } catch (e: Exception) {
                                            errorMessage = e.message ?: "Failed to parse CSV"
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                },
                            ) {
                                Text("Preview Records")
                            }
                        }
                        WizardStep.PREVIEW_REVIEW -> {
                            val selectedCount = candidates.count { it.isSelected }
                            Button(
                                enabled = selectedCount > 0,
                                onClick = {
                                    errorMessage = null
                                    coroutineScope.launch {
                                        isLoading = true
                                        try {
                                            val adapterName =
                                                when (selectedAdapterId) {
                                                    "hdfc_bank_csv" -> "HDFC Statement"
                                                    "sbi_bank_csv" -> "SBI Statement"
                                                    "icici_bank_csv" -> "ICICI Statement"
                                                    "axis_bank_csv" -> "Axis Statement"
                                                    else -> "Custom CSV"
                                                }
                                            onCommitCandidates(selectedAccountId, adapterName, candidates, null)
                                            commitSuccessCount = selectedCount
                                            currentStep = WizardStep.COMMIT_SUMMARY
                                        } catch (e: Exception) {
                                            errorMessage = e.message ?: "Failed to commit import"
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                },
                            ) {
                                Text("Commit $selectedCount Transactions")
                            }
                        }
                        WizardStep.COMMIT_SUMMARY -> {
                            Button(onClick = onDismiss) { Text("Finish") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepSelectSource(
    accounts: List<Account>,
    selectedAccountId: String,
    onSelectAccountId: (String) -> Unit,
    selectedAdapterId: String,
    onSelectAdapterId: (String) -> Unit,
) {
    var accountDropdownExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Select Target Account:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        ExposedDropdownMenuBox(
            expanded = accountDropdownExpanded,
            onExpandedChange = { accountDropdownExpanded = !accountDropdownExpanded },
        ) {
            val selectedAccName = accounts.find { it.id == selectedAccountId }?.name ?: "Select an account"
            OutlinedTextField(
                value = selectedAccName,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountDropdownExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = accountDropdownExpanded,
                onDismissRequest = { accountDropdownExpanded = false },
            ) {
                accounts.forEach { acc ->
                    DropdownMenuItem(
                        text = { Text("${acc.name} (${acc.type.name})") },
                        onClick = {
                            onSelectAccountId(acc.id)
                            accountDropdownExpanded = false
                        },
                    )
                }
            }
        }

        Text("Select Bank Format / Adapter:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        val bankOptions =
            listOf(
                Pair("hdfc_bank_csv", "HDFC Bank Statement CSV"),
                Pair("sbi_bank_csv", "State Bank of India (SBI) CSV"),
                Pair("icici_bank_csv", "ICICI Bank Statement CSV"),
                Pair("axis_bank_csv", "Axis Bank Statement CSV"),
                Pair("generic_csv", "Custom CSV with Column Mapping"),
            )

        bankOptions.forEach { (id, label) ->
            val isSelected = selectedAdapterId == id
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAdapterId(id) },
                shape = RoundedCornerShape(12.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isSelected) "● " else "○ ",
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepInputCsv(
    csvText: String,
    onCsvTextChange: (String) -> Unit,
    onLoadSample: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Paste or Edit CSV Content:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onLoadSample(HDFC_SAMPLE) }) { Text("HDFC") }
                TextButton(onClick = { onLoadSample(SBI_SAMPLE) }) { Text("SBI") }
                TextButton(onClick = { onLoadSample(ICICI_SAMPLE) }) { Text("ICICI") }
                TextButton(onClick = { onLoadSample(AXIS_SAMPLE) }) { Text("Axis") }
            }
        }

        OutlinedTextField(
            value = csvText,
            onValueChange = onCsvTextChange,
            placeholder = { Text("Paste your CSV statement content here...") },
            modifier = Modifier.fillMaxSize(),
            maxLines = 14,
        )
    }
}

@Composable
private fun StepColumnMapping(
    mapping: CsvColumnMapping,
    onMappingChange: (CsvColumnMapping) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Custom Column Mapping", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Specify the column headers matching your CSV file:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        item {
            OutlinedTextField(
                value = mapping.dateColumn,
                onValueChange = { onMappingChange(mapping.copy(dateColumn = it)) },
                label = { Text("Date Column Header") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.dateFormat,
                onValueChange = { onMappingChange(mapping.copy(dateFormat = it)) },
                label = { Text("Date Format (e.g. dd/MM/yyyy)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.descriptionColumn,
                onValueChange = { onMappingChange(mapping.copy(descriptionColumn = it)) },
                label = { Text("Description / Narration Column") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.debitColumn.orEmpty(),
                onValueChange = { onMappingChange(mapping.copy(debitColumn = it.ifBlank { null })) },
                label = { Text("Debit / Withdrawal Column (Optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.creditColumn.orEmpty(),
                onValueChange = { onMappingChange(mapping.copy(creditColumn = it.ifBlank { null })) },
                label = { Text("Credit / Deposit Column (Optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.amountColumn.orEmpty(),
                onValueChange = { onMappingChange(mapping.copy(amountColumn = it.ifBlank { null })) },
                label = { Text("Single Amount Column (+/-) (Optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = mapping.referenceColumn.orEmpty(),
                onValueChange = { onMappingChange(mapping.copy(referenceColumn = it.ifBlank { null })) },
                label = { Text("Reference / Cheque No Column (Optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StepPreviewReview(
    candidates: List<ImportCandidate>,
    categories: List<Category>,
    isMasked: Boolean,
    onToggleCandidate: (Int) -> Unit,
    onUpdateCategory: (Int, String?) -> Unit,
) {
    val duplicatesCount = candidates.count { it.duplicateMatch.status != DuplicateMatchStatus.UNIQUE }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Review Parsed Records (${candidates.size} found)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (duplicatesCount > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        "$duplicatesCount duplicate(s) flagged",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(candidates) { index, candidate ->
                CandidateRowItem(
                    candidate = candidate,
                    categories = categories,
                    isMasked = isMasked,
                    onToggle = { onToggleCandidate(index) },
                )
            }
        }
    }
}

@Composable
private fun CandidateRowItem(
    candidate: ImportCandidate,
    categories: List<Category>,
    isMasked: Boolean,
    onToggle: () -> Unit,
) {
    val isDuplicate = candidate.duplicateMatch.status != DuplicateMatchStatus.UNIQUE
    val cardColor =
        if (isDuplicate) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = candidate.isSelected,
                onCheckedChange = { onToggle() },
            )

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = candidate.parsedRecord.description,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CurrencyText(
                        money = candidate.parsedRecord.amount,
                        isMasked = isMasked,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (candidate.parsedRecord.type ==
                                TransactionType.INCOME
                            ) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                }

                if (!candidate.parsedRecord.referenceNumber.isNullOrBlank()) {
                    Text(
                        text = "Ref: ${candidate.parsedRecord.referenceNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                }

                if (isDuplicate) {
                    Text(
                        text = "⚠️ ${candidate.duplicateMatch.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                } else if (candidate.suggestedCategoryId != null) {
                    val catName = categories.find { it.id == candidate.suggestedCategoryId }?.name ?: "Auto-rule applied"
                    Text(
                        text = "✨ Category: $catName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepCommitSummary(
    successCount: Int,
    duplicateCount: Int,
    totalParsed: Int,
    onDone: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("✅", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        Text("Import Completed!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "$successCount transactions imported into your local vault.",
            style = MaterialTheme.typography.bodyLarge,
        )
        if (duplicateCount > 0) {
            Text(
                "$duplicateCount duplicate records skipped safely.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("Done")
        }
    }
}
