package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.BackupFreshnessStatus
import `in`.bankit.core.model.DatabaseIntegrityReport
import `in`.bankit.core.model.PrivacySettings
import `in`.bankit.core.model.RecoveryDrillResult
import `in`.bankit.core.model.RescuePayload
import `in`.bankit.core.model.SecurityStatus
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    securityStatus: SecurityStatus,
    privacySettings: PrivacySettings,
    onLockClick: () -> Unit,
    onResetVault: () -> Unit,
    onExportBackup: suspend (passphrase: String) -> String,
    onRestoreBackup: suspend (backupJson: String, passphrase: String) -> Result<Unit>,
    onOpenImportWizard: () -> Unit,
    onOpenImportHistory: () -> Unit,
    onOpenRules: () -> Unit,
    onSimulateNotification: (packageName: String, title: String, text: String) -> Unit,
    onUpdatePrivacySettings: (PrivacySettings) -> Unit,
    onRunIntegrityCheck: suspend () -> DatabaseIntegrityReport,
    onRunRecoveryDrill: suspend (backupJson: String, passphrase: String) -> RecoveryDrillResult,
    onExportCsvSanitized: suspend () -> String,
    onExportJsonPlaintext: suspend () -> String,
    onAttemptSalvageExport: suspend () -> Result<RescuePayload>,
    modifier: Modifier = Modifier,
    onOpenExternalIntegrations: () -> Unit = {},
) {
    var showExportDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSimulatorDialog by remember { mutableStateOf(false) }
    var showSecurityStatusDialog by remember { mutableStateOf(false) }
    var showRecoveryDrillDialog by remember { mutableStateOf(false) }
    var showPrivacySettingsDialog by remember { mutableStateOf(false) }
    var showExportDataDialog by remember { mutableStateOf(false) }
    var showCorruptionRescueDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text("Settings & Security", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        item {
            SecurityCard(
                securityStatus = securityStatus,
                onLockClick = onLockClick,
                onViewSecurityAudit = { showSecurityStatusDialog = true },
                onOpenPrivacySettings = { showPrivacySettingsDialog = true },
            )
        }

        item {
            BackupCard(
                securityStatus = securityStatus,
                onOpenExport = { showExportDialog = true },
                onOpenRestore = { showRestoreDialog = true },
                onOpenDrill = { showRecoveryDrillDialog = true },
                onOpenDataExport = { showExportDataDialog = true },
            )
        }

        item {
            IngestionCard(
                onOpenImport = onOpenImportWizard,
                onOpenHistory = onOpenImportHistory,
                onOpenRules = onOpenRules,
            )
        }

        item {
            NotificationIngestionCard(
                onOpenSimulator = { showSimulatorDialog = true },
            )
        }

        item {
            ExternalIntegrationsCard(
                onOpen = onOpenExternalIntegrations,
            )
        }

        item {
            DangerZoneCard(
                onOpenReset = { showResetDialog = true },
                onOpenRescue = { showCorruptionRescueDialog = true },
            )
        }

        item {
            AboutBankitCard(
                onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
            )
        }
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
    }

    if (showSecurityStatusDialog) {
        SecurityStatusDialog(
            securityStatus = securityStatus,
            onDismiss = { showSecurityStatusDialog = false },
            onRunIntegrityCheck = onRunIntegrityCheck,
            onOpenRecoveryDrill = {
                showSecurityStatusDialog = false
                showRecoveryDrillDialog = true
            },
        )
    }

    if (showRecoveryDrillDialog) {
        RecoveryDrillDialog(
            onDismiss = { showRecoveryDrillDialog = false },
            onRunDrill = onRunRecoveryDrill,
        )
    }

    if (showPrivacySettingsDialog) {
        PrivacySettingsDialog(
            settings = privacySettings,
            onDismiss = { showPrivacySettingsDialog = false },
            onSaveSettings = onUpdatePrivacySettings,
        )
    }

    if (showExportDataDialog) {
        ExportDataDialog(
            onDismiss = { showExportDataDialog = false },
            onGenerateCsv = onExportCsvSanitized,
            onGenerateJson = onExportJsonPlaintext,
        )
    }

    if (showCorruptionRescueDialog) {
        CorruptionRescueDialog(
            onDismiss = { showCorruptionRescueDialog = false },
            onRunIntegrityCheck = onRunIntegrityCheck,
            onAttemptSalvageExport = onAttemptSalvageExport,
            onOpenRestoreBackup = { showRestoreDialog = true },
            onResetVault = onResetVault,
        )
    }

    if (showSimulatorDialog) {
        NotificationSimulatorDialog(
            onDismiss = { showSimulatorDialog = false },
            onSimulate = onSimulateNotification,
        )
    }

    if (showExportDialog) {
        ExportBackupDialog(
            onDismiss = { showExportDialog = false },
            onExportBackup = onExportBackup,
        )
    }

    if (showRestoreDialog) {
        RestoreBackupDialog(
            onDismiss = { showRestoreDialog = false },
            onRestoreBackup = onRestoreBackup,
        )
    }

    if (showResetDialog) {
        ResetVaultDialog(
            onDismiss = { showResetDialog = false },
            onConfirmReset = onResetVault,
        )
    }
}

@Composable
private fun SecurityCard(
    securityStatus: SecurityStatus,
    onLockClick: () -> Unit,
    onViewSecurityAudit: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Security & Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF2E7D32).copy(alpha = 0.15f),
                ) {
                    Text(
                        "MASVS READY",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32),
                    )
                }
            }

            StatusRow(
                title = "Screen Protection (FLAG_SECURE)",
                subtitle = "Prevents screenshots & recent-task capture",
                badge = if (securityStatus.isScreenProtectionActive) "ACTIVE" else "OFF",
            )

            StatusRow(
                title = "Zero Network Access",
                subtitle = "No internet permissions requested",
                badge = "OFFLINE",
            )

            val envStatus = securityStatus.environmentSecurity
            StatusRow(
                title = "Device Environment",
                subtitle =
                    if (envStatus.isEnvironmentCompromised) {
                        "Compromised environment detected"
                    } else {
                        "Standard Android security environment"
                    },
                badge = if (envStatus.isEnvironmentCompromised) "WARNING" else "SECURE",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onViewSecurityAudit, modifier = Modifier.weight(1f)) {
                    Text("Security Audit")
                }
                OutlinedButton(onClick = onOpenPrivacySettings, modifier = Modifier.weight(1f)) {
                    Text("Privacy & Lock")
                }
            }

            Button(onClick = onLockClick, modifier = Modifier.fillMaxWidth()) {
                Text("Lock Vault Now")
            }
        }
    }
}

@Composable
private fun StatusRow(
    title: String,
    subtitle: String,
    badge: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                badge,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun BackupCard(
    securityStatus: SecurityStatus,
    onOpenExport: () -> Unit,
    onOpenRestore: () -> Unit,
    onOpenDrill: () -> Unit,
    onOpenDataExport: () -> Unit,
) {
    val freshness = securityStatus.backupFreshness
    val (badgeText, badgeColor) =
        when (freshness.status) {
            BackupFreshnessStatus.UP_TO_DATE -> "FRESH" to Color(0xFF2E7D32)
            BackupFreshnessStatus.STALE -> "STALE (>7d)" to Color(0xFFE65100)
            BackupFreshnessStatus.NEVER_BACKED_UP -> "NEVER BACKED UP" to Color(0xFFC62828)
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Encrypted Backup & Recovery",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.15f),
                ) {
                    Text(
                        badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                    )
                }
            }

            Text(
                freshness.recommendation,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onOpenExport, modifier = Modifier.weight(1f)) {
                    Text("Export Backup")
                }
                OutlinedButton(onClick = onOpenRestore, modifier = Modifier.weight(1f)) {
                    Text("Restore Backup")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onOpenDrill, modifier = Modifier.weight(1f)) {
                    Text("Recovery Drill")
                }
                OutlinedButton(onClick = onOpenDataExport, modifier = Modifier.weight(1f)) {
                    Text("Export CSV / JSON")
                }
            }
        }
    }
}

@Composable
private fun IngestionCard(
    onOpenImport: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRules: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Statement & Ingestion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Import CSV bank statements with automatic column mapping, duplicate detection, and automated categorization rules.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(onClick = onOpenImport, modifier = Modifier.weight(1f)) {
                    Text("Import CSV")
                }
                OutlinedButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                    Text("Import History")
                }
            }

            OutlinedButton(onClick = onOpenRules, modifier = Modifier.fillMaxWidth()) {
                Text("Manage Rules")
            }
        }
    }
}

@Composable
private fun NotificationIngestionCard(onOpenSimulator: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notification Listener", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        "OPT-IN",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(
                "Locally extracts transaction amounts, counterparties, and reference numbers from supported banking app alerts. " +
                    "OTPs and promo messages are discarded immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )

            OutlinedButton(onClick = onOpenSimulator, modifier = Modifier.fillMaxWidth()) {
                Text("Test / Simulate Notification")
            }
        }
    }
}

@Composable
private fun ExternalIntegrationsCard(onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("External Integrations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        "SANDBOX PREVIEW",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            Text(
                "Simulated on-device Account Aggregator consent lifecycles and Zero-Knowledge E2EE multi-device sync. " +
                    "Bankit operates 100% offline with zero remote network permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )

            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Text("Open Integrations & Sync Hub")
            }
        }
    }
}

@Composable
private fun DangerZoneCard(
    onOpenReset: () -> Unit,
    onOpenRescue: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Danger Zone & Recovery",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Perform database rescue drills, unencrypted salvage exports, or permanently wipe the local database " +
                    "and cryptographic keys.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onOpenRescue, modifier = Modifier.weight(1f)) {
                    Text("Rescue Flow")
                }
                Button(
                    onClick = onOpenReset,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Wipe Vault")
                }
            }
        }
    }
}

@Composable
private fun AboutBankitCard(onOpenPrivacyPolicy: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("About Bankit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "v0.1.0-alpha01",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "Android-first, local-first personal finance application with zero cloud telemetry and hardware-backed encryption.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )
            OutlinedButton(
                onClick = onOpenPrivacyPolicy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("View Privacy Policy & Offline Guarantees")
            }
        }
    }
}

@Composable
private fun ExportBackupDialog(
    onDismiss: () -> Unit,
    onExportBackup: suspend (passphrase: String) -> String,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var exportedJson by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Encrypted Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Your backup will be encrypted with AES-256-GCM using your recovery passphrase. Store this passphrase safely; " +
                        "nobody can recover it for you.",
                    style = MaterialTheme.typography.bodySmall,
                )

                if (exportedJson == null) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Recovery Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirm Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                } else {
                    OutlinedTextField(
                        value = exportedJson.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Backup Envelope (Encrypted)") },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        maxLines = 8,
                    )
                    Text("✓ Backup created successfully. Copy and store this payload securely.", color = Color(0xFF2E7D32))
                }

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (exportedJson == null) {
                Button(
                    onClick = {
                        if (passphrase.length < 8) {
                            errorMsg = "Passphrase must be at least 8 characters"
                            return@Button
                        }
                        if (passphrase != confirmPassphrase) {
                            errorMsg = "Passphrases do not match"
                            return@Button
                        }
                        errorMsg = null
                        isExporting = true
                        scope.launch {
                            try {
                                exportedJson = onExportBackup(passphrase)
                            } catch (e: Exception) {
                                errorMsg = e.message ?: "Export failed"
                            } finally {
                                isExporting = false
                            }
                        }
                    },
                    enabled = !isExporting,
                ) {
                    Text("Export")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Done")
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

@Composable
fun RestoreBackupDialog(
    onDismiss: () -> Unit,
    onRestoreBackup: suspend (backupJson: String, passphrase: String) -> Result<Unit>,
) {
    var backupJson by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var isRestoring by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore Encrypted Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Restoring will overwrite your current active ledger with the contents of the backup. Ensure you have " +
                        "the correct recovery passphrase.",
                    style = MaterialTheme.typography.bodySmall,
                )

                OutlinedTextField(
                    value = backupJson,
                    onValueChange = { backupJson = it },
                    label = { Text("Backup Envelope JSON") },
                    modifier = Modifier.fillMaxWidth().height(120.dp),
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

                if (success) {
                    Text("✓ Backup restored successfully!", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                }

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (!success) {
                Button(
                    onClick = {
                        if (backupJson.isBlank() || passphrase.isBlank()) {
                            errorMsg = "Both fields are required"
                            return@Button
                        }
                        errorMsg = null
                        isRestoring = true
                        scope.launch {
                            val res = onRestoreBackup(backupJson, passphrase)
                            isRestoring = false
                            if (res.isSuccess) {
                                success = true
                            } else {
                                errorMsg = res.exceptionOrNull()?.message ?: "Invalid passphrase or corrupted backup"
                            }
                        }
                    },
                    enabled = !isRestoring,
                ) {
                    Text("Restore")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Done")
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

@Composable
private fun ResetVaultDialog(
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Permanently Delete Vault?", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "This action cannot be undone. All your financial accounts, transactions, and hardware keys will be " +
                    "permanently deleted from this device.",
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirmReset()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Delete Everything")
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
private fun NotificationSimulatorDialog(
    onDismiss: () -> Unit,
    onSimulate: (packageName: String, title: String, text: String) -> Unit,
) {
    var selectedPackage by remember { mutableStateOf("com.google.android.apps.nbu.paisa.user") }
    var title by remember { mutableStateOf("Paid ₹450 to Swiggy") }
    var text by remember { mutableStateOf("UPI Ref 328912389123 via HDFC Bank A/c XX1234") }
    var simulatedSuccess by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Simulate Financial Notification") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Simulate an incoming Android notification from a banking/UPI app to test local extraction and categorization.",
                    style = MaterialTheme.typography.bodySmall,
                )

                OutlinedTextField(
                    value = selectedPackage,
                    onValueChange = { selectedPackage = it },
                    label = { Text("Package Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notification Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Notification Body") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (simulatedSuccess) {
                    Text("✓ Notification processed and queued locally.", color = Color(0xFF2E7D32))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSimulate(selectedPackage, title, text)
                    simulatedSuccess = true
                },
            ) {
                Text("Simulate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
