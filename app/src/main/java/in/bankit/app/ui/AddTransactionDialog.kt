package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.bankit.app.SplitEntry
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CategoryType
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.money.MoneyParser

data class SplitFormItem(
    var categoryId: String?,
    var amountText: String,
    var notes: String = "",
)

@Composable
fun AddTransactionDialog(
    accounts: List<Account>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (
        description: String,
        amountMinor: Long,
        type: TransactionType,
        categoryId: String?,
        sourceAccountId: String,
        targetAccountId: String?,
        notes: String?,
        splits: List<SplitEntry>,
    ) -> Unit,
) {
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategoryId by remember {
        mutableStateOf(categories.firstOrNull { it.type == CategoryType.EXPENSE }?.id)
    }
    var sourceAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var targetAccountId by remember { mutableStateOf(accounts.getOrNull(1)?.id) }
    var notes by remember { mutableStateOf("") }
    var isSplitEnabled by remember { mutableStateOf(false) }
    val splitItems =
        remember {
            mutableStateListOf(
                SplitFormItem(categoryId = categories.firstOrNull()?.id, amountText = ""),
                SplitFormItem(categoryId = categories.getOrNull(1)?.id, amountText = ""),
            )
        }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val totalAmountMinor = MoneyParser.parseMinorUnits(amountText) ?: 0L
    val splitsSumMinor =
        splitItems.sumOf { MoneyParser.parseMinorUnits(it.amountText) ?: 0L }
    val remainingSplitMinor = totalAmountMinor - splitsSumMinor

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Transaction", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TransactionTypeTabs(
                    selectedType = selectedType,
                    onTypeSelected = { type ->
                        selectedType = type
                        if (type != TransactionType.EXPENSE) {
                            isSplitEnabled = false
                        }
                        selectedCategoryId =
                            categories
                                .firstOrNull {
                                    when (type) {
                                        TransactionType.EXPENSE -> it.type == CategoryType.EXPENSE
                                        TransactionType.INCOME -> it.type == CategoryType.INCOME
                                        else -> it.type == CategoryType.TRANSFER
                                    }
                                }?.id
                    },
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Total Amount (₹)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    placeholder = {
                        Text(if (selectedType == TransactionType.EXPENSE) "e.g. Supermarket" else "e.g. Salary")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                AccountSelectorRow(
                    selectedType = selectedType,
                    accounts = accounts,
                    sourceAccountId = sourceAccountId,
                    onSelectSourceAccount = { sourceAccountId = it },
                    targetAccountId = targetAccountId,
                    onSelectTargetAccount = { targetAccountId = it },
                )

                if (selectedType == TransactionType.EXPENSE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Split across categories", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isSplitEnabled, onCheckedChange = { isSplitEnabled = it })
                    }
                }

                if (!isSplitEnabled) {
                    if (selectedType == TransactionType.EXPENSE || selectedType == TransactionType.INCOME) {
                        CategorySelectorRow(
                            selectedType = selectedType,
                            categories = categories,
                            selectedCategoryId = selectedCategoryId,
                            onSelectCategory = { selectedCategoryId = it },
                        )
                    }
                } else {
                    // Split Transactions Editor
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Split Items", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text =
                                        if (remainingSplitMinor == 0L &&
                                            totalAmountMinor > 0
                                        ) {
                                            "✓ Balanced"
                                        } else {
                                            "Remaining: ₹%.2f".format(remainingSplitMinor / 100.0)
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color =
                                        if (remainingSplitMinor == 0L &&
                                            totalAmountMinor > 0
                                        ) {
                                            MaterialTheme.colorScheme.positive
                                        } else {
                                            MaterialTheme.colorScheme.negative
                                        },
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            splitItems.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = item.amountText,
                                        onValueChange = {
                                            splitItems[index] = item.copy(amountText = it)
                                        },
                                        label = { Text("₹ Split ${index + 1}") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                    )

                                    if (splitItems.size > 2) {
                                        TextButton(onClick = { splitItems.removeAt(index) }) {
                                            Text("✕", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                // Category chips for this split item
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(categories.filter { it.type == CategoryType.EXPENSE }) { cat ->
                                        FilterChip(
                                            selected = item.categoryId == cat.id,
                                            onClick = { splitItems[index] = item.copy(categoryId = cat.id) },
                                            label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    splitItems.add(
                                        SplitFormItem(
                                            categoryId = categories.firstOrNull()?.id,
                                            amountText = "",
                                        ),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("+ Add Another Split")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountMinor = MoneyParser.parseMinorUnits(amountText)
                    if (amountMinor == null || amountMinor <= 0L) {
                        errorMessage = "Please enter a valid total amount"
                        return@Button
                    }
                    if (description.isBlank()) {
                        errorMessage = "Description is required"
                        return@Button
                    }
                    if (sourceAccountId.isBlank()) {
                        errorMessage = "Please select an account"
                        return@Button
                    }
                    val isTransfer =
                        selectedType == TransactionType.TRANSFER ||
                            selectedType == TransactionType.CARD_PAYMENT
                    if (isTransfer && targetAccountId == null) {
                        errorMessage = "Please select destination account for transfer"
                        return@Button
                    }

                    val finalSplits = mutableListOf<SplitEntry>()
                    if (isSplitEnabled) {
                        var sum = 0L
                        for (item in splitItems) {
                            val part = MoneyParser.parseMinorUnits(item.amountText)
                            if (part == null || part <= 0L) {
                                errorMessage = "Each split must have a valid amount"
                                return@Button
                            }
                            sum += part
                            finalSplits.add(SplitEntry(categoryId = item.categoryId, amountMinor = part))
                        }
                        if (sum != amountMinor) {
                            errorMessage = "Sum of splits (₹%.2f) must equal total amount (₹%.2f)".format(sum / 100.0, amountMinor / 100.0)
                            return@Button
                        }
                    }

                    onSave(
                        description.trim(),
                        amountMinor,
                        selectedType,
                        if (isSplitEnabled) null else selectedCategoryId,
                        sourceAccountId,
                        targetAccountId,
                        notes.takeIf { it.isNotBlank() }?.trim(),
                        finalSplits,
                    )
                },
            ) {
                Text("Save Transaction")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun TransactionTypeTabs(
    selectedType: TransactionType,
    onTypeSelected: (TransactionType) -> Unit,
) {
    val typeTabs =
        listOf(
            TransactionType.EXPENSE to "Expense",
            TransactionType.INCOME to "Income",
            TransactionType.TRANSFER to "Transfer",
            TransactionType.CARD_PAYMENT to "Card Pay",
        )
    val selectedIndex = typeTabs.indexOfFirst { it.first == selectedType }.coerceAtLeast(0)

    TabRow(selectedTabIndex = selectedIndex) {
        typeTabs.forEach { (type, label) ->
            Tab(
                selected = selectedType == type,
                onClick = { onTypeSelected(type) },
                text = { Text(label) },
            )
        }
    }
}

@Composable
private fun CategorySelectorRow(
    selectedType: TransactionType,
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
) {
    val filteredCategories =
        remember(selectedType, categories) {
            when (selectedType) {
                TransactionType.EXPENSE -> categories.filter { it.type == CategoryType.EXPENSE }
                TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
                else -> categories.filter { it.type == CategoryType.TRANSFER }
            }
        }

    Text("Category:", style = MaterialTheme.typography.bodySmall)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(filteredCategories) { category ->
            FilterChip(
                selected = selectedCategoryId == category.id,
                onClick = { onSelectCategory(category.id) },
                label = { Text(category.name) },
            )
        }
    }
}

@Composable
private fun AccountSelectorRow(
    selectedType: TransactionType,
    accounts: List<Account>,
    sourceAccountId: String,
    onSelectSourceAccount: (String) -> Unit,
    targetAccountId: String?,
    onSelectTargetAccount: (String) -> Unit,
) {
    val isTransfer = selectedType == TransactionType.TRANSFER || selectedType == TransactionType.CARD_PAYMENT
    val accountLabel = if (isTransfer) "From Account:" else "Account:"

    Text(accountLabel, style = MaterialTheme.typography.bodySmall)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(accounts) { account ->
            FilterChip(
                selected = sourceAccountId == account.id,
                onClick = { onSelectSourceAccount(account.id) },
                label = { Text(account.name) },
            )
        }
    }

    if (isTransfer) {
        Text("To Account:", style = MaterialTheme.typography.bodySmall)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(accounts.filter { it.id != sourceAccountId }) { account ->
                FilterChip(
                    selected = targetAccountId == account.id,
                    onClick = { onSelectTargetAccount(account.id) },
                    label = { Text(account.name) },
                )
            }
        }
    }
}
