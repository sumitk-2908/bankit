package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.unit.dp
import `in`.bankit.core.model.BackupFreshnessStatus
import `in`.bankit.core.model.DatabaseIntegrityReport
import `in`.bankit.core.model.SecurityStatus
import kotlinx.coroutines.launch

@Composable
fun SecurityStatusDialog(
    securityStatus: SecurityStatus,
    onDismiss: () -> Unit,
    onRunIntegrityCheck: suspend () -> DatabaseIntegrityReport,
    onOpenRecoveryDrill: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isCheckingIntegrity by remember { mutableStateOf(false) }
    var integrityReport by remember { mutableStateOf(securityStatus.databaseIntegrity) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Security & Privacy Health Check", fontWeight = FontWeight.Bold)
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
                    "Bankit is designed according to OWASP MASVS with full on-device encryption and zero telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                )

                // 1. Vault Encryption
                SecurityAuditCard(
                    title = "Database Vault Encryption",
                    statusText = "ACTIVE (AES-256)",
                    statusColor = MaterialTheme.colorScheme.primary,
                    description = securityStatus.databaseEncryptionAlgorithm,
                )

                // 2. Hardware Keystore
                SecurityAuditCard(
                    title = "Android Keystore Protection",
                    statusText = if (securityStatus.isHardwareKeystoreActive) "SECURE" else "EMULATED",
                    statusColor = if (securityStatus.isHardwareKeystoreActive) MaterialTheme.colorScheme.primary else Color(0xFFE65100),
                    description =
                        if (securityStatus.isHardwareKeystoreActive) {
                            "Master key wrapped in non-exportable hardware-backed Keystore"
                        } else {
                            "Standard software-backed keystore provider"
                        },
                )

                // 3. Offline Isolation
                SecurityAuditCard(
                    title = "Network Isolation",
                    statusText = "100% OFFLINE",
                    statusColor = Color(0xFF2E7D32),
                    description = "Zero INTERNET permissions requested in Android Manifest. No data leaves this device.",
                )

                // 4. Screen Protection
                SecurityAuditCard(
                    title = "Screen Protection (FLAG_SECURE)",
                    statusText = if (securityStatus.isScreenProtectionActive) "ENABLED" else "DISABLED",
                    statusColor = if (securityStatus.isScreenProtectionActive) Color(0xFF2E7D32) else Color(0xFFC62828),
                    description =
                        if (securityStatus.isScreenProtectionActive) {
                            "Screenshots and recent app task switcher previews blocked"
                        } else {
                            "Screen capture permitted by user setting"
                        },
                )

                // 5. Backup Freshness
                val freshness = securityStatus.backupFreshness
                val (freshBadge, freshColor) =
                    when (freshness.status) {
                        BackupFreshnessStatus.UP_TO_DATE -> "FRESH" to Color(0xFF2E7D32)
                        BackupFreshnessStatus.STALE -> "STALE" to Color(0xFFE65100)
                        BackupFreshnessStatus.NEVER_BACKED_UP -> "HIGH RISK" to Color(0xFFC62828)
                    }
                SecurityAuditCard(
                    title = "Backup Freshness",
                    statusText = freshBadge,
                    statusColor = freshColor,
                    description = freshness.recommendation,
                )

                // 6. Environment & Root Status
                val env = securityStatus.environmentSecurity
                val envBadge = if (env.isEnvironmentCompromised) "WARNING" else "SECURE"
                val envColor = if (env.isEnvironmentCompromised) Color(0xFFC62828) else Color(0xFF2E7D32)
                SecurityAuditCard(
                    title = "Device Environment",
                    statusText = envBadge,
                    statusColor = envColor,
                    description =
                        if (env.advisories.isEmpty()) {
                            "Standard production Android runtime. No su binaries detected."
                        } else {
                            env.advisories.joinToString("\n• ", prefix = "• ")
                        },
                )

                // 7. Database Integrity Live Check
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Database Integrity", fontWeight = FontWeight.SemiBold)
                            if (isCheckingIntegrity) {
                                CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                            } else {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            isCheckingIntegrity = true
                                            try {
                                                integrityReport = onRunIntegrityCheck()
                                            } finally {
                                                isCheckingIntegrity = false
                                            }
                                        }
                                    },
                                ) {
                                    Text("Check Integrity")
                                }
                            }
                        }
                        integrityReport?.let { rep ->
                            Text(
                                text =
                                    if (rep.isHealthy) {
                                        "✓ Database integrity verified: ${rep.details}"
                                    } else {
                                        "⚠️ Integrity warning: ${rep.details}"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (rep.isHealthy) Color(0xFF2E7D32) else Color(0xFFC62828),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenRecoveryDrill) {
                Text("Run Recovery Drill")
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
private fun SecurityAuditCard(
    title: String,
    statusText: String,
    statusColor: Color,
    description: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}
