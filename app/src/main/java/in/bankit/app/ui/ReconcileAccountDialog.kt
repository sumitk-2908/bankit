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
import androidx.compose.material3.MaterialTheme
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
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Money
import `in`.bankit.core.money.MoneyParser

@Composable
fun ReconcileAccountDialog(
    account: Account,
    isMasked: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (statementBalanceMinor: Long, statementEpochMillis: Long, notes: String?) -> Unit,
) {
    var statementBalanceText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedBalanceMinor = MoneyParser.parseMinorUnits(statementBalanceText)
    val discrepancyMinor =
        if (parsedBalanceMinor != null) {
            account.currentBalance.minorUnits - parsedBalanceMinor
        } else {
            null
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Reconcile Account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Current Ledger Balance:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            CurrencyText(money = account.currentBalance, isMasked = isMasked)
                        }
                    }
                }

                OutlinedTextField(
                    value = statementBalanceText,
                    onValueChange = { statementBalanceText = it },
                    label = { Text("Statement Ending Balance (₹)") },
                    placeholder = { Text("e.g. 48500.50") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                if (discrepancyMinor != null) {
                    val isExactMatch = discrepancyMinor == 0L
                    val statusColor = if (isExactMatch) MaterialTheme.colorScheme.positive else MaterialTheme.colorScheme.negative
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isExactMatch) "✓ Perfectly Balanced" else "⚠️ Discrepancy Detected",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                            )
                            if (!isExactMatch) {
                                val diffMoney = Money(kotlin.math.abs(discrepancyMinor), account.currency)
                                val directionText = if (discrepancyMinor > 0) "Ledger is higher by" else "Statement is higher by"
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$directionText ", style = MaterialTheme.typography.bodySmall)
                                    CurrencyText(money = diffMoney, isMasked = isMasked, color = statusColor)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reconciliation Notes (Optional)") },
                    placeholder = { Text("e.g. Verified against August 2026 PDF statement") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    "Reconciling logs an encrypted balance snapshot and marks previous transactions on this account as verified.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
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
                    if (parsedBalanceMinor == null) {
                        errorMessage = "Please enter a valid statement balance"
                        return@Button
                    }
                    onConfirm(parsedBalanceMinor, System.currentTimeMillis(), notes.ifBlank { null })
                },
            ) {
                Text("Reconcile & Save Snapshot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
