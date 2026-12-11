package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.BudgetWithProgress
import com.example.ui.VezoraUiState
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.HeaderAddButton
import com.example.ui.components.VezoraCard
import com.example.ui.strings.AppStrings
import com.example.ui.theme.LocalVezoraColors
import com.example.util.DateUtils
import com.example.util.MoneyUtils

@Composable
fun PlanningScreen(
    state: VezoraUiState,
    strings: AppStrings,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onAdjustGoal: (Long, Long, Boolean, Long?, String) -> Unit,
    onCreateChallenge: (SavingsChallengeEntity) -> Unit,
    onCheckInChallenge: (Long, Long?, Long?) -> Unit,
    onSaveDebt: (DebtEntity) -> Unit,
    onDeleteDebt: (DebtEntity) -> Unit,
    onRecordDebtPayment: (Long, Long, Long?, String) -> Unit,
    onSaveBill: (BillEntity) -> Unit,
    onDeleteBill: (BillEntity) -> Unit,
    onMarkBillPaid: (BillEntity, Long?) -> Unit,
    onSaveSubscription: (SubscriptionEntity) -> Unit,
    onDeleteSubscription: (SubscriptionEntity) -> Unit,
    onToggleSubscriptionStatus: (SubscriptionEntity) -> Unit,
    onPaySubscriptionCycle: (SubscriptionEntity, Long) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.budgetsTab,
        strings.goalsTab,
        strings.challengesTab,
        strings.debtsTab,
        strings.billsSubsTab
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = LocalVezoraColors.current.goldPrimary
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("plan_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> BudgetsTabContent(state, onSaveBudget, onDeleteBudget)
            1 -> SavingsGoalsTabContent(state, onSaveGoal, onDeleteGoal, onAdjustGoal)
            2 -> ChallengesTabContent(state, onCreateChallenge, onCheckInChallenge)
            3 -> DebtsTabContent(state, onSaveDebt, onDeleteDebt, onRecordDebtPayment)
            4 -> BillsAndSubsTabContent(
                state = state,
                onSaveBill = onSaveBill,
                onDeleteBill = onDeleteBill,
                onMarkBillPaid = onMarkBillPaid,
                onSaveSubscription = onSaveSubscription,
                onDeleteSubscription = onDeleteSubscription,
                onToggleSubscriptionStatus = onToggleSubscriptionStatus,
                onPaySubscriptionCycle = onPaySubscriptionCycle
            )
        }
    }
}

@Composable
private fun BudgetsTabContent(
    state: VezoraUiState,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateBudgetDialog(
            categories = state.categories.filter { it.type == CategoryTypes.EXPENSE },
            onDismiss = { showCreateDialog = false },
            onSave = {
                onSaveBudget(it)
                showCreateDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Budget Planner", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Alerts trigger automatically at 50%, 80% & 100%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HeaderAddButton(
                    label = "Add",
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_budget_button")
                )
            }
        }

        if (state.budgetsWithProgress.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No Budgets Configured",
                    subtitle = "Create a monthly, weekly, daily, or category spending cap to stay ahead of bills.",
                    actionLabel = "Create Budget",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(state.budgetsWithProgress, key = { it.budget.id }) { item ->
                BudgetProgressCard(item = item, onDelete = { onDeleteBudget(item.budget) })
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun BudgetProgressCard(
    item: BudgetWithProgress,
    onDelete: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val pct = (item.ratio * 100).toInt()
    val statusColor = when {
        item.ratio >= 1f -> vezoraColors.expense
        item.ratio >= 0.8f -> vezoraColors.warning
        item.ratio >= 0.5f -> vezoraColors.goldPrimary
        else -> vezoraColors.income
    }
    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = item.ratio >= 0.8f) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.budget.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${item.budget.period} • ${item.categoryName ?: "All Expenses"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AssistChip(
                onClick = {},
                label = { Text("$pct%", color = statusColor, fontWeight = FontWeight.Bold) }
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete budget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { item.ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = statusColor
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Spent: ${MoneyUtils.formatPhp(item.spentCentavos)}", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (item.remainingCentavos >= 0) {
                    "Left: ${MoneyUtils.formatPhp(item.remainingCentavos)}"
                } else {
                    "Over by ${MoneyUtils.formatPhp(-item.remainingCentavos)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.remainingCentavos >= 0) vezoraColors.income else vezoraColors.expense,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CreateBudgetDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (BudgetEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var limitText by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(BudgetPeriods.MONTHLY) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Spending Budget", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Budget Title (e.g. Monthly Living)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it; error = null },
                    label = { Text("Limit (₱ PHP)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Period", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(BudgetPeriods.MONTHLY, BudgetPeriods.WEEKLY, BudgetPeriods.DAILY).forEach { p ->
                        FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Text("Category Scope", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = selectedCategoryId == null, onClick = { selectedCategoryId = null }, label = { Text("All Expenses") })
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(selected = selectedCategoryId == cat.id, onClick = { selectedCategoryId = cat.id }, label = { Text(cat.name) })
                    }
                }
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save Budget",
                onClick = {
                    val limit = MoneyUtils.parseToCentavos(limitText)
                    if (limit == null || limit <= 0L) {
                        error = "Enter a positive ₱ budget limit."
                        return@GoldPrimaryButton
                    }
                    val title = name.trim().ifEmpty {
                        categories.firstOrNull { it.id == selectedCategoryId }?.name?.let { "$it Budget" } ?: "$period Budget"
                    }
                    onSave(BudgetEntity(name = title, period = period, categoryId = selectedCategoryId, limitCentavos = limit))
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SavingsGoalsTabContent(
    state: VezoraUiState,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onAdjustGoal: (Long, Long, Boolean, Long?, String) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var showCreateGoal by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) }

    if (showCreateGoal) {
        CreateGoalDialog(
            onDismiss = { showCreateGoal = false },
            onSave = {
                onSaveGoal(it)
                showCreateGoal = false
            }
        )
    }

    adjustTarget?.let { (goal, isDeposit) ->
        AdjustGoalDialog(
            goal = goal,
            isDeposit = isDeposit,
            wallets = state.wallets,
            onDismiss = { adjustTarget = null },
            onConfirm = { amount, walletId, note ->
                onAdjustGoal(goal.id, amount, isDeposit, walletId, note)
                adjustTarget = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Savings Goals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Saved: ${MoneyUtils.formatPhp(state.totalSavingsCentavos)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = vezoraColors.income
                    )
                }
                HeaderAddButton(
                    label = "New Goal",
                    onClick = { showCreateGoal = true },
                    modifier = Modifier.testTag("add_goal_button")
                )
            }
        }

        if (state.savingsGoals.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "Build Your Savings Vault",
                    subtitle = "Create Emergency Fund, Laptop, Car, House, Vacation, or custom ₱ goals.",
                    actionLabel = "Create Savings Goal",
                    onAction = { showCreateGoal = true }
                )
            }
        } else {
            items(state.savingsGoals, key = { it.id }) { goal ->
                val ratio = MoneyUtils.calculatePercentage(goal.currentAmountCentavos, goal.targetAmountCentavos)
                VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = goal.isCompleted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${goal.goalType} • Target ${DateUtils.formatShortDate(goal.targetDateMillis)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (goal.isCompleted) {
                            AssistChip(onClick = {}, label = { Text("COMPLETED", color = vezoraColors.income) })
                        }
                        IconButton(onClick = { onDeleteGoal(goal) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete goal")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = if (goal.isCompleted) vezoraColors.income else vezoraColors.goldPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${MoneyUtils.formatPhp(goal.currentAmountCentavos)} / ${MoneyUtils.formatPhp(goal.targetAmountCentavos)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("${(ratio * 100).toInt()}%", color = vezoraColors.goldPrimary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { adjustTarget = goal to true },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = vezoraColors.income)
                        ) {
                            Text("Deposit", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { adjustTarget = goal to false },
                            enabled = goal.currentAmountCentavos > 0L,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Text("Withdraw")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun CreateGoalDialog(
    onDismiss: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit
) {
    val presets = listOf("Emergency Fund", "New Phone", "Laptop", "Vacation", "Car", "House", "Custom")
    var selectedType by remember { mutableStateOf(presets.first()) }
    var name by remember { mutableStateOf("Emergency Fund") }
    var targetText by remember { mutableStateOf("") }
    var monthsAhead by remember { mutableIntStateOf(6) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Goal", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        FilterChip(
                            selected = selectedType == preset,
                            onClick = {
                                selectedType = preset
                                if (preset != "Custom") name = preset
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it; error = null },
                    label = { Text("Target Amount (₱ PHP)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Target Horizon", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 6, 12, 24).forEach { m ->
                        FilterChip(selected = monthsAhead == m, onClick = { monthsAhead = m }, label = { Text("${m}m") })
                    }
                }
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Create Goal",
                onClick = {
                    val target = MoneyUtils.parseToCentavos(targetText)
                    if (target == null || target <= 0L || name.isBlank()) {
                        error = "Enter a valid goal name and ₱ target."
                        return@GoldPrimaryButton
                    }
                    val targetDate = System.currentTimeMillis() + monthsAhead * 30L * 86_400_000L
                    onSave(
                        SavingsGoalEntity(
                            name = name.trim(),
                            goalType = selectedType.uppercase().replace(" ", "_"),
                            targetAmountCentavos = target,
                            targetDateMillis = targetDate
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdjustGoalDialog(
    goal: SavingsGoalEntity,
    isDeposit: Boolean,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf<Long?>(wallets.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDeposit) "Deposit to ${goal.name}" else "Withdraw from ${goal.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (₱ PHP)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Source / Destination Wallet (optional)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = selectedWalletId == null, onClick = { selectedWalletId = null }, label = { Text("No Wallet Link") })
                    }
                    items(wallets, key = { it.id }) { w ->
                        FilterChip(selected = selectedWalletId == w.id, onClick = { selectedWalletId = w.id }, label = { Text(w.name) })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = if (isDeposit) "Confirm Deposit" else "Confirm Withdrawal",
                onClick = {
                    val amt = MoneyUtils.parseToCentavos(amountText)
                    if (amt == null || amt <= 0L) {
                        error = "Enter a valid positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    onConfirm(amt, selectedWalletId, note.trim())
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ChallengesTabContent(
    state: VezoraUiState,
    onCreateChallenge: (SavingsChallengeEntity) -> Unit,
    onCheckInChallenge: (Long, Long?, Long?) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var showCreateCustom by remember { mutableStateOf(false) }

    if (showCreateCustom) {
        CreateCustomChallengeDialog(
            onDismiss = { showCreateCustom = false },
            onSave = {
                onCreateChallenge(it)
                showCreateCustom = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Savings Challenges", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Build consistent ₱ saving habits", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HeaderAddButton(
                    label = "Custom",
                    onClick = { showCreateCustom = true },
                    modifier = Modifier.testTag("add_challenge_button")
                )
            }
        }

        items(state.savingsChallenges, key = { it.id }) { ch ->
            val ratio = MoneyUtils.calculatePercentage(ch.savedAmountCentavos, ch.targetAmountCentavos)
            val remaining = (ch.targetAmountCentavos - ch.savedAmountCentavos).coerceAtLeast(0L)

            VezoraCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${ch.completedSteps}/${ch.totalSteps} steps • ${MoneyUtils.formatPhp(ch.stepAmountCentavos)}/step",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = vezoraColors.goldPrimary
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Saved: ${MoneyUtils.formatPhp(ch.savedAmountCentavos)}", color = vezoraColors.income, fontWeight = FontWeight.SemiBold)
                    Text("Left: ${MoneyUtils.formatPhp(remaining)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))

                if (!ch.isCompleted) {
                    GoldPrimaryButton(
                        text = "Log Step (+${MoneyUtils.formatCompactPhp(ch.stepAmountCentavos)})",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onCheckInChallenge(ch.id, null, null) }
                    )
                } else {
                    Text("Challenge Completed! 🎉", color = vezoraColors.income, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (state.savingsLogs.isNotEmpty()) {
            item {
                Text("Savings History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(state.savingsLogs.take(10), key = { it.id }) { log ->
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(log.note.ifBlank { if (log.isDeposit) "Savings Deposit" else "Savings Withdrawal" }, fontWeight = FontWeight.Medium)
                            Text(DateUtils.formatShortDate(log.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${if (log.isDeposit) "+" else "-"}${MoneyUtils.formatPhp(log.amountCentavos)}",
                            color = if (log.isDeposit) vezoraColors.income else vezoraColors.expense,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun CreateCustomChallengeDialog(
    onDismiss: () -> Unit,
    onSave: (SavingsChallengeEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("30") }
    var stepAmountText by remember { mutableStateOf("100") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Savings Challenge", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Challenge Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it },
                    label = { Text("Total Steps / Days") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stepAmountText,
                    onValueChange = { stepAmountText = it },
                    label = { Text("Amount per Step (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Start Challenge",
                onClick = {
                    val steps = stepsText.toIntOrNull()
                    val stepAmt = MoneyUtils.parseToCentavos(stepAmountText)
                    if (title.isBlank() || steps == null || steps <= 0 || stepAmt == null || stepAmt <= 0L) {
                        error = "Enter valid title, positive steps, and ₱ amount."
                        return@GoldPrimaryButton
                    }
                    onSave(
                        SavingsChallengeEntity(
                            title = title.trim(),
                            challengeType = "CUSTOM",
                            targetAmountCentavos = stepAmt * steps,
                            totalSteps = steps,
                            stepAmountCentavos = stepAmt,
                            isPremium = false
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
