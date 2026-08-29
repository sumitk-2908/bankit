package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import `in`.bankit.core.model.AutoLockTimeout
import `in`.bankit.core.model.PrivacySettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsDialog(
    settings: PrivacySettings,
    onDismiss: () -> Unit,
    onSaveSettings: (PrivacySettings) -> Unit,
) {
    var autoLockTimeout by remember { mutableStateOf(settings.autoLockTimeout) }
    var screenProtection by remember { mutableStateOf(settings.isScreenProtectionEnabled) }
    var clipboardGuard by remember { mutableStateOf(settings.isClipboardGuardEnabled) }
    var showScreenProtectionWarning by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var expandedTimeoutMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Privacy & Lock Controls", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Auto-Lock Inactivity
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Auto-Lock Inactivity Timeout", fontWeight = FontWeight.SemiBold)
                    ExposedDropdownMenuBox(
                        expanded = expandedTimeoutMenu,
                        onExpandedChange = { expandedTimeoutMenu = !expandedTimeoutMenu },
                    ) {
                        OutlinedTextField(
                            value = autoLockTimeout.label,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTimeoutMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = expandedTimeoutMenu,
                            onDismissRequest = { expandedTimeoutMenu = false },
                        ) {
                            AutoLockTimeout.values().forEach { timeout ->
                                DropdownMenuItem(
                                    text = { Text(timeout.label) },
                                    onClick = {
                                        autoLockTimeout = timeout
                                        expandedTimeoutMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Text(
                        "Vault automatically locks when Bankit is sent to background or inactive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                }

                // Screen Protection (FLAG_SECURE)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Screen Protection", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Prevents screenshots and obscures app switcher preview.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray,
                                )
                            }
                            Switch(
                                checked = screenProtection,
                                onCheckedChange = { checked ->
                                    if (!checked) {
                                        showScreenProtectionWarning = true
                                    } else {
                                        screenProtection = true
                                    }
                                },
                            )
                        }
                    }
                }

                // Clipboard Guard
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Clipboard Guard", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Marks copied financial values as sensitive so third-party keyboards/apps do not persist them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray,
                                )
                            }
                            Switch(
                                checked = clipboardGuard,
                                onCheckedChange = { clipboardGuard = it },
                            )
                        }
                    }
                }

                // Privacy Policy Link
                OutlinedButton(
                    onClick = { showPrivacyPolicyDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Read Offline Privacy Policy")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveSettings(
                        PrivacySettings(
                            autoLockTimeout = autoLockTimeout,
                            isScreenProtectionEnabled = screenProtection,
                            isClipboardGuardEnabled = clipboardGuard,
                        ),
                    )
                    onDismiss()
                },
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )

    if (showScreenProtectionWarning) {
        AlertDialog(
            onDismissRequest = { showScreenProtectionWarning = false },
            title = { Text("Disable Screen Protection?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            text = {
                Text(
                    "Disabling screen protection allows screenshots, video recordings, and other apps or " +
                        "Android task switchers to capture visible financial data.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        screenProtection = false
                        showScreenProtectionWarning = false
                    },
                ) {
                    Text("Disable Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScreenProtectionWarning = false }) {
                    Text("Keep Protected")
                }
            },
        )
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
    }
}

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Bankit Privacy Policy", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Your financial data belongs exclusively to you.",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                Text("1. Zero Cloud & Zero Telemetry", fontWeight = FontWeight.Bold)
                Text(
                    "• 100% Offline: Bankit operates purely on your device.\n" +
                        "• Zero Servers: No user accounts, cloud sync servers, or analytics endpoints.\n" +
                        "• Zero Trackers: No advertising SDKs, profiling, or telemetry libraries.",
                    style = MaterialTheme.typography.bodySmall,
                )

                Text("2. On-Device Local Processing", fontWeight = FontWeight.Bold)
                Text(
                    "• SQLCipher AES-256: All records are encrypted at rest with hardware Keystore protection.\n" +
                        "• In-Memory Notification Parsing: Local transaction detection with immediate OTP discarding.\n" +
                        "• Offline CSV Parsing: Statements never leave your device.",
                    style = MaterialTheme.typography.bodySmall,
                )

                Text("3. Permissions & Network Invariant", fontWeight = FontWeight.Bold)
                Text(
                    "• android.permission.INTERNET is strictly NOT REQUESTED.\n" +
                        "• Biometric / Fingerprint used purely for local vault unlocking.\n" +
                        "• Notification Listener is optional and runs 100% on-device.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
