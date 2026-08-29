package `in`.bankit.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionsScreen(
    transactions: List<Transaction>,
    categories: List<Category>,
    accounts: List<Account>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    selectedAccountId: String?,
    onSelectAccount: (String?) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAdjustTransaction: (Transaction) -> Unit = {},
    isMasked: Boolean,
    modifier: Modifier = Modifier,
) {
    var selectedTransactionForDetails by remember { mutableStateOf<Transaction?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TransactionFiltersHeader(
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            categories = categories,
            selectedCategoryId = selectedCategoryId,
            onSelectCategory = onSelectCategory,
            accounts = accounts,
            selectedAccountId = selectedAccountId,
            onSelectAccount = onSelectAccount,
        )

        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No transactions found",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        } else {
            GroupedTransactionList(
                transactions = transactions,
                categories = categories,
                isMasked = isMasked,
                onItemClick = { selectedTransactionForDetails = it },
            )
        }
    }

    selectedTransactionForDetails?.let { tx ->
        TransactionDetailsDialog(
            transaction = tx,
            categories = categories,
            isMasked = isMasked,
            onDismiss = { selectedTransactionForDetails = null },
            onAdjust = {
                onAdjustTransaction(tx)
                selectedTransactionForDetails = null
            },
            onDelete = {
                onDeleteTransaction(tx.id)
                selectedTransactionForDetails = null
            },
        )
    }
}

@Composable
private fun TransactionFiltersHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    accounts: List<Account>,
    selectedAccountId: String?,
    onSelectAccount: (String?) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search transactions...") },
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(categories) { category ->
                FilterChip(
                    selected = selectedCategoryId == category.id,
                    onClick = { onSelectCategory(category.id) },
                    label = { Text(category.name) },
                )
            }
        }

        if (accounts.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(accounts) { account ->
                    FilterChip(
                        selected = selectedAccountId == account.id,
                        onClick = { onSelectAccount(account.id) },
                        label = { Text(account.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupedTransactionList(
    transactions: List<Transaction>,
    categories: List<Category>,
    isMasked: Boolean,
    onItemClick: (Transaction) -> Unit,
) {
    val grouped =
        remember(transactions) {
            val format = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault())
            transactions.groupBy { format.format(Date(it.timestampEpochMillis)) }
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        grouped.forEach { (dateHeader, txsForDate) ->
            item(key = dateHeader) {
                Text(
                    text = dateHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
            }

            items(txsForDate, key = { it.id }) { transaction ->
                TransactionListItem(
                    transaction = transaction,
                    isMasked = isMasked,
                    modifier = Modifier.clickable { onItemClick(transaction) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun TransactionDetailsDialog(
    transaction: Transaction,
    categories: List<Category>,
    isMasked: Boolean,
    onDismiss: () -> Unit,
    onAdjust: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transaction Details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Description: ${transaction.description}", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Amount:")
                    CurrencyText(money = transaction.amount, isMasked = isMasked)
                }
                Text("Type: ${transaction.type.name.replace('_', ' ')}")

                if (transaction.status == TransactionStatus.RECONCILED) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.positive.copy(alpha = 0.15f),
                    ) {
                        Text(
                            "✓ Verified & Reconciled",
                            color = MaterialTheme.colorScheme.positive,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (transaction.splits.isNotEmpty()) {
                    Text("Split Breakdown:", fontWeight = FontWeight.SemiBold)
                    transaction.splits.forEach { split ->
                        val catName = categories.find { it.id == split.categoryId }?.name ?: "Uncategorized"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("• $catName", style = MaterialTheme.typography.bodySmall)
                            CurrencyText(money = split.amount, isMasked = isMasked, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (transaction.links.isNotEmpty()) {
                    Text("Linked Relationships:", fontWeight = FontWeight.SemiBold)
                    transaction.links.forEach { link ->
                        Text("• ${link.linkType.name.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }

                if (!transaction.notes.isNullOrEmpty()) {
                    Text("Notes: ${transaction.notes}")
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAdjust) {
                    Text("Refund / Reverse")
                }
                Button(onClick = onDelete) {
                    Text("Delete")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
