package `in`.bankit.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.bankit.app.MainViewModel
import `in`.bankit.core.model.ConflictResolutionChoice
import `in`.bankit.core.model.ConsentArtifact
import `in`.bankit.core.model.ConsentStatus
import `in`.bankit.core.model.DeviceTrustState
import `in`.bankit.core.model.SyncConflict
import `in`.bankit.core.model.SyncDevice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalIntegrationsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Account Aggregator", "E2EE Sync & Devices")

    val consents by viewModel.consentArtifacts.collectAsState()
    val syncDevices by viewModel.syncDevices.collectAsState()
    val conflicts by viewModel.syncConflicts.collectAsState()
    val syncStatusMessage by viewModel.syncStatusMessage.collectAsState()
    val lastSyncReport by viewModel.lastSyncReport.collectAsState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(24.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "External Integrations",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = "SANDBOX PREVIEW",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        Text(
                            text = "Pilot integrations with Zero-Knowledge guarantees (Simulated on-device; 100% offline)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Status Banner (if any)
                AnimatedVisibility(visible = syncStatusMessage != null) {
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            ),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = syncStatusMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.clearSyncStatusMessage() },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Tab Row
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (index == 0) Icons.Default.Lock else Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(title, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal)
                                }
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Content
                when (selectedTab) {
                    0 ->
                        AccountAggregatorTabContent(
                            consents = consents,
                            onRequestConsent = { prov, fip, inst, acc, purp, start, end, exp ->
                                viewModel.requestAaConsent(prov, fip, inst, acc, purp, start, end, exp)
                            },
                            onRevokeConsent = { id -> viewModel.revokeAaConsent(id) },
                            onDeleteConsent = { id -> viewModel.deleteConsent(id) },
                            onFetchData = { id -> viewModel.fetchAndIngestAaData(id) },
                        )
                    1 ->
                        E2EESyncTabContent(
                            syncDevices = syncDevices,
                            conflicts = conflicts,
                            lastReport = lastSyncReport,
                            onPairDevice = { name -> viewModel.registerSyncDevice(name) },
                            onRevokeDevice = { id -> viewModel.revokeSyncDevice(id) },
                            onDeleteDevice = { id -> viewModel.deleteSyncDevice(id) },
                            onTriggerSync = { viewModel.triggerE2EESync() },
                            onResolveConflict = { id, choice -> viewModel.resolveSyncConflict(id, choice) },
                        )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountAggregatorTabContent(
    consents: List<ConsentArtifact>,
    onRequestConsent: (
        provider: String,
        fip: String,
        institution: String,
        maskedAcc: String?,
        purpose: String,
        start: Long,
        end: Long,
        expire: Long,
    ) -> Unit,
    onRevokeConsent: (consentId: String) -> Unit,
    onDeleteConsent: (consentId: String) -> Unit,
    onFetchData: (consentId: String) -> Unit,
) {
    var showRequestForm by remember { mutableStateOf(false) }

    val institutions =
        listOf(
            "State Bank of India" to "FIP-SBI",
            "HDFC Bank" to "FIP-HDFC",
            "ICICI Bank" to "FIP-ICICI",
            "Axis Bank" to "FIP-AXIS",
        )
    val providers = listOf("SETU", "FINVU", "ONEMONEY", "ANUMATI")

    var selectedInstitution by remember { mutableStateOf(institutions[0]) }
    var selectedProvider by remember { mutableStateOf(providers[0]) }
    var maskedAccountInput by remember { mutableStateOf("XX" + (1000..9999).random()) }
    var purposeInput by remember { mutableStateOf("Automated Wealth & Expense Categorization") }

    var institutionExpanded by remember { mutableStateOf(false) }
    var providerExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // RBI & ReBIT Conformance Notice
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ReBIT / RBI Consent Architecture",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "MOCK SIMULATOR",
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Text(
                            text =
                                "Demonstrates ReBIT verifiable consent lifecycles against simulated sandbox financial institutions. " +
                                    "Bankit has zero internet permissions and does not connect to live NBFC Account Aggregators.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Authorize New Consent Header / Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Consent Artifacts (${consents.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = { showRequestForm = !showRequestForm },
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(
                        imageVector = if (showRequestForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showRequestForm) "Cancel" else "New Consent")
                }
            }
        }

        // Expandable Consent Form
        if (showRequestForm) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Authorize Account Aggregator Feed",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )

                        // Institution Dropdown
                        ExposedDropdownMenuBox(
                            expanded = institutionExpanded,
                            onExpandedChange = { institutionExpanded = it },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = selectedInstitution.first,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Financial Information Provider (FIP)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = institutionExpanded) },
                                modifier =
                                    Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = institutionExpanded,
                                onDismissRequest = { institutionExpanded = false },
                            ) {
                                institutions.forEach { inst ->
                                    DropdownMenuItem(
                                        text = { Text(inst.first) },
                                        onClick = {
                                            selectedInstitution = inst
                                            institutionExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        // Provider Dropdown
                        ExposedDropdownMenuBox(
                            expanded = providerExpanded,
                            onExpandedChange = { providerExpanded = it },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = selectedProvider,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("AA Provider Handle") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerExpanded) },
                                modifier =
                                    Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = providerExpanded,
                                onDismissRequest = { providerExpanded = false },
                            ) {
                                providers.forEach { prov ->
                                    DropdownMenuItem(
                                        text = { Text(prov) },
                                        onClick = {
                                            selectedProvider = prov
                                            providerExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = maskedAccountInput,
                            onValueChange = { maskedAccountInput = it },
                            label = { Text("Masked Account Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )

                        OutlinedTextField(
                            value = purposeInput,
                            onValueChange = { purposeInput = it },
                            label = { Text("Purpose Specification") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )

                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val thirtyDaysAgo = now - (30L * 24 * 60 * 60 * 1000)
                                val oneYearLater = now + (365L * 24 * 60 * 60 * 1000)

                                onRequestConsent(
                                    selectedProvider,
                                    selectedInstitution.second,
                                    selectedInstitution.first,
                                    maskedAccountInput.ifBlank { null },
                                    purposeInput,
                                    thirtyDaysAgo,
                                    now,
                                    oneYearLater,
                                )
                                showRequestForm = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Authorize & Register Consent")
                        }
                    }
                }
            }
        }

        // Consents List
        if (consents.isEmpty() && !showRequestForm) {
            item {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No Account Aggregator consents authorized yet.\nClick 'New Consent' above to connect a bank account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(consents, key = { it.id }) { consent ->
                ConsentCard(
                    consent = consent,
                    onRevoke = { onRevokeConsent(consent.id) },
                    onDelete = { onDeleteConsent(consent.id) },
                    onFetch = { onFetchData(consent.id) },
                )
            }
        }
    }
}

@Composable
private fun ConsentCard(
    consent: ConsentArtifact,
    onRevoke: () -> Unit,
    onDelete: () -> Unit,
    onFetch: () -> Unit,
) {
    val isActive = consent.status == ConsentStatus.ACTIVE
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    val statusColor =
        when (consent.status) {
            ConsentStatus.ACTIVE -> Color(0xFF2E7D32) // Green
            ConsentStatus.REVOKED -> Color(0xFFC62828) // Red
            ConsentStatus.EXPIRED -> Color(0xFFEF6C00) // Orange
            ConsentStatus.PENDING -> Color(0xFF1565C0) // Blue
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = consent.institutionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Account: ${consent.accountNumberMasked ?: "All Accounts"} (${consent.providerId})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Status Badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = consent.status.name,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
            }

            Text(
                text = "Purpose: ${consent.purposeText}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Range: ${dateFormat.format(
                        Date(consent.dataRangeStartEpochMillis),
                    )} - ${dateFormat.format(Date(consent.dataRangeEndEpochMillis))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Expires: ${dateFormat.format(Date(consent.expireEpochMillis))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Signature & Artifact Proof Snippet
            consent.signature?.let { sig ->
                Text(
                    text = "Sig: ${sig.take(24)}...",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isActive) {
                    Button(
                        onClick = onFetch,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fetch Feed")
                    }

                    OutlinedButton(
                        onClick = onRevoke,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Text("Revoke")
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Consent",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun E2EESyncTabContent(
    syncDevices: List<SyncDevice>,
    conflicts: List<SyncConflict>,
    lastReport: `in`.bankit.core.model.SyncSessionReport?,
    onPairDevice: (deviceName: String) -> Unit,
    onRevokeDevice: (deviceId: String) -> Unit,
    onDeleteDevice: (deviceId: String) -> Unit,
    onTriggerSync: () -> Unit,
    onResolveConflict: (conflictId: String, choice: ConflictResolutionChoice) -> Unit,
) {
    var newDeviceName by remember { mutableStateOf("") }
    var showPairForm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Zero-Knowledge Architecture Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Zero-Knowledge Multi-Device Sync",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "LOCAL SIMULATION",
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Text(
                            text =
                                "End-to-End Encrypted (AES-256-GCM + HKDF). Mutated records and tombstones " +
                                    "are tested via local loopback simulation. Bankit requires zero cloud sync servers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Trigger Sync Header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Sync Cluster State",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${syncDevices.filter { it.trustState == DeviceTrustState.TRUSTED }.size} Trusted Device(s) paired",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Button(onClick = onTriggerSync) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }

                    lastReport?.let { rep ->
                        Text(
                            text =
                                "Last Report: Pulled ${rep.changesPulledCount} changes, Applied ${rep.tombstonesAppliedCount} " +
                                    "tombstones, Conflicts: ${rep.conflictsDetectedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Pending Conflicts Alert (if any)
        if (conflicts.isNotEmpty()) {
            item {
                Text(
                    text = "Pending Conflicts (${conflicts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            items(conflicts, key = { it.id }) { conflict ->
                ConflictCard(
                    conflict = conflict,
                    onResolve = { choice -> onResolveConflict(conflict.id, choice) },
                )
            }
        }

        // Paired Devices Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Device Trust Registry (${syncDevices.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = { showPairForm = !showPairForm },
                ) {
                    Icon(
                        imageVector = if (showPairForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showPairForm) "Cancel" else "Pair Device")
                }
            }
        }

        // Pair Device Form
        if (showPairForm) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Register Peer Device",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        OutlinedTextField(
                            value = newDeviceName,
                            onValueChange = { newDeviceName = it },
                            label = { Text("Device Name (e.g. Pixel 8, MacBook)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Button(
                            onClick = {
                                if (newDeviceName.isNotBlank()) {
                                    onPairDevice(newDeviceName)
                                    newDeviceName = ""
                                    showPairForm = false
                                }
                            },
                            enabled = newDeviceName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Cryptographic Keypair & Pair")
                        }
                    }
                }
            }
        }

        // Devices List
        if (syncDevices.isEmpty() && !showPairForm) {
            item {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No devices enrolled in sync cluster.\nPair your other phone, tablet or desktop above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(syncDevices, key = { it.deviceId }) { dev ->
                DeviceCard(
                    device = dev,
                    onRevoke = { onRevokeDevice(dev.deviceId) },
                    onDelete = { onDeleteDevice(dev.deviceId) },
                )
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: SyncDevice,
    onRevoke: () -> Unit,
    onDelete: () -> Unit,
) {
    val isTrusted = device.trustState == DeviceTrustState.TRUSTED
    val dateFormat = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = device.deviceName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Enrolled: ${dateFormat.format(Date(device.enrolledAtEpochMillis))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isTrusted) Color(0xFF2E7D32).copy(alpha = 0.15f) else Color(0xFFC62828).copy(alpha = 0.15f),
                ) {
                    Text(
                        text = device.trustState.name,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isTrusted) Color(0xFF2E7D32) else Color(0xFFC62828),
                    )
                }
            }

            // Fingerprint display
            Text(
                text = "Fingerprint: ${device.fingerprint}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrusted) {
                    OutlinedButton(
                        onClick = onRevoke,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text("Revoke Trust")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Device",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConflictCard(
    conflict: SyncConflict,
    onResolve: (Choice: ConflictResolutionChoice) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Concurrent Update: ${conflict.entityType} [${conflict.entityId.take(10)}]",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Text(
                text = "Local State: ${conflict.localStateJson.take(60)}...",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "Remote State: ${conflict.remoteStateJson.take(60)}...",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { onResolve(ConflictResolutionChoice.KEEP_LOCAL) }) {
                    Text("Keep Local")
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = { onResolve(ConflictResolutionChoice.ACCEPT_REMOTE) }) {
                    Text("Accept Remote")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Button(onClick = { onResolve(ConflictResolutionChoice.MERGE) }) {
                    Text("Merge (LWW)")
                }
            }
        }
    }
}
