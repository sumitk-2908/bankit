package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.RecoveryDrillResult
import kotlinx.coroutines.launch

@Composable
fun RecoveryDrillDialog(
    onDismiss: () -> Unit,
    onRunDrill: suspend (backupJson: String, passphrase: String) -> RecoveryDrillResult,
) {
    val scope = rememberCoroutineScope()
    var backupJson by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<RecoveryDrillResult?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Disaster Recovery Drill", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    "A recovery drill non-destructively tests whether an encrypted backup file can be " +
                        "decrypted and restored without modifying your current active ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                )

                OutlinedTextField(
                    value = backupJson,
                    onValueChange = { backupJson = it },
                    label = { Text("Backup Envelope JSON") },
                    placeholder = { Text("{\"version\":1,\"kdfParams\":...}") },
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    maxLines = 4,
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Recovery Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                result?.let { res ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = if (res.isSuccessful) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                if (res.isSuccessful) "✓ Recovery Drill Passed" else "⚠️ Recovery Drill Failed",
                                fontWeight = FontWeight.Bold,
                                color = if (res.isSuccessful) Color(0xFF2E7D32) else Color(0xFFC62828),
                            )
                            Text(
                                res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray,
                            )
                            if (res.isSuccessful) {
                                Text(
                                    "• Verified Accounts: ${res.accountCount}\n" +
                                        "• Verified Transactions: ${res.transactionCount}\n" +
                                        "• Budgets: ${res.budgetCount}\n" +
                                        "• Goals: ${res.goalCount}\n" +
                                        "• Schema Version: ${res.schemaVersion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            } else if (res.errorDetails != null) {
                                Text(
                                    "Error: ${res.errorDetails}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC62828),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isRunning) {
                CircularProgressIndicator(modifier = Modifier.height(24.dp), strokeWidth = 2.dp)
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            isRunning = true
                            try {
                                result = onRunDrill(backupJson, passphrase)
                            } finally {
                                isRunning = false
                            }
                        }
                    },
                    enabled = backupJson.isNotBlank() && passphrase.isNotBlank(),
                ) {
                    Text("Execute Drill")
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
