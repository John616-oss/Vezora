package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTypes
import com.example.ui.CategorySlice
import com.example.ui.VezoraUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalVezoraColors
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialCalendarScreen(
    state: VezoraUiState,
    onBack: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val initialCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }

    val selectedDayMillis = remember(displayYear, displayMonth, selectedDay) {
        DateUtils.dayMillis(displayYear, displayMonth, selectedDay.coerceAtMost(DateUtils.daysInMonth(displayYear, displayMonth)))
    }
    val selectedDayKey = remember(selectedDayMillis) { DateUtils.formatDayKey(selectedDayMillis) }

    val txByDay = remember(state.transactions) {
        state.transactions.groupBy { DateUtils.formatDayKey(it.timestampMillis) }
    }
    val billsByDay = remember(state.bills) {
        state.bills.groupBy { DateUtils.formatDayKey(it.dueDateMillis) }
    }
    val subsByDay = remember(state.subscriptions) {
        state.subscriptions.groupBy { DateUtils.formatDayKey(it.nextDueDateMillis) }
    }
    val debtsByDay = remember(state.debts) {
        state.debts.filter { it.dueDateMillis != null }.groupBy { DateUtils.formatDayKey(it.dueDateMillis!!) }
    }
    val goalsByDay = remember(state.savingsGoals) {
        state.savingsGoals.groupBy { DateUtils.formatDayKey(it.targetDateMillis) }
    }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Calendar", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (displayMonth == 0) {
                                displayMonth = 11; displayYear -= 1
                            } else {
                                displayMonth -= 1
                            }
                            selectedDay = 1
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = DateUtils.formatMonthYear(DateUtils.dayMillis(displayYear, displayMonth, 1)),
                            style = MaterialTheme.typography.titleMedium,
                            color = vezoraColors.goldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = {
                            if (displayMonth == 11) {
                                displayMonth = 0; displayYear += 1
                            } else {
                                displayMonth += 1
                            }
                            selectedDay = 1
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val daysInMonth = DateUtils.daysInMonth(displayYear, displayMonth)
                    val offset = DateUtils.firstDayOfWeekOffset(displayYear, displayMonth)
                    val totalCells = offset + daysInMonth
                    val rows = (totalCells + 6) / 7

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0..6) {
                                    val idx = r * 7 + c
                                    val dayNum = idx - offset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val key = DateUtils.formatDayKey(DateUtils.dayMillis(displayYear, displayMonth, dayNum))
                                        val dayTxs = txByDay[key].orEmpty()
                                        val hasIncome = dayTxs.any { it.type == TransactionTypes.INCOME }
                                        val hasExpense = dayTxs.any { it.type == TransactionTypes.EXPENSE }
                                        val hasObligation = billsByDay.containsKey(key) || subsByDay.containsKey(key) ||
                                            debtsByDay.containsKey(key) || goalsByDay.containsKey(key)
                                        val isSelected = selectedDay == dayNum

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSelected) vezoraColors.goldPrimary.copy(alpha = 0.2f)
                                                    else MaterialTheme.colorScheme.background.copy(alpha = 0.25f)
                                                )
                                                .then(
                                                    if (isSelected) Modifier.border(1.dp, vezoraColors.goldPrimary, RoundedCornerShape(10.dp))
                                                    else Modifier
                                                )
                                                .clickable { selectedDay = dayNum },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (hasIncome) Box(Modifier.size(5.dp).clip(CircleShape).background(vezoraColors.income))
                                                    if (hasExpense) Box(Modifier.size(5.dp).clip(CircleShape).background(vezoraColors.expense))
                                                    if (hasObligation) Box(Modifier.size(5.dp).clip(CircleShape).background(vezoraColors.goldPrimary))
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LegendDot(vezoraColors.income, "Income")
                        LegendDot(vezoraColors.expense, "Expense")
                        LegendDot(vezoraColors.goldPrimary, "Due / Milestone")
                    }
                }
            }

            item {
                Text(
                    text = DateUtils.formatDate(selectedDayMillis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            val dayTxs = txByDay[selectedDayKey].orEmpty()
            val dayBills = billsByDay[selectedDayKey].orEmpty()
            val daySubs = subsByDay[selectedDayKey].orEmpty()
            val dayDebts = debtsByDay[selectedDayKey].orEmpty()
            val dayGoals = goalsByDay[selectedDayKey].orEmpty()

            if (dayTxs.isEmpty() && dayBills.isEmpty() && daySubs.isEmpty() && dayDebts.isEmpty() && dayGoals.isEmpty()) {
                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No transactions, bills, renewals, or debt due dates scheduled for this day.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(dayTxs, key = { "tx_${it.id}" }) { tx ->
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
                items(dayBills, key = { "bill_${it.id}" }) { bill ->
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Bill Due: ${bill.title}", fontWeight = FontWeight.Bold)
                        Text("${MoneyUtils.formatPhp(bill.amountCentavos)} • ${if (bill.isPaid) "Paid" else "Unpaid"}")
                    }
                }
                items(daySubs, key = { "sub_${it.id}" }) { sub ->
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Subscription Renewal: ${sub.name}", fontWeight = FontWeight.Bold)
                        Text("${MoneyUtils.formatPhp(sub.amountCentavos)} (${sub.billingCycle})")
                    }
                }
                items(dayDebts, key = { "debt_${it.id}" }) { debt ->
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Debt Due (${debt.direction}): ${debt.personName}", fontWeight = FontWeight.Bold)
                        Text("Remaining: ${MoneyUtils.formatPhp((debt.totalAmountCentavos - debt.paidAmountCentavos).coerceAtLeast(0L))}")
                    }
                }
                items(dayGoals, key = { "goal_${it.id}" }) { goal ->
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Savings Goal Target: ${goal.name}", fontWeight = FontWeight.Bold)
                        Text("${MoneyUtils.formatPhp(goal.currentAmountCentavos)} / ${MoneyUtils.formatPhp(goal.targetAmountCentavos)}")
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsAnalyticsScreen(
    state: VezoraUiState,
    onExportCsv: (Uri, List<TransactionEntity>) -> Unit,
    onExportPdf: (Uri, String, List<TransactionEntity>) -> Unit,
    onBack: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var selectedPeriod by remember { mutableStateOf("MONTHLY") }
    var customStartMillis by remember { mutableStateOf(DateUtils.startOfMonth()) }
    var customEndMillis by remember { mutableStateOf(DateUtils.endOfDay()) }
    var showRangePicker by remember { mutableStateOf(false) }

    val periodTransactions = remember(state.transactions, selectedPeriod, customStartMillis, customEndMillis) {
        val now = System.currentTimeMillis()
        val (start, end) = when (selectedPeriod) {
            "DAILY" -> DateUtils.startOfDay(now) to DateUtils.endOfDay(now)
            "WEEKLY" -> DateUtils.startOfWeek(now) to DateUtils.endOfDay(now)
            "YEARLY" -> DateUtils.startOfYear(now) to DateUtils.endOfDay(now)
            "CUSTOM" -> customStartMillis to customEndMillis
            else -> DateUtils.startOfMonth(now) to DateUtils.endOfMonth(now)
        }
        state.transactions.filter { it.timestampMillis in start..end }
    }

    val periodIncome = periodTransactions.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
    val periodExpense = periodTransactions.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

    val periodSlices = remember(periodTransactions, categoryMap, periodExpense) {
        periodTransactions
            .filter { it.type == TransactionTypes.EXPENSE }
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val sum = list.sumOf { it.amountCentavos }
                val cat = categoryMap[catId]
                CategorySlice(
                    categoryId = catId,
                    name = cat?.name ?: "Other",
                    colorHex = cat?.colorHex ?: 0xFFE7C77AL,
                    amountCentavos = sum,
                    percentage = MoneyUtils.calculatePercentage(sum, periodExpense)
                )
            }
            .sortedByDescending { it.amountCentavos }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv(uri, periodTransactions)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) onExportPdf(uri, "$selectedPeriod Report", periodTransactions)
    }

    if (showRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedStartDateMillis?.let { customStartMillis = DateUtils.startOfDay(it) }
                    pickerState.selectedEndDateMillis?.let { customEndMillis = DateUtils.endOfDay(it) }
                    selectedPeriod = "CUSTOM"
                    showRangePicker = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("Cancel") } }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reports & Analytics", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEach { p ->
                        FilterChip(
                            selected = selectedPeriod == p,
                            onClick = { selectedPeriod = p },
                            label = { Text(p.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                    FilterChip(
                        selected = selectedPeriod == "CUSTOM",
                        onClick = { showRangePicker = true },
                        label = { Text("Range") }
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    VezoraCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Text("Income", style = MaterialTheme.typography.labelLarge, color = vezoraColors.income)
                        Text(MoneyUtils.formatPhp(periodIncome), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = vezoraColors.income)
                    }
                    VezoraCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Text("Expenses", style = MaterialTheme.typography.labelLarge, color = vezoraColors.expense)
                        Text(MoneyUtils.formatPhp(periodExpense), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = vezoraColors.expense)
                    }
                }
            }

            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Spending by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    ExpenseDonutChart(slices = periodSlices, totalCentavos = periodExpense)
                }
            }

            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Income vs Expenses Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseBarChart(points = state.monthlySeries)
                }
            }

            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Net Worth & Wealth Trajectory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    GoldTrendLineChart(
                        labels = state.monthlySeries.map { it.label },
                        valuesCentavos = state.monthlySeries.map { it.netWorthCentavos }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { csvLauncher.launch("vezora_report_${selectedPeriod.lowercase()}.csv") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_csv_button")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    GoldPrimaryButton(
                        text = "Export PDF",
                        icon = Icons.Default.PictureAsPdf,
                        modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                        onClick = {
                            pdfLauncher.launch("vezora_statement_${selectedPeriod.lowercase()}.pdf")
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}
