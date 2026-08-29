package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.money.MoneyParser

@Composable
fun RefundReversalDialog(
    transaction: Transaction,
    accounts: List<Account>,
    isMasked: Boolean,
    onDismiss: () -> Unit,
    onRecordRefund: (refundAmountMinor: Long, description: String, targetAccountId: String, notes: String?) -> Unit,
    onRecordReversal: (reason: String?) -> Unit,
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Record Refund", "Reverse Transaction")

    var refundAmountText by remember { mutableStateOf(transaction.amount.minorUnits.let { "%.2f".format(it / 100.0) }) }
    var refundDescription by remember { mutableStateOf("Refund for ${transaction.description}") }
    var selectedAccountId by remember { mutableStateOf(transaction.legs.firstOrNull()?.accountId ?: accounts.firstOrNull()?.id ?: "") }
    var refundNotes by remember { mutableStateOf("") }
    var reversalReason by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Adjust Transaction", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(transaction.description, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Original Amount:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            CurrencyText(money = transaction.amount, isMasked = isMasked)
                        }
                    }
                }

                TabRow(selectedTabIndex = selectedTabIndex) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }

                if (selectedTabIndex == 0) {
                    // Refund Tab
                    OutlinedTextField(
                        value = refundAmountText,
                        onValueChange = { refundAmountText = it },
                        label = { Text("Refund Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )

                    OutlinedTextField(
                        value = refundDescription,
                        onValueChange = { refundDescription = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )

                    Text("Deposit Refund To Account", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        accounts.take(3).forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = refundNotes,
                        onValueChange = { refundNotes = it },
                        label = { Text("Notes (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    // Reversal Tab
                    Text(
                        "Reversing this transaction creates an opposing compensating transaction linked to the original, preserving the audit history while restoring balances.",
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    OutlinedTextField(
                        value = reversalReason,
                        onValueChange = { reversalReason = it },
                        label = { Text("Reversal Reason (Optional)") },
                        placeholder = { Text("e.g. Duplicate charge cancelled by bank") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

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
            if (selectedTabIndex == 0) {
                Button(
                    onClick = {
                        val parsed = MoneyParser.parseMinorUnits(refundAmountText)
                        if (parsed == null || parsed <= 0) {
                            errorMessage = "Please enter a valid refund amount"
                            return@Button
                        }
                        if (parsed > transaction.amount.minorUnits) {
                            errorMessage = "Refund amount cannot exceed original amount"
                            return@Button
                        }
                        if (selectedAccountId.isBlank()) {
                            errorMessage = "Please select a target account"
                            return@Button
                        }
                        onRecordRefund(parsed, refundDescription, selectedAccountId, refundNotes.ifBlank { null })
                    },
                ) {
                    Text("Record Refund")
                }
            } else {
                Button(
                    onClick = {
                        onRecordReversal(reversalReason.ifBlank { null })
                    },
                ) {
                    Text("Confirm Reversal")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
