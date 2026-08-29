package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.AccountType

@Composable
fun AddAccountDialog(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: AccountType,
        openingBalanceMinor: Long,
        institutionName: String?,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(AccountType.SAVINGS) }
    var openingBalanceText by remember { mutableStateOf("") }
    var institutionName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Account") },
        text = {
            AddAccountForm(
                name = name,
                onNameChange = { name = it },
                selectedType = selectedType,
                onTypeChange = { selectedType = it },
                openingBalanceText = openingBalanceText,
                onOpeningBalanceChange = { openingBalanceText = it },
                institutionName = institutionName,
                onInstitutionNameChange = { institutionName = it },
                errorMessage = errorMessage,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "Account name is required"
                        return@Button
                    }
                    val balanceDouble = openingBalanceText.toDoubleOrNull() ?: 0.0
                    val balanceMinor = (balanceDouble * 100).toLong()
                    val inst = institutionName.takeIf { it.isNotBlank() }?.trim()
                    onSave(name.trim(), selectedType, balanceMinor, inst)
                },
            ) {
                Text("Create Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun AddAccountForm(
    name: String,
    onNameChange: (String) -> Unit,
    selectedType: AccountType,
    onTypeChange: (AccountType) -> Unit,
    openingBalanceText: String,
    onOpeningBalanceChange: (String) -> Unit,
    institutionName: String,
    onInstitutionNameChange: (String) -> Unit,
    errorMessage: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Account Name") },
            placeholder = { Text("e.g. HDFC Salary, Cash Wallet") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Account Type:", style = MaterialTheme.typography.bodySmall)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(AccountType.values()) { type ->
                val label =
                    type.name
                        .replace('_', ' ')
                        .lowercase()
                        .replaceFirstChar { it.uppercase() }
                FilterChip(
                    selected = selectedType == type,
                    onClick = { onTypeChange(type) },
                    label = { Text(label) },
                )
            }
        }

        OutlinedTextField(
            value = openingBalanceText,
            onValueChange = onOpeningBalanceChange,
            label = { Text("Opening Balance (₹)") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = institutionName,
            onValueChange = onInstitutionNameChange,
            label = { Text("Bank / Institution (Optional)") },
            placeholder = { Text("e.g. SBI, ICICI, Paytm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
