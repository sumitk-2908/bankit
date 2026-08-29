package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.Rule
import `in`.bankit.core.model.RuleAction
import `in`.bankit.core.model.RuleActionType
import `in`.bankit.core.model.RuleCondition
import `in`.bankit.core.model.RuleConditionType
import java.util.UUID

@Composable
fun RulesManagementDialog(
    rules: List<Rule>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSaveRule: (Rule) -> Unit,
    onDeleteRule: (String) -> Unit,
) {
    var showAddRuleForm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.85f),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            "Deterministic Categorization Rules",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Auto-assign category and merchant based on narration patterns",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                if (showAddRuleForm) {
                    AddRuleForm(
                        categories = categories,
                        onCancel = { showAddRuleForm = false },
                        onSave = { newRule ->
                            onSaveRule(newRule)
                            showAddRuleForm = false
                        },
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Active Rules (${rules.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Button(onClick = { showAddRuleForm = true }) {
                            Text("+ Add Rule")
                        }
                    }

                    if (rules.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No custom rules defined yet. Click '+ Add Rule' to create one.", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(rules) { rule ->
                                RuleCardItem(
                                    rule = rule,
                                    categories = categories,
                                    onToggle = { isChecked ->
                                        onSaveRule(rule.copy(isEnabled = isChecked))
                                    },
                                    onDelete = { onDeleteRule(rule.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCardItem(
    rule: Rule,
    categories: List<Category>,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(rule.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                rule.conditions.forEach { cond ->
                    Text(
                        text = "Condition: Description ${cond.type.name.replace("DESCRIPTION_", "").lowercase()} '${cond.value}'",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                }

                rule.actions.forEach { act ->
                    val actionDetail =
                        if (act.type == RuleActionType.SET_CATEGORY) {
                            val catName = categories.find { it.id == act.targetIdOrValue }?.name ?: act.targetIdOrValue
                            "Set Category -> $catName"
                        } else {
                            "Set Merchant -> ${act.targetIdOrValue}"
                        }
                    Text(
                        text = "Action: $actionDetail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRuleForm(
    categories: List<Category>,
    onCancel: () -> Unit,
    onSave: (Rule) -> Unit,
) {
    var ruleName by remember { mutableStateOf("") }
    var patternText by remember { mutableStateOf("") }
    var conditionType by remember { mutableStateOf(RuleConditionType.DESCRIPTION_CONTAINS) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Create New Rule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = ruleName,
            onValueChange = { ruleName = it },
            label = { Text("Rule Name (e.g. Swiggy Food Rule)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        OutlinedTextField(
            value = patternText,
            onValueChange = { patternText = it },
            label = { Text("Search Pattern (e.g. Swiggy, Zomato, Uber)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Text("Select Target Category:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)

        ExposedDropdownMenuBox(
            expanded = categoryDropdownExpanded,
            onExpandedChange = { categoryDropdownExpanded = !categoryDropdownExpanded },
        ) {
            val selectedCatName = categories.find { it.id == selectedCategoryId }?.name ?: "Select Category"
            OutlinedTextField(
                value = selectedCatName,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = categoryDropdownExpanded,
                onDismissRequest = { categoryDropdownExpanded = false },
            ) {
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.name) },
                        onClick = {
                            selectedCategoryId = cat.id
                            categoryDropdownExpanded = false
                        },
                    )
                }
            }
        }

        if (formError != null) {
            Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    if (ruleName.isBlank() || patternText.isBlank()) {
                        formError = "Please enter rule name and pattern"
                        return@Button
                    }
                    val newRule =
                        Rule(
                            id = "rule_${UUID.randomUUID()}",
                            name = ruleName.trim(),
                            priority = 10,
                            isEnabled = true,
                            conditions =
                                listOf(
                                    RuleCondition(type = conditionType, value = patternText.trim()),
                                ),
                            actions =
                                listOf(
                                    RuleAction(type = RuleActionType.SET_CATEGORY, targetIdOrValue = selectedCategoryId),
                                ),
                        )
                    onSave(newRule)
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Save Rule")
            }
        }
    }
}
