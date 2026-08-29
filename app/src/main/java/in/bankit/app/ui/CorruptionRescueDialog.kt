package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.DatabaseIntegrityReport
import `in`.bankit.core.model.RescuePayload
import kotlinx.coroutines.launch

@Composable
fun CorruptionRescueDialog(
    onDismiss: () -> Unit,
    onRunIntegrityCheck: suspend () -> DatabaseIntegrityReport,
    onAttemptSalvageExport: suspend () -> Result<RescuePayload>,
    onOpenRestoreBackup: () -> Unit,
    onResetVault: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var integrityResult by remember { mutableStateOf<DatabaseIntegrityReport?>(null) }
    var salvageDump by remember { mutableStateOf<String?>(null) }
    var salvageError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Vault Recovery & Emergency Rescue", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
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
                    "If the encrypted vault suffers SQLite corruption, key invalidation, or unexpected errors, " +
                        "use these emergency rescue tools to inspect or salvage records.",
                    style = MaterialTheme.typography.bodySmall,
                )

                // 1. Run Integrity Check
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("1. Database Integrity Verification", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    try {
                                        integrityResult = onRunIntegrityCheck()
                                    } finally {
                                        isBusy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Run PRAGMA integrity_check")
                        }
                        integrityResult?.let { rep ->
                            Text(
                                if (rep.isHealthy) "✓ Status: Healthy (${rep.details})" else "⚠️ Status: Corrupted (${rep.details})",
                                color = if (rep.isHealthy) Color(0xFF2E7D32) else Color(0xFFC62828),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // 2. Read-Only Salvage Export
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("2. Read-Only Salvage Dump", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Attempts to read intact tables and produce an unencrypted JSON rescue dump.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    try {
                                        val res = onAttemptSalvageExport()
                                        if (res.isSuccess) {
                                            val payload = res.getOrThrow()
                                            salvageDump =
                                                "Salvaged: ${payload.accounts.size} accounts, " +
                                                "${payload.transactions.size} transactions, ${payload.budgets.size} budgets."
                                            salvageError = null
                                        } else {
                                            salvageError = res.exceptionOrNull()?.message ?: "Salvage failed"
                                            salvageDump = null
                                        }
                                    } finally {
                                        isBusy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Execute Read-Only Salvage")
                        }
                        salvageDump?.let { dump ->
                            Text(
                                "✓ $dump",
                                color = Color(0xFF2E7D32),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        salvageError?.let { err ->
                            Text("⚠️ $err", color = Color(0xFFC62828), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // 3. Restore Backup
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("3. Restore From Encrypted Backup", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenRestoreBackup()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open Backup Restore Flow")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onResetVault()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Wipe & Reset Vault")
            }
        },
    )
}
