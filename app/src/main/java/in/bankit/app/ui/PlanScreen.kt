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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bankit.core.designsystem.CurrencyText
import `in`.bankit.core.designsystem.negative
import `in`.bankit.core.designsystem.positive
import `in`.bankit.core.model.BudgetPacing
import `in`.bankit.core.model.BudgetProgress
import `in`.bankit.core.model.Category
import `in`.bankit.core.model.CurrencyCode
import `in`.bankit.core.model.GoalProgress
import `in`.bankit.core.model.Money
import `in`.bankit.core.model.RecurringSeries
import `in`.bankit.core.model.Subscription
import `in`.bankit.core.money.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlanScreen(
    budgetProgresses: List<BudgetProgress>,
    goalProgresses: List<GoalProgress>,
    categories: List<Category>,
    isMasked: Boolean,
    onAddBudgetClick: () -> Unit,
    onAddGoalClick: () -> Unit,
    onDeleteBudget: (String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier,
    budgetPacings: List<BudgetPacing> = emptyList(),
    subscriptions: List<Subscription> = emptyList(),
    candidateSubscriptions: List<Subscription> = emptyList(),
    recurringSeries: List<RecurringSeries> = emptyList(),
    candidateRecurringSeries: List<RecurringSeries> = emptyList(),
    onAddSubscriptionClick: () -> Unit = {},
    onConfirmSubscription: (Subscription) -> Unit = {},
    onDeleteSubscription: (String) -> Unit = {},
    onConfirmRecurring: (RecurringSeries) -> Unit = {},
    onDismissRecurring: (RecurringSeries) -> Unit = {},
    onDeleteRecurring: (String) -> Unit = {},
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Budgets", "Goals", "Subscriptions & Bills")

    Column(modifier = modifier.fillMaxSize()) {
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
            0 ->
                BudgetsTabContent(
                    budgetProgresses = budgetProgresses,
                    budgetPacings = budgetPacings,
                    categories = categories,
                    isMasked = isMasked,
                    onAddBudgetClick = onAddBudgetClick,
                    onDeleteBudget = onDeleteBudget,
                )

            1 ->
                GoalsTabContent(
                    goalProgresses = goalProgresses,
                    isMasked = isMasked,
                    onAddGoalClick = onAddGoalClick,
                    onDeleteGoal = onDeleteGoal,
                )

            2 ->
                SubscriptionsTabContent(
                    subscriptions = subscriptions,
                    candidateSubscriptions = candidateSubscriptions,
                    recurringSeries = recurringSeries,
                    candidateRecurringSeries = candidateRecurringSeries,
                    isMasked = isMasked,
                    onAddSubscriptionClick = onAddSubscriptionClick,
                    onConfirmSubscription = onConfirmSubscription,
                    onDeleteSubscription = onDeleteSubscription,
                    onConfirmRecurring = onConfirmRecurring,
                    onDismissRecurring = onDismissRecurring,
                    onDeleteRecurring = onDeleteRecurring,
                )
        }
    }
}

@Composable
private fun BudgetsTabContent(
    budgetProgresses: List<BudgetProgress>,
    budgetPacings: List<BudgetPacing>,
    categories: List<Category>,
    isMasked: Boolean,
    onAddBudgetClick: () -> Unit,
    onDeleteBudget: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    "Monthly Budgets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onAddBudgetClick) {
                    Text("+ Add Budget")
                }
            }
        }

        if (budgetProgresses.isEmpty()) {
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
                        Text("No budgets created yet", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Set spending limits for categories to keep your expenses on track.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAddBudgetClick) {
                            Text("Create Budget")
                        }
                    }
                }
            }
        } else {
            items(budgetProgresses, key = { it.budget.id }) { progress ->
                val pacing = budgetPacings.find { it.budgetId == progress.budget.id }
                BudgetCard(
                    progress = progress,
                    pacing = pacing,
                    categories = categories,
                    isMasked = isMasked,
                    onDelete = { onDeleteBudget(progress.budget.id) },
                )
            }
        }
    }
}

@Composable
private fun BudgetCard(
    progress: BudgetProgress,
    pacing: BudgetPacing?,
    categories: List<Category>,
    isMasked: Boolean,
    onDelete: () -> Unit,
) {
    val budget = progress.budget
    val categoryNames =
        if (budget.categoryIds.isEmpty()) {
            "All Categories"
        } else {
            val matching = categories.filter { it.id in budget.categoryIds }.map { it.name }
            if (matching.isEmpty()) "Custom Categories" else matching.joinToString(", ")
        }

    val progressFraction = (progress.percentUsed / 100.0).toFloat().coerceIn(0f, 1f)
    val indicatorColor =
        when {
            progress.isOverBudget -> MaterialTheme.colorScheme.negative
            progress.percentUsed >= 80.0 -> Color(0xFFFFA000) // Amber
            else -> MaterialTheme.colorScheme.positive
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = budget.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = categoryNames,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = indicatorColor.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = "%.0f%%".format(progress.percentUsed),
                        style = MaterialTheme.typography.labelSmall,
                        color = indicatorColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = indicatorColor,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Spent", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = progress.spentAmount,
                        isMasked = isMasked,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Limit", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(money = budget.amount, isMasked = isMasked)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (progress.isOverBudget) "Over by" else "Remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                    )
                    val remMoney =
                        if (progress.isOverBudget) {
                            val overMinor = progress.spentAmount.minorUnits - budget.amount.minorUnits
                            Money(overMinor, budget.amount.currency)
                        } else {
                            progress.remainingAmount
                        }
                    CurrencyText(
                        money = remMoney,
                        isMasked = isMasked,
                        color = if (progress.isOverBudget) MaterialTheme.colorScheme.negative else MaterialTheme.colorScheme.positive,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            // Budget Pacing meter
            if (pacing != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Burn rate: ${if (isMasked) "••••" else MoneyFormatter.format(pacing.burnRatePerDay)}/day",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                    )
                    Text(
                        text = "Target: ${if (isMasked) "••••" else MoneyFormatter.format(pacing.recommendedRemainingDailySpend)}/day",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (pacing.projectedOverspendDayOfMonth != null && pacing.isPacingAheadOfTarget) {
                    Text(
                        text = "⚠️ Projected to exceed budget on Day ${pacing.projectedOverspendDayOfMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.negative,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SubscriptionsTabContent(
    subscriptions: List<Subscription>,
    candidateSubscriptions: List<Subscription>,
    recurringSeries: List<RecurringSeries>,
    candidateRecurringSeries: List<RecurringSeries>,
    isMasked: Boolean,
    onAddSubscriptionClick: () -> Unit,
    onConfirmSubscription: (Subscription) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onConfirmRecurring: (RecurringSeries) -> Unit,
    onDismissRecurring: (RecurringSeries) -> Unit,
    onDeleteRecurring: (String) -> Unit,
) {
    val totalMonthlyMinor =
        subscriptions.sumOf {
            when (it.billingCycle) {
                `in`.bankit.core.model.SubscriptionBillingCycle.WEEKLY -> it.amount.minorUnits * 4
                `in`.bankit.core.model.SubscriptionBillingCycle.MONTHLY -> it.amount.minorUnits
                `in`.bankit.core.model.SubscriptionBillingCycle.QUARTERLY -> it.amount.minorUnits / 3
                `in`.bankit.core.model.SubscriptionBillingCycle.YEARLY -> it.amount.minorUnits / 12
            }
        }
    val totalMonthly = Money(totalMonthlyMinor, CurrencyCode.INR)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    "Subscriptions & Bills",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onAddSubscriptionClick) {
                    Text("+ Add")
                }
            }
        }

        // Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Total Monthly Commitment",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(4.dp))
                    CurrencyText(
                        money = totalMonthly,
                        isMasked = isMasked,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "${subscriptions.size} active subscriptions & regular bills",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }

        // Detected Candidates Section (if any)
        if (candidateSubscriptions.isNotEmpty() || candidateRecurringSeries.isNotEmpty()) {
            item {
                Text(
                    "Detected Recurring Candidates",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            items(candidateSubscriptions) { candidate ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                            Text(candidate.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            CurrencyText(
                                money = candidate.amount,
                                isMasked = isMasked,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                "Cadence: ${candidate.billingCycle.name.lowercase()} • " +
                                    "${(candidate.confidenceScore * 100).toInt()}% confidence",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row {
                            Button(onClick = { onConfirmSubscription(candidate) }) {
                                Text("Confirm")
                            }
                        }
                    }
                }
            }

            items(candidateRecurringSeries) { candidate ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                            Text(candidate.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            CurrencyText(
                                money = candidate.expectedAmount,
                                isMasked = isMasked,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                "Every ${candidate.intervalDays} days • ${(candidate.confidenceScore * 100).toInt()}% confidence",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row {
                            OutlinedButton(onClick = { onDismissRecurring(candidate) }) {
                                Text("Dismiss")
                            }
                            Spacer(Modifier.width(6.dp))
                            Button(onClick = { onConfirmRecurring(candidate) }) {
                                Text("Track")
                            }
                        }
                    }
                }
            }
        }

        // Active Subscriptions
        item {
            Text(
                "Active Subscriptions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        if (subscriptions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("No active subscriptions tracked yet", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Add your recurring subscriptions like Netflix, Spotify, or Gym memberships.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                }
            }
        } else {
            items(subscriptions, key = { it.id }) { sub ->
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                val renewalDateText = dateFormat.format(Date(sub.nextRenewalDateEpochMillis))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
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
                            Text(sub.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Next renewal: $renewalDateText (${sub.billingCycle.name.lowercase()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            CurrencyText(
                                money = sub.amount,
                                isMasked = isMasked,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            TextButton(onClick = { onDeleteSubscription(sub.id) }) {
                                Text("Remove", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsTabContent(
    goalProgresses: List<GoalProgress>,
    isMasked: Boolean,
    onAddGoalClick: () -> Unit,
    onDeleteGoal: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    "Savings Goals",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onAddGoalClick) {
                    Text("+ Add Goal")
                }
            }
        }

        if (goalProgresses.isEmpty()) {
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
                        Text("No savings goals yet", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Create financial targets like Emergency Fund, Vacation, or New Car.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAddGoalClick) {
                            Text("Create Goal")
                        }
                    }
                }
            }
        } else {
            items(goalProgresses, key = { it.goal.id }) { progress ->
                GoalCard(
                    progress = progress,
                    isMasked = isMasked,
                    onDelete = { onDeleteGoal(progress.goal.id) },
                )
            }
        }
    }
}

@Composable
private fun GoalCard(
    progress: GoalProgress,
    isMasked: Boolean,
    onDelete: () -> Unit,
) {
    val goal = progress.goal
    val progressFraction = (progress.progressPercentage / 100.0).toFloat().coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val targetDate = goal.targetDateEpochMillis
                    if (targetDate != null) {
                        val dateFormat = SimpleDateFormat("MMM yyyy", Locale.getDefault())
                        val targetDateStr = dateFormat.format(Date(targetDate))
                        Text(
                            text = "Target: $targetDateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = "%.0f%%".format(progress.progressPercentage),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Saved / Target", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CurrencyText(money = goal.currentAmount, isMasked = isMasked)
                        Text(" / ", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        CurrencyText(
                            money = goal.targetAmount,
                            isMasked = isMasked,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Remaining", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    CurrencyText(
                        money = progress.remainingAmount,
                        isMasked = isMasked,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            val monthlyNeeded = progress.projectedMonthlyContributionNeeded
            if (monthlyNeeded != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Recommended: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                        )
                        CurrencyText(
                            money = monthlyNeeded,
                            isMasked = isMasked,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            " / month",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
