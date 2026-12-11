package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.ui.VezoraUiState
import com.example.ui.components.*
import com.example.ui.strings.AppStrings
import com.example.ui.theme.LocalVezoraColors
import com.example.util.MoneyUtils

@Composable
fun DashboardScreen(
    state: VezoraUiState,
    strings: AppStrings,
    onQuickAdd: () -> Unit,
    onQuickTransfer: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllTransactions: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VEZORA",
                        style = MaterialTheme.typography.titleLarge,
                        color = vezoraColors.goldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Welcome, ${state.userProfile.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AssistChip(
                    onClick = onOpenSettings,
                    label = {
                        Text(
                            text = strings.freeEditionBadge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = vezoraColors.goldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("dashboard_tier_chip")
                )
            }
        }

        // Hero Total Balance Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HeroBalanceBackdrop(modifier = Modifier.matchParentSize())
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = strings.totalBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = vezoraColors.goldPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = MoneyUtils.formatPhp(state.totalBalanceCentavos),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.availableBalance}: ${MoneyUtils.formatPhp(state.availableBalanceCentavos)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SummaryMetricPill(
                                label = strings.totalIncome,
                                value = MoneyUtils.formatPhp(state.monthIncomeCentavos),
                                color = vezoraColors.income,
                                icon = Icons.Default.ArrowDownward,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            SummaryMetricPill(
                                label = strings.totalExpenses,
                                value = MoneyUtils.formatPhp(state.monthExpenseCentavos),
                                color = vezoraColors.expense,
                                icon = Icons.Default.ArrowUpward,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.AddCircle,
                    label = strings.quickAdd,
                    tint = vezoraColors.goldPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("dashboard_quick_add"),
                    onClick = onQuickAdd
                )
                QuickActionTile(
                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                    label = strings.transferBetweenWallets,
                    tint = vezoraColors.income,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = onQuickTransfer
                )
                QuickActionTile(
                    icon = Icons.Default.DocumentScanner,
                    label = "Scan",
                    tint = vezoraColors.goldPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = onOpenScanner
                )
                QuickActionTile(
                    icon = Icons.Default.AutoAwesome,
                    label = "AI Coach",
                    tint = vezoraColors.goldPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = onOpenAiAssistant
                )
            }
        }

        // Monthly Budget & Savings Progress Side-by-Side
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VezoraCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Text(strings.monthlyBudget, style = MaterialTheme.typography.labelLarge, color = vezoraColors.goldPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    if (state.monthlyBudgetLimitCentavos > 0L) {
                        val ratio = MoneyUtils.calculatePercentage(state.monthExpenseCentavos, state.monthlyBudgetLimitCentavos)
                        val barColor = when {
                            ratio >= 1f -> vezoraColors.expense
                            ratio >= 0.8f -> vezoraColors.warning
                            else -> vezoraColors.goldPrimary
                        }
                        Text(
                            text = "${(ratio * 100).toInt()}% used",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = barColor
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${MoneyUtils.formatCompactPhp(state.monthExpenseCentavos)} / ${MoneyUtils.formatCompactPhp(state.monthlyBudgetLimitCentavos)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("Not set", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = vezoraColors.goldPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Set a limit in Plan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VezoraCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Text(strings.savingsProgress, style = MaterialTheme.typography.labelLarge, color = vezoraColors.income)
                    Spacer(modifier = Modifier.height(6.dp))
                    val ratio = MoneyUtils.calculatePercentage(state.totalSavingsCentavos, state.totalSavingsTargetCentavos)
                    Text(
                        text = MoneyUtils.formatCompactPhp(state.totalSavingsCentavos),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = vezoraColors.income
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.totalSavingsTargetCentavos > 0L) {
                            "${(ratio * 100).toInt()}% of ${MoneyUtils.formatCompactPhp(state.totalSavingsTargetCentavos)}"
                        } else {
                            "Create a goal in Plan"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Income vs Expense Monthly Overview Chart
        item {
            VezoraCard(modifier = Modifier.fillMaxWidth()) {
                Text(strings.incomeVsExpense, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "6-Month Cash Flow Overview",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                IncomeExpenseBarChart(points = state.monthlySeries)
            }
        }

        // Expense Breakdown Donut
        item {
            VezoraCard(modifier = Modifier.fillMaxWidth()) {
                Text(strings.expenseBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                ExpenseDonutChart(slices = state.expenseBreakdown, totalCentavos = state.monthExpenseCentavos)
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentTransactions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenAllTransactions) {
                    Text("See All", color = vezoraColors.goldPrimary, maxLines = 1, softWrap = false)
                }
            }
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "Ready for Your First Entry",
                    subtitle = strings.noTransactionsYet,
                    actionLabel = strings.quickAdd,
                    onAction = onQuickAdd
                )
            }
        } else {
            items(state.transactions.take(6), key = { it.id }) { tx ->
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    TransactionRowItem(
                        tx = tx,
                        category = categoryMap[tx.categoryId],
                        wallet = walletMap[tx.walletId],
                        targetWallet = tx.targetWalletId?.let { walletMap[it] },
                        onClick = { onEditTransaction(tx) }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun SummaryMetricPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
