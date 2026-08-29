package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.model.SubscriptionBillingCycle
import `in`.bankit.core.money.MoneyParser
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSubscriptionDialog(
    subscription: Subscription? = null,
    accounts: List<Account>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        amountMinor: Long,
        currency: CurrencyCode,
        cycle: SubscriptionBillingCycle,
        nextRenewalDate: Long,
        categoryId: String?,
        merchantId: String?,
        accountId: String?,
        reminderDays: Int,
        notes: String?,
    ) -> Unit,
) {
    var name by remember { mutableStateOf(subscription?.name ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (subscription != null) (subscription.amount.minorUnits / 100.0).toString() else "",
        )
    }
    var selectedCycle by remember { mutableStateOf(subscription?.billingCycle ?: SubscriptionBillingCycle.MONTHLY) }
    var selectedCategoryId by remember { mutableStateOf(subscription?.categoryId) }
    var selectedAccountId by remember { mutableStateOf(subscription?.accountId) }
    var reminderDays by remember { mutableIntStateOf(subscription?.reminderDaysBefore ?: 2) }
    var notes by remember { mutableStateOf(subscription?.notes ?: "") }

    var cycleExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var accountExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (subscription == null) "Add Subscription / Bill" else "Edit Subscription",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service / Merchant Name") },
                    placeholder = { Text("e.g. Netflix, Spotify, Broadband") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    placeholder = { Text("e.g. 649") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                // Billing Cycle Dropdown
                ExposedDropdownMenuBox(
                    expanded = cycleExpanded,
                    onExpandedChange = { cycleExpanded = !cycleExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedCycle.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Billing Cycle") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cycleExpanded) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = cycleExpanded,
                        onDismissRequest = { cycleExpanded = false },
                    ) {
                        SubscriptionBillingCycle.entries.forEach { cycle ->
                            DropdownMenuItem(
                                text = { Text(cycle.name) },
                                onClick = {
                                    selectedCycle = cycle
                                    cycleExpanded = false
                                },
                            )
                        }
                    }
                }

                // Category Dropdown
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded },
                ) {
                    val currentCatName = categories.find { it.id == selectedCategoryId }?.name ?: "Select Category (Optional)"
                    OutlinedTextField(
                        value = currentCatName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    categoryExpanded = false
                                },
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (name.isBlank()) {
                            errorMessage = "Please enter service name"
                            return@Button
                        }
                        val minorUnits = MoneyParser.parseMinorUnits(amountText)
                        if (minorUnits == null || minorUnits <= 0) {
                            errorMessage = "Please enter a valid positive amount"
                            return@Button
                        }

                        val calendar = Calendar.getInstance()
                        when (selectedCycle) {
                            SubscriptionBillingCycle.WEEKLY -> calendar.add(Calendar.DAY_OF_YEAR, 7)
                            SubscriptionBillingCycle.MONTHLY -> calendar.add(Calendar.MONTH, 1)
                            SubscriptionBillingCycle.QUARTERLY -> calendar.add(Calendar.MONTH, 3)
                            SubscriptionBillingCycle.YEARLY -> calendar.add(Calendar.YEAR, 1)
                        }
                        val nextRenewal = subscription?.nextRenewalDateEpochMillis ?: calendar.timeInMillis

                        onSave(
                            subscription?.id,
                            name.trim(),
                            minorUnits,
                            CurrencyCode.INR,
                            selectedCycle,
                            nextRenewal,
                            selectedCategoryId,
                            null,
                            selectedAccountId,
                            reminderDays,
                            notes.ifBlank { null },
                        )
                    }) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
