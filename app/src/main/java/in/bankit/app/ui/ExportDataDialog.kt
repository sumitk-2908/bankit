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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class ExportFormat {
    CSV_SANITIZED,
    JSON_PLAINTEXT,
}

@Composable
fun ExportDataDialog(
    onDismiss: () -> Unit,
    onGenerateCsv: suspend () -> String,
    onGenerateJson: suspend () -> String,
) {
    val scope = rememberCoroutineScope()
    var selectedFormat by remember { mutableStateOf(ExportFormat.CSV_SANITIZED) }
    var isGenerating by remember { mutableStateOf(false) }
    var exportedContent by remember { mutableStateOf<String?>(null) }
    var copiedToClipboard by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Export Ledger Data", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                        ),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "⚠️ Security Warning: Plaintext Export",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "This export will NOT be encrypted with your vault password. Any app or file manager " +
                                "will be able to read these financial records.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Text("Select Export Format:", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedFormat == ExportFormat.CSV_SANITIZED,
                        onClick = {
                            selectedFormat = ExportFormat.CSV_SANITIZED
                            exportedContent = null
                        },
                        label = { Text("Sanitized CSV") },
                    )
                    FilterChip(
                        selected = selectedFormat == ExportFormat.JSON_PLAINTEXT,
                        onClick = {
                            selectedFormat = ExportFormat.JSON_PLAINTEXT
                            exportedContent = null
                        },
                        label = { Text("Plaintext JSON") },
                    )
                }

                if (selectedFormat == ExportFormat.CSV_SANITIZED) {
                    Text(
                        "CSV fields are automatically sanitized to prevent spreadsheet formula injection attacks (CSV Injection / DDE).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                }

                if (exportedContent != null) {
                    OutlinedTextField(
                        value = exportedContent.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Export Output (${selectedFormat.name})") },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        maxLines = 8,
                    )
                    if (copiedToClipboard) {
                        Text("✓ Copied to clipboard", color = Color(0xFF2E7D32), fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {
            if (isGenerating) {
                CircularProgressIndicator(modifier = Modifier.height(24.dp), strokeWidth = 2.dp)
            } else if (exportedContent == null) {
                Button(
                    onClick = {
                        scope.launch {
                            isGenerating = true
                            try {
                                exportedContent =
                                    when (selectedFormat) {
                                        ExportFormat.CSV_SANITIZED -> onGenerateCsv()
                                        ExportFormat.JSON_PLAINTEXT -> onGenerateJson()
                                    }
                            } finally {
                                isGenerating = false
                            }
                        }
                    },
                ) {
                    Text("Generate Export")
                }
            } else {
                Button(
                    onClick = {
                        onDismiss()
                    },
                ) {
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
