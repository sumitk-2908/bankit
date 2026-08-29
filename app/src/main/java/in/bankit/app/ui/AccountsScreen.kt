package `in`.bankit.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    isMasked: Boolean,
    onAddAccountClick: () -> Unit,
    onReconcileClick: (Account) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val assetAccounts = accounts.filter { it.category == AccountCategory.ASSET }
    val liabilityAccounts = accounts.filter { it.category == AccountCategory.LIABILITY }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Your Accounts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onAddAccountClick) {
                    Text("+ Add Account")
                }
            }
        }

        if (assetAccounts.isNotEmpty()) {
            item {
                Text(
                    "Assets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            items(assetAccounts, key = { it.id }) { account ->
                AccountDetailCard(
                    account = account,
                    isMasked = isMasked,
                    onReconcileClick = { onReconcileClick(account) },
                )
            }
        }

        if (liabilityAccounts.isNotEmpty()) {
            item {
                Text(
                    "Liabilities",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            items(liabilityAccounts, key = { it.id }) { account ->
                AccountDetailCard(
                    account = account,
                    isMasked = isMasked,
                    onReconcileClick = { onReconcileClick(account) },
                )
            }
        }

        if (accounts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "No accounts created yet",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAddAccountClick) {
                            Text("Create Account")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountDetailCard(
    account: Account,
    isMasked: Boolean,
    onReconcileClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val institution = account.institutionName
                    if (!institution.isNullOrEmpty()) {
                        Text(
                            text = institution,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                ) {
                    Text(
                        text =
                            account.type.name
                                .replace('_', ' ')
                                .lowercase()
                                .replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text("Current Balance", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = account.currentBalance,
                        isMasked = isMasked,
                        color =
                            if (account.category == AccountCategory.LIABILITY) {
                                MaterialTheme.colorScheme.negative
                            } else {
                                Color.Unspecified
                            },
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Opening Balance", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = account.openingBalance,
                        isMasked = isMasked,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(onClick = onReconcileClick) {
                    Text("Reconcile Statement", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
