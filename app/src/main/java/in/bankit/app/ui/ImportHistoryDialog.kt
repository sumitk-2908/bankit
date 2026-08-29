package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.bankit.core.model.ImportSession
import `in`.bankit.core.model.ImportSessionStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImportHistoryDialog(
    sessions: List<ImportSession>,
    onDismiss: () -> Unit,
    onRollbackSession: suspend (sessionId: String) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var rollbackTargetSession by remember { mutableStateOf<ImportSession?>(null) }
    var isRollingBack by remember { mutableStateOf(false) }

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
                        Text("Import Sessions History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Review past ingestion sessions or safely rollback transactions",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                if (sessions.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No import sessions recorded yet.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(sessions) { session ->
                            ImportSessionCard(
                                session = session,
                                onRollback = { rollbackTargetSession = session },
                            )
                        }
                    }
                }
            }
        }
    }

    rollbackTargetSession?.let { session ->
        AlertDialog(
            onDismissRequest = { if (!isRollingBack) rollbackTargetSession = null },
            title = { Text("Rollback Import Session?") },
            text = {
                Text(
                    "This will safely remove all ${session.importedCount} transactions imported during this session " +
                        "and restore previous account balances. This cannot be undone.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            isRollingBack = true
                            try {
                                onRollbackSession(session.id)
                            } finally {
                                isRollingBack = false
                                rollbackTargetSession = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(if (isRollingBack) "Rolling back..." else "Rollback & Restore")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { rollbackTargetSession = null },
                    enabled = !isRollingBack,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ImportSessionCard(
    session: ImportSession,
    onRollback: () -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
    val formattedDate = remember(session.startedAtEpochMillis) { dateFormat.format(Date(session.startedAtEpochMillis)) }

    val isRolledBack = session.status == ImportSessionStatus.ROLLED_BACK

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = session.sourceId,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color =
                        when (session.status) {
                            ImportSessionStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
                            ImportSessionStatus.ROLLED_BACK -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                ) {
                    Text(
                        text = session.status.name,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color =
                            when (session.status) {
                                ImportSessionStatus.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
                                ImportSessionStatus.ROLLED_BACK -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                    )
                }
            }

            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Total: ${session.totalRecords} | Imported: ${session.importedCount} | Duplicates: ${session.duplicateCount}",
                    style = MaterialTheme.typography.bodySmall,
                )

                if (!isRolledBack && session.importedCount > 0) {
                    OutlinedButton(
                        onClick = onRollback,
                        colors =
                            androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                    ) {
                        Text("Rollback")
                    }
                }
            }
        }
    }
}
