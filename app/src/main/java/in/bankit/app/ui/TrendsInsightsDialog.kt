package `in`.bankit.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.FinancialInsight
import `in`.bankit.core.model.InsightSeverity
import `in`.bankit.core.model.MerchantFrequency
import `in`.bankit.core.model.MonthComparison
import `in`.bankit.core.model.MonthlyTrend
import `in`.bankit.core.money.MoneyFormatter
import kotlin.math.max

@Composable
fun TrendsInsightsDialog(
    trends: List<MonthlyTrend>,
    monthComparison: MonthComparison?,
    merchantFrequencies: List<MerchantFrequency>,
    insights: List<FinancialInsight>,
    categories: List<Category>,
    isMasked: Boolean,
    onDismiss: () -> Unit,
    onOpenInsightBasis: (FinancialInsight) -> Unit,
    onDismissInsight: (String) -> Unit,
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Categories", "Merchants", "Insights")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            "Financial Intelligence",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Deterministic Analytics & Trends",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedButton(onClick = onDismiss) {
                        Text("Done")
                    }
                }

                TabRow(selectedTabIndex = selectedTabIndex) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }

                when (selectedTabIndex) {
                    0 -> OverviewTab(trends, monthComparison, isMasked)
                    1 -> CategoriesTab(trends.lastOrNull(), categories, isMasked)
                    2 -> MerchantsTab(merchantFrequencies, isMasked)
                    3 -> InsightsTab(insights, onOpenInsightBasis, onDismissInsight)
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(
    trends: List<MonthlyTrend>,
    comparison: MonthComparison?,
    isMasked: Boolean,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (comparison != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Month-over-Month Evolution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    "Expenses (${comparison.currentPeriodKey})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray,
                                )
                                CurrencyText(
                                    money = comparison.currentExpense,
                                    isMasked = isMasked,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("vs ${comparison.previousPeriodKey}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                val sign = if (comparison.expenseDeltaPercentage > 0) "+" else ""
                                Text(
                                    "$sign${"%.1f".format(comparison.expenseDeltaPercentage)}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color =
                                        if (comparison.expenseDeltaPercentage >
                                            0
                                        ) {
                                            MaterialTheme.colorScheme.negative
                                        } else {
                                            MaterialTheme.colorScheme.positive
                                        },
                                )
                            }
                        }

                        val delta = comparison.topIncreasedCategoryDelta
                        if (comparison.topIncreasedCategoryName != null && delta != null) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Largest increase:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                Text(
                                    "${comparison.topIncreasedCategoryName} (+${if (isMasked) "••••" else MoneyFormatter.format(delta)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.negative,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Multi-Month History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(trends) { trend ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(trend.yearMonthKey, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                "Savings Rate: ${"%.1f".format(trend.savingsRatePercentage)}%",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            CurrencyText(trend.totalIncome, isMasked = isMasked, color = MaterialTheme.colorScheme.positive)
                        }
                        Column {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            CurrencyText(trend.totalExpense, isMasked = isMasked, color = MaterialTheme.colorScheme.negative)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Savings", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            CurrencyText(
                                money = trend.netSavings,
                                isMasked = isMasked,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesTab(
    currentMonthTrend: MonthlyTrend?,
    categories: List<Category>,
    isMasked: Boolean,
) {
    if (currentMonthTrend == null || currentMonthTrend.topCategories.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No category spending data for current month", color = Color.Gray)
        }
        return
    }

    val catMap = categories.associateBy { it.id }
    val totalExpenseMinor = max(1L, currentMonthTrend.totalExpense.minorUnits)
    val sortedCategories = currentMonthTrend.topCategories.entries.sortedByDescending { it.value.minorUnits }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(sortedCategories) { (catId, amount) ->
            val catName = catMap[catId]?.name ?: "Uncategorized"
            val fraction = amount.minorUnits.toFloat() / totalExpenseMinor.toFloat()

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(catName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        CurrencyText(
                            money = amount,
                            isMasked = isMasked,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                    )
                    Text(
                        "${(fraction * 100).toInt()}% of monthly spending",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                    )
                }
            }
        }
    }
}

@Composable
private fun MerchantsTab(
    merchantFrequencies: List<MerchantFrequency>,
    isMasked: Boolean,
) {
    if (merchantFrequencies.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No merchant transaction data yet", color = Color.Gray)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(merchantFrequencies) { merch ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(merch.merchantName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${merch.transactionCount} transactions • Avg: ${if (isMasked) {
                                "••••"
                            } else {
                                MoneyFormatter.format(
                                    merch.averageTicketSize,
                                )
                            }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                    CurrencyText(
                        money = merch.totalSpent,
                        isMasked = isMasked,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightsTab(
    insights: List<FinancialInsight>,
    onOpenInsightBasis: (FinancialInsight) -> Unit,
    onDismissInsight: (String) -> Unit,
) {
    if (insights.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No active insights right now. All clear!", color = Color.Gray)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(insights, key = { it.id }) { insight ->
            val containerColor =
                when (insight.severity) {
                    InsightSeverity.WARNING, InsightSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    InsightSeverity.POSITIVE -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    InsightSeverity.INFO -> MaterialTheme.colorScheme.surfaceVariant
                }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(insight.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { onOpenInsightBasis(insight) }) {
                            Text("Why this? ⓘ", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Text(insight.message, style = MaterialTheme.typography.bodyMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { onDismissInsight(insight.id) }) {
                            Text("Dismiss", color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}
