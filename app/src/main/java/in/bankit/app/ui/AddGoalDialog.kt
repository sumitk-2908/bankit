package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.Account
import `in`.bankit.core.money.MoneyParser

@Composable
fun AddGoalDialog(
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onSave: (name: String, targetAmountMinor: Long, targetDateEpochMillis: Long?, linkedAccountId: String?, notes: String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var targetAmountText by remember { mutableStateOf("") }
    var targetMonths by remember { mutableIntStateOf(6) }
    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val monthOptions = listOf(3, 6, 12, 24, 36)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Create Savings Goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Emergency Fund, New Laptop") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = targetAmountText,
                    onValueChange = { targetAmountText = it },
                    label = { Text("Target Amount (₹)") },
                    placeholder = { Text("e.g. 100000") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text("Target Timeline", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthOptions.forEach { months ->
                        FilterChip(
                            selected = targetMonths == months,
                            onClick = { targetMonths = months },
                            label = { Text(if (months < 12) "$months mos" else "${months / 12} yr") },
                        )
                    }
                }

                if (accounts.isNotEmpty()) {
                    Text("Track From Account (Optional)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("Manual Tracking") },
                        )
                        accounts.take(3).forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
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
                    if (name.isBlank()) {
                        errorMessage = "Please enter a goal name"
                        return@Button
                    }
                    val targetAmountMinor = MoneyParser.parseMinorUnits(targetAmountText)
                    if (targetAmountMinor == null || targetAmountMinor <= 0) {
                        errorMessage = "Please enter a valid positive target amount"
                        return@Button
                    }
                    val targetEpochMillis = System.currentTimeMillis() + (targetMonths * 30.44 * 24 * 60 * 60 * 1000).toLong()
                    onSave(name.trim(), targetAmountMinor, targetEpochMillis, selectedAccountId, notes.ifBlank { null })
                },
            ) {
                Text("Save Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
