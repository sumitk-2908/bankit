package `in`.bankit.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.Account
import `in`.bankit.core.model.AccountCategory
import `in`.bankit.core.model.FinanceSummary
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.InsightSeverity
import `in`.bankit.core.model.MonthComparison
import `in`.bankit.core.model.Transaction
import `in`.bankit.core.model.TransactionType
import `in`.bankit.core.model.UpcomingPayment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    summary: FinanceSummary,
    accounts: List<Account>,
    recentTransactions: List<Transaction>,
    isMasked: Boolean,
    onToggleMask: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onAddAccountClick: () -> Unit,
    onViewAllTransactions: () -> Unit,
    modifier: Modifier = Modifier,
    insights: List<FinancialInsight> = emptyList(),
    upcomingPayments: List<UpcomingPayment> = emptyList(),
    monthComparison: MonthComparison? = null,
    onOpenTrendsClick: () -> Unit = {},
    onOpenInsightBasis: (FinancialInsight) -> Unit = {},
    onDismissInsight: (String) -> Unit = {},
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            NetWorthCard(summary = summary, isMasked = isMasked, onToggleMask = onToggleMask)
        }

        // Top Contextual Insight Banner
        val topInsight = insights.firstOrNull()
        if (topInsight != null) {
            item {
                HomeInsightBanner(
                    insight = topInsight,
                    onOpenBasis = { onOpenInsightBasis(topInsight) },
                    onDismiss = { onDismissInsight(topInsight.id) },
                )
            }
        }

        item {
            CashFlowCard(
                summary = summary,
                monthComparison = monthComparison,
                isMasked = isMasked,
                onOpenTrendsClick = onOpenTrendsClick,
            )
        }

        // Upcoming Payments & Subscriptions Section
        if (upcomingPayments.isNotEmpty()) {
            item {
                UpcomingPaymentsSection(
                    payments = upcomingPayments,
                    isMasked = isMasked,
                )
            }
        }

        accountsSection(accounts = accounts, isMasked = isMasked, onAddAccountClick = onAddAccountClick)

        recentActivitySection(
            transactions = recentTransactions,
            isMasked = isMasked,
            onAddTransactionClick = onAddTransactionClick,
            onViewAllTransactions = onViewAllTransactions,
        )
    }
}

private fun LazyListScope.accountsSection(
    accounts: List<Account>,
    isMasked: Boolean,
    onAddAccountClick: () -> Unit,
) {
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Accounts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onAddAccountClick) { Text("+ Add Account") }
        }
    }

    if (accounts.isEmpty()) {
        item { EmptyAccountsCard(onAddAccountClick) }
    } else {
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(accounts) { account ->
                    AccountSummaryChip(account = account, isMasked = isMasked)
                }
            }
        }
    }
}

private fun LazyListScope.recentActivitySection(
    transactions: List<Transaction>,
    isMasked: Boolean,
    onAddTransactionClick: () -> Unit,
    onViewAllTransactions: () -> Unit,
) {
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (transactions.isNotEmpty()) {
                TextButton(onClick = onViewAllTransactions) { Text("View all") }
            }
        }
    }

    if (transactions.isEmpty()) {
        item { EmptyTransactionsCard(onAddTransactionClick) }
    } else {
        items(transactions.take(6)) { transaction ->
            TransactionListItem(transaction = transaction, isMasked = isMasked)
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun NetWorthCard(
    summary: FinanceSummary,
    isMasked: Boolean,
    onToggleMask: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            NetWorthHeader(isMasked = isMasked, onToggleMask = onToggleMask)
            Spacer(Modifier.height(8.dp))
            CurrencyText(
                money = summary.netWorth,
                isMasked = isMasked,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(Modifier.height(12.dp))
            NetWorthMetricsRow(summary = summary, isMasked = isMasked)
        }
    }
}

@Composable
private fun NetWorthHeader(
    isMasked: Boolean,
    onToggleMask: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Net Worth",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
            modifier = Modifier.clickable(onClick = onToggleMask),
        ) {
            Text(
                text = if (isMasked) "Reveal" else "Hide",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun NetWorthMetricsRow(
    summary: FinanceSummary,
    isMasked: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                "Total Assets",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            )
            CurrencyText(
                money = summary.totalAssets,
                isMasked = isMasked,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "Total Liabilities",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            )
            val liabilityColor =
                if (summary.totalLiabilities.minorUnits > 0) {
                    MaterialTheme.colorScheme.negative
                } else {
                    Color.Unspecified
                }
            CurrencyText(
                money = summary.totalLiabilities,
                isMasked = isMasked,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = liabilityColor,
            )
        }
    }
}

@Composable
private fun HomeInsightBanner(
    insight: FinancialInsight,
    onOpenBasis: () -> Unit,
    onDismiss: () -> Unit,
) {
    val containerColor =
        when (insight.severity) {
            InsightSeverity.WARNING, InsightSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            InsightSeverity.POSITIVE -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            InsightSeverity.INFO -> MaterialTheme.colorScheme.surfaceVariant
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("💡", fontSize = 16.sp)
                    Text(
                        insight.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(onClick = onOpenBasis) {
                    Text("Why this? ⓘ", style = MaterialTheme.typography.labelSmall)
                }
            }

            Text(
                insight.message,
                style = MaterialTheme.typography.bodyMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun UpcomingPaymentsSection(
    payments: List<UpcomingPayment>,
    isMasked: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Upcoming Payments & Bills", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(payments) { payment ->
                Card(
                    modifier = Modifier.width(180.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor =
                                if (payment.isOverdue) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(payment.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        CurrencyText(
                            money = payment.amount,
                            isMasked = isMasked,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        val dueText =
                            when {
                                payment.isOverdue -> "Overdue"
                                payment.daysRemaining == 0 -> "Due Today"
                                payment.daysRemaining == 1 -> "Due Tomorrow"
                                else -> "Due in ${payment.daysRemaining} days"
                            }
                        Text(
                            dueText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (payment.isOverdue) MaterialTheme.colorScheme.error else Color.Gray,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CashFlowCard(
    summary: FinanceSummary,
    monthComparison: MonthComparison?,
    isMasked: Boolean,
    onOpenTrendsClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("30-Day Cash Flow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (summary.savingsRatePercentage > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.positive.copy(alpha = 0.2f),
                    ) {
                        val rateText =
                            String.format(
                                Locale.getDefault(),
                                "%.0f%% Saved",
                                summary.savingsRatePercentage,
                            )
                        Text(
                            text = rateText,
                            color = MaterialTheme.colorScheme.positive,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Income", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = summary.monthlyIncome,
                        prefix = "+",
                        isMasked = isMasked,
                        color = MaterialTheme.colorScheme.positive,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Column {
                    Text("Spent", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = summary.monthlySpending,
                        prefix = "-",
                        isMasked = isMasked,
                        color = MaterialTheme.colorScheme.negative,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Net Flow", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    val netColor =
                        if (summary.netCashFlow.minorUnits >= 0) {
                            MaterialTheme.colorScheme.positive
                        } else {
                            MaterialTheme.colorScheme.negative
                        }
                    CurrencyText(
                        money = summary.netCashFlow,
                        isMasked = isMasked,
                        color = netColor,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            if (monthComparison != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sign = if (monthComparison.expenseDeltaPercentage > 0) "+" else ""
                    Text(
                        text = "vs Last Month: $sign${"%.1f".format(monthComparison.expenseDeltaPercentage)}% spend",
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (monthComparison.expenseDeltaPercentage >
                                0
                            ) {
                                MaterialTheme.colorScheme.negative
                            } else {
                                MaterialTheme.colorScheme.positive
                            },
                        fontWeight = FontWeight.Medium,
                    )
                    TextButton(onClick = onOpenTrendsClick) {
                        Text("Analytics & Trends →", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSummaryChip(
    account: Account,
    isMasked: Boolean,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
        modifier = Modifier.width(160.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = account.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text =
                    account.type.name
                        .replace('_', ' ')
                        .lowercase()
                        .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )
            Spacer(Modifier.height(8.dp))
            val balColor =
                if (account.category == AccountCategory.LIABILITY) {
                    MaterialTheme.colorScheme.negative
                } else {
                    Color.Unspecified
                }
            CurrencyText(
                money = account.currentBalance,
                isMasked = isMasked,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = balColor,
            )
        }
    }
}

@Composable
fun TransactionListItem(
    transaction: Transaction,
    isMasked: Boolean,
    modifier: Modifier = Modifier,
) {
    val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    val formattedDate = dateFormat.format(Date(transaction.timestampEpochMillis))

    val isPositive = transaction.type == TransactionType.INCOME
    val isTransfer = transaction.type == TransactionType.TRANSFER || transaction.type == TransactionType.CARD_PAYMENT

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isPositive -> MaterialTheme.colorScheme.positive.copy(alpha = 0.15f)
                                isTransfer -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        when (transaction.type) {
                            TransactionType.EXPENSE -> "↓"
                            TransactionType.INCOME -> "↑"
                            TransactionType.TRANSFER -> "⇄"
                            TransactionType.CARD_PAYMENT -> "💳"
                            TransactionType.CASH_WITHDRAWAL -> "🏧"
                        },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(text = formattedDate, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }

        CurrencyText(
            money = transaction.amount,
            prefix =
                if (isPositive) {
                    "+"
                } else if (!isTransfer) {
                    "-"
                } else {
                    ""
                },
            isMasked = isMasked,
            color =
                when {
                    isPositive -> MaterialTheme.colorScheme.positive
                    isTransfer -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun EmptyAccountsCard(onAddAccountClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No accounts created yet", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAddAccountClick) {
                Text("Create First Account")
            }
        }
    }
}

@Composable
private fun EmptyTransactionsCard(onAddTransactionClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No transactions recorded yet", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAddTransactionClick) {
                Text("Add First Transaction")
            }
        }
    }
}
