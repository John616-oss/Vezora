package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.VezoraUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalVezoraColors
import com.example.util.MoneyUtils

@Composable
fun TransactionsScreen(
    state: VezoraUiState,
    onAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onCreateCategory: (name: String, type: String, iconName: String, colorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") }
    var selectedWalletId by remember { mutableStateOf<Long?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    val filtered = remember(state.transactions, searchQuery, selectedTypeFilter, selectedWalletId, categoryMap) {
        state.transactions.filter { tx ->
            val typeOk = selectedTypeFilter == "ALL" || tx.type == selectedTypeFilter
            val walletOk = selectedWalletId == null || tx.walletId == selectedWalletId || tx.targetWalletId == selectedWalletId
            val q = searchQuery.trim()
            val catName = categoryMap[tx.categoryId]?.name.orEmpty()
            val searchOk = q.isEmpty() ||
                tx.description.contains(q, ignoreCase = true) ||
                tx.notes.contains(q, ignoreCase = true) ||
                catName.contains(q, ignoreCase = true)
            typeOk && walletOk && searchOk
        }
    }

    val filteredIncome = remember(filtered) {
        filtered.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
    }
    val filteredExpense = remember(filtered) {
        filtered.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            categories = state.categories,
            onDismiss = { showCategoryManager = false },
            onCreateCategory = onCreateCategory,
            onDeleteCategory = onDeleteCategory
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaction Ledger",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showCategoryManager = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("manage_categories_button")
                    ) {
                        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Categories", maxLines = 1, softWrap = false)
                    }
                    IconButton(
                        onClick = onAddTransaction,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ledger_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Transaction", tint = vezoraColors.goldPrimary)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search merchant, category, or notes...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val typeFilters = listOf(
                    "ALL" to "All",
                    TransactionTypes.INCOME to "Income",
                    TransactionTypes.EXPENSE to "Expenses",
                    TransactionTypes.TRANSFER to "Transfers"
                )
                items(typeFilters) { (key, label) ->
                    FilterChip(
                        selected = selectedTypeFilter == key,
                        onClick = { selectedTypeFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedWalletId == null,
                        onClick = { selectedWalletId = null },
                        label = { Text("All Wallets") }
                    )
                }
                items(state.wallets, key = { it.id }) { wallet ->
                    FilterChip(
                        selected = selectedWalletId == wallet.id,
                        onClick = { selectedWalletId = if (selectedWalletId == wallet.id) null else wallet.id },
                        label = { Text(wallet.name) }
                    )
                }
            }
        }

        item {
            VezoraCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Filtered Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(MoneyUtils.formatPhp(filteredIncome), style = MaterialTheme.typography.titleMedium, color = vezoraColors.income, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Filtered Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(MoneyUtils.formatPhp(filteredExpense), style = MaterialTheme.typography.titleMedium, color = vezoraColors.expense, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No Matching Transactions",
                    subtitle = "Record an income, expense, or wallet transfer to build your financial ledger.",
                    actionLabel = "Add Transaction",
                    onAction = onAddTransaction
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    TransactionRowItem(
                        tx = tx,
                        category = categoryMap[tx.categoryId],
                        wallet = walletMap[tx.walletId],
                        targetWallet = tx.targetWalletId?.let { walletMap[it] },
                        onClick = { onEditTransaction(tx) }
                    )
                    if (tx.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tx.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun CategoryManagerDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onCreateCategory: (name: String, type: String, iconName: String, colorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(CategoryTypes.EXPENSE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Categories") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = newType == CategoryTypes.EXPENSE,
                        onClick = { newType = CategoryTypes.EXPENSE },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = newType == CategoryTypes.INCOME,
                        onClick = { newType = CategoryTypes.INCOME },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Custom Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GoldPrimaryButton(
                    text = "Add Category",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = newName.trim().isNotEmpty(),
                    onClick = {
                        val color = if (newType == CategoryTypes.INCOME) 0xFF45C48AL else 0xFFE7C77AL
                        onCreateCategory(newName.trim(), newType, "category", color)
                        newName = ""
                    }
                )
                HorizontalDivider()
                val customCats = categories.filter { it.isCustom }
                if (customCats.isEmpty()) {
                    Text("No custom categories added yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    customCats.take(6).forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${cat.name} (${cat.type})", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { onDeleteCategory(cat) }) { Text("Remove") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
