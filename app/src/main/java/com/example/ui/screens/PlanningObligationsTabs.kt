package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.example.ui.VezoraUiState
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.HeaderAddButton
import com.example.ui.components.VezoraCard
import com.example.ui.theme.LocalVezoraColors
import com.example.util.DateUtils
import com.example.util.MoneyUtils

@Composable
fun DebtsTabContent(
    state: VezoraUiState,
    onSaveDebt: (DebtEntity) -> Unit,
    onDeleteDebt: (DebtEntity) -> Unit,
    onRecordPayment: (Long, Long, Long?, String) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var directionFilter by remember { mutableStateOf(DebtDirections.BORROWED) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<DebtEntity?>(null) }

    if (showCreateDialog) {
        CreateDebtDialog(
            initialDirection = directionFilter,
            onDismiss = { showCreateDialog = false },
            onSave = {
                onSaveDebt(it)
                showCreateDialog = false
            }
        )
    }

    paymentTarget?.let { debt ->
        RecordDebtPaymentDialog(
            debt = debt,
            wallets = state.wallets,
            onDismiss = { paymentTarget = null },
            onConfirm = { amount, walletId, note ->
                onRecordPayment(debt.id, amount, walletId, note)
                paymentTarget = null
            }
        )
    }

    val filtered = remember(state.debts, directionFilter) {
        state.debts.filter { it.direction == directionFilter }
    }
    val outstanding = filtered.filter { !it.isPaid }.sumOf { (it.totalAmountCentavos - it.paidAmountCentavos).coerceAtLeast(0L) }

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
                    Text("Debt Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (directionFilter == DebtDirections.BORROWED) {
                            "Owed: ${MoneyUtils.formatPhp(outstanding)}"
                        } else {
                            "Receivable: ${MoneyUtils.formatPhp(outstanding)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (directionFilter == DebtDirections.BORROWED) vezoraColors.expense else vezoraColors.income
                    )
                }
                HeaderAddButton(
                    label = "Add",
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_debt_button")
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = directionFilter == DebtDirections.BORROWED,
                    onClick = { directionFilter = DebtDirections.BORROWED },
                    label = { Text("Money Borrowed") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = directionFilter == DebtDirections.LENT,
                    onClick = { directionFilter = DebtDirections.LENT },
                    label = { Text("Money Lent") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No Records Here",
                    subtitle = "Track partial payments, due dates, and full settlement history.",
                    actionLabel = "Add Debt Record",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { debt ->
                val remaining = (debt.totalAmountCentavos - debt.paidAmountCentavos).coerceAtLeast(0L)
                val ratio = MoneyUtils.calculatePercentage(debt.paidAmountCentavos, debt.totalAmountCentavos)
                val payments = state.debtPayments.filter { it.debtId == debt.id }

                VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = !debt.isPaid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(debt.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = debt.dueDateMillis?.let { "Due ${DateUtils.formatShortDate(it)}" } ?: "No due date",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    if (debt.isPaid) "PAID" else "UNPAID",
                                    color = if (debt.isPaid) vezoraColors.income else vezoraColors.warning
                                )
                            }
                        )
                        IconButton(onClick = { onDeleteDebt(debt) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete debt")
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = if (debt.isPaid) vezoraColors.income else vezoraColors.goldPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paid: ${MoneyUtils.formatPhp(debt.paidAmountCentavos)}")
                        Text("Remaining: ${MoneyUtils.formatPhp(remaining)}", fontWeight = FontWeight.Bold)
                    }
                    if (payments.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        payments.take(3).forEach { p ->
                            Text(
                                "• ${DateUtils.formatShortDate(p.paidAtMillis)}: ${MoneyUtils.formatPhp(p.amountCentavos)} ${p.notes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!debt.isPaid) {
                        Spacer(Modifier.height(10.dp))
                        GoldPrimaryButton(
                            text = "Record Partial / Full Payment",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { paymentTarget = debt }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun CreateDebtDialog(
    initialDirection: String,
    onDismiss: () -> Unit,
    onSave: (DebtEntity) -> Unit
) {
    var direction by remember { mutableStateOf(initialDirection) }
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var daysUntilDue by remember { mutableIntStateOf(30) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Debt Record", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == DebtDirections.BORROWED, onClick = { direction = DebtDirections.BORROWED }, label = { Text("Borrowed") })
                    FilterChip(selected = direction == DebtDirections.LENT, onClick = { direction = DebtDirections.LENT }, label = { Text("Lent") })
                }
                OutlinedTextField(value = personName, onValueChange = { personName = it }, label = { Text("Person / Lender Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Total Amount (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 15, 30, 60).forEach { d ->
                        FilterChip(selected = daysUntilDue == d, onClick = { daysUntilDue = d }, label = { Text("${d}d") })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save",
                onClick = {
                    val amt = MoneyUtils.parseToCentavos(amountText)
                    if (personName.isBlank() || amt == null || amt <= 0L) {
                        error = "Enter person name and positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    onSave(
                        DebtEntity(
                            direction = direction,
                            personName = personName.trim(),
                            totalAmountCentavos = amt,
                            dueDateMillis = System.currentTimeMillis() + daysUntilDue * 86_400_000L,
                            notes = notes.trim()
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecordDebtPaymentDialog(
    debt: DebtEntity,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, String) -> Unit
) {
    val remaining = (debt.totalAmountCentavos - debt.paidAmountCentavos).coerceAtLeast(0L)
    var amountText by remember { mutableStateOf(MoneyUtils.formatEditableAmount(remaining)) }
    var selectedWalletId by remember { mutableStateOf<Long?>(wallets.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payment for ${debt.personName}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Payment Amount (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FilterChip(selected = selectedWalletId == null, onClick = { selectedWalletId = null }, label = { Text("Cash/Unlinked") }) }
                    items(wallets, key = { it.id }) { w ->
                        FilterChip(selected = selectedWalletId == w.id, onClick = { selectedWalletId = w.id }, label = { Text(w.name) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Payment Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Confirm Payment",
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
fun BillsAndSubsTabContent(
    state: VezoraUiState,
    onSaveBill: (BillEntity) -> Unit,
    onDeleteBill: (BillEntity) -> Unit,
    onMarkBillPaid: (BillEntity, Long?) -> Unit,
    onSaveSubscription: (SubscriptionEntity) -> Unit,
    onDeleteSubscription: (SubscriptionEntity) -> Unit,
    onToggleSubscriptionStatus: (SubscriptionEntity) -> Unit,
    onPaySubscriptionCycle: (SubscriptionEntity, Long) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var showAddBill by remember { mutableStateOf(false) }
    var showAddSub by remember { mutableStateOf(false) }

    if (showAddBill) {
        CreateBillDialog(
            onDismiss = { showAddBill = false },
            onSave = { onSaveBill(it); showAddBill = false }
        )
    }
    if (showAddSub) {
        CreateSubscriptionDialog(
            onDismiss = { showAddSub = false },
            onSave = { onSaveSubscription(it); showAddSub = false }
        )
    }

    val monthlySubTotal = state.subscriptions
        .filter { it.status == SubscriptionStatuses.ACTIVE }
        .sumOf { if (it.billingCycle == SubscriptionCycles.YEARLY) it.amountCentavos / 12 else it.amountCentavos }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bills section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bills Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Electricity, Water, Internet, Rent & more", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HeaderAddButton(
                    label = "Bill",
                    onClick = { showAddBill = true },
                    modifier = Modifier.testTag("add_bill_button")
                )
            }
        }

        if (state.bills.isEmpty()) {
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No upcoming bills yet. Tap + Bill to track Meralco, Maynilad, Fiber, or Rent.")
                }
            }
        } else {
            items(state.bills, key = { "bill_${it.id}" }) { bill ->
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${bill.billType} • Due ${DateUtils.formatShortDate(bill.dueDateMillis)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(MoneyUtils.formatPhp(bill.amountCentavos), fontWeight = FontWeight.Bold, color = vezoraColors.goldPrimary)
                        IconButton(onClick = { onDeleteBill(bill) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete bill")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (bill.isPaid) {
                        Text("Paid ${bill.paidAtMillis?.let { DateUtils.formatShortDate(it) } ?: ""}", color = vezoraColors.income, fontWeight = FontWeight.SemiBold)
                    } else {
                        GoldPrimaryButton(
                            text = "Mark Paid & Log Expense",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onMarkBillPaid(bill, state.wallets.firstOrNull()?.id) }
                        )
                    }
                }
            }
        }

        // Subscriptions section
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Subscriptions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Est. Monthly: ${MoneyUtils.formatPhp(monthlySubTotal)}", style = MaterialTheme.typography.bodyMedium, color = vezoraColors.goldPrimary)
                }
                HeaderAddButton(
                    label = "Sub",
                    onClick = { showAddSub = true },
                    modifier = Modifier.testTag("add_subscription_button")
                )
            }
        }

        if (state.subscriptions.isEmpty()) {
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No subscriptions tracked yet. Add Netflix, Spotify, YouTube Premium, or Internet plans.")
                }
            }
        } else {
            items(state.subscriptions, key = { "sub_${it.id}" }) { sub ->
                val isActive = sub.status == SubscriptionStatuses.ACTIVE
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${sub.billingCycle} • Renews ${DateUtils.formatShortDate(sub.nextDueDateMillis)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(MoneyUtils.formatPhp(sub.amountCentavos), fontWeight = FontWeight.Bold, color = vezoraColors.goldPrimary)
                        IconButton(onClick = { onDeleteSubscription(sub) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete subscription")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onToggleSubscriptionStatus(sub) },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Text(if (isActive) "Cancel Sub" else "Reactivate")
                        }
                        if (isActive && state.wallets.isNotEmpty()) {
                            Button(
                                onClick = { onPaySubscriptionCycle(sub, state.wallets.first().id) },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Text("Pay Renewal")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun CreateBillDialog(onDismiss: () -> Unit, onSave: (BillEntity) -> Unit) {
    val types = listOf("Electricity", "Water", "Internet", "Mobile Load", "Rent", "Insurance", "Other")
    var selectedType by remember { mutableStateOf(types.first()) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var daysUntilDue by remember { mutableIntStateOf(7) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Bill", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(types) { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bill Name (e.g. Meralco)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 7, 15, 30).forEach { d ->
                        FilterChip(selected = daysUntilDue == d, onClick = { daysUntilDue = d }, label = { Text("In ${d}d") })
                    }
                }
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save Bill",
                onClick = {
                    val amt = MoneyUtils.parseToCentavos(amountText)
                    if (amt == null || amt <= 0L) {
                        error = "Enter a valid positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    onSave(
                        BillEntity(
                            title = title.trim().ifEmpty { selectedType },
                            billType = selectedType.uppercase().replace(" ", "_"),
                            amountCentavos = amt,
                            dueDateMillis = System.currentTimeMillis() + daysUntilDue * 86_400_000L
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateSubscriptionDialog(onDismiss: () -> Unit, onSave: (SubscriptionEntity) -> Unit) {
    val presets = listOf("Netflix", "Spotify", "YouTube Premium", "Internet", "Other")
    var name by remember { mutableStateOf("Netflix") }
    var amountText by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf(SubscriptionCycles.MONTHLY) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { p ->
                        FilterChip(selected = name == p, onClick = { if (p != "Other") name = p }, label = { Text(p) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = cycle == SubscriptionCycles.MONTHLY, onClick = { cycle = SubscriptionCycles.MONTHLY }, label = { Text("Monthly") })
                    FilterChip(selected = cycle == SubscriptionCycles.YEARLY, onClick = { cycle = SubscriptionCycles.YEARLY }, label = { Text("Yearly") })
                }
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save",
                onClick = {
                    val amt = MoneyUtils.parseToCentavos(amountText)
                    if (name.isBlank() || amt == null || amt <= 0L) {
                        error = "Enter service name and positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    val nextDue = System.currentTimeMillis() + (if (cycle == SubscriptionCycles.YEARLY) 365L else 30L) * 86_400_000L
                    onSave(SubscriptionEntity(name = name.trim(), amountCentavos = amt, billingCycle = cycle, nextDueDateMillis = nextDue))
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
