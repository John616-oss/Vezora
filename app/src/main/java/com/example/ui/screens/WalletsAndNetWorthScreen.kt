package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.VezoraUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalVezoraColors
import com.example.util.MoneyUtils

@Composable
fun WalletsAndNetWorthScreen(
    state: VezoraUiState,
    onSaveWallet: (name: String, type: String, balanceCentavos: Long, colorHex: Long, editing: WalletEntity?) -> Unit,
    onDeleteWallet: (WalletEntity) -> Unit,
    onOpenTransfer: () -> Unit,
    onSaveAsset: (AssetEntity) -> Unit,
    onDeleteAsset: (AssetEntity) -> Unit,
    onSaveLiability: (LiabilityEntity) -> Unit,
    onDeleteLiability: (LiabilityEntity) -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showWalletDialog by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var inspectingWallet by remember { mutableStateOf<WalletEntity?>(null) }

    var showAssetDialog by remember { mutableStateOf(false) }
    var showLiabilityDialog by remember { mutableStateOf(false) }

    if (showWalletDialog) {
        WalletEditorDialog(
            editing = editingWallet,
            onDismiss = { showWalletDialog = false; editingWallet = null },
            onSave = { name, type, balance, color ->
                onSaveWallet(name, type, balance, color, editingWallet)
                showWalletDialog = false
                editingWallet = null
            }
        )
    }

    inspectingWallet?.let { wallet ->
        WalletHistoryDialog(
            wallet = wallet,
            transactions = state.transactions.filter { it.walletId == wallet.id || it.targetWalletId == wallet.id },
            categories = state.categories.associateBy { it.id },
            wallets = state.wallets.associateBy { it.id },
            onEdit = {
                editingWallet = wallet
                inspectingWallet = null
                showWalletDialog = true
            },
            onDelete = {
                onDeleteWallet(wallet)
                inspectingWallet = null
            },
            onDismiss = { inspectingWallet = null }
        )
    }

    if (showAssetDialog) {
        AssetLiabilityDialog(
            title = "Add Asset",
            types = listOf("CASH", "BANK", "SAVINGS", "INVESTMENT", "OTHER"),
            onDismiss = { showAssetDialog = false },
            onConfirm = { name, type, amount, notes ->
                onSaveAsset(AssetEntity(name = name, assetType = type, valueCentavos = amount, notes = notes))
                showAssetDialog = false
            }
        )
    }

    if (showLiabilityDialog) {
        AssetLiabilityDialog(
            title = "Add Liability",
            types = listOf("LOAN", "CREDIT_CARD", "PERSONAL_DEBT", "OTHER"),
            onDismiss = { showLiabilityDialog = false },
            onConfirm = { name, type, amount, notes ->
                onSaveLiability(LiabilityEntity(name = name, liabilityType = type, amountCentavos = amount, notes = notes))
                showLiabilityDialog = false
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Wallets") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Net Worth") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Total Wallet Balance", style = MaterialTheme.typography.labelLarge, color = vezoraColors.goldPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(MoneyUtils.formatPhp(state.totalBalanceCentavos), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GoldPrimaryButton(
                                text = "Add Wallet",
                                icon = Icons.Default.Add,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_wallet_button"),
                                onClick = { editingWallet = null; showWalletDialog = true }
                            )
                            OutlinedButton(
                                onClick = onOpenTransfer,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wallet_transfer_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Transfer")
                            }
                        }
                    }
                }

                items(state.wallets, key = { it.id }) { wallet ->
                    VezoraCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { inspectingWallet = wallet }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(
                                    imageVector = categoryIconForName(wallet.iconName),
                                    contentDescription = wallet.name,
                                    tint = vezoraColors.goldPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(wallet.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(wallet.walletType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = MoneyUtils.formatPhp(wallet.balanceCentavos),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (wallet.balanceCentavos >= 0) vezoraColors.income else vezoraColors.expense,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                        Text("Net Worth (Assets − Liabilities)", style = MaterialTheme.typography.labelLarge, color = vezoraColors.goldPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(MoneyUtils.formatPhp(state.netWorthCentavos), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Total Assets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyUtils.formatPhp(state.totalAssetsCentavos), style = MaterialTheme.typography.titleMedium, color = vezoraColors.income, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Liabilities", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyUtils.formatPhp(state.totalLiabilitiesCentavos), style = MaterialTheme.typography.titleMedium, color = vezoraColors.expense, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Historical Net Worth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        GoldTrendLineChart(
                            labels = state.monthlySeries.map { it.label },
                            valuesCentavos = state.monthlySeries.map { it.netWorthCentavos }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Additional Assets",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showAssetDialog = true }) {
                            Text("+ Add Asset", color = vezoraColors.goldPrimary, maxLines = 1, softWrap = false)
                        }
                    }
                }

                if (state.assets.isEmpty()) {
                    item {
                        VezoraCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Wallet balances & savings goals are automatically included. Add investments, property, or other assets above.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(state.assets, key = { it.id }) { asset ->
                        VezoraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asset.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(asset.assetType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(MoneyUtils.formatPhp(asset.valueCentavos), color = vezoraColors.income, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onDeleteAsset(asset) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete asset", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Liabilities",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showLiabilityDialog = true }) {
                            Text("+ Add Liability", color = vezoraColors.expense, maxLines = 1, softWrap = false)
                        }
                    }
                }

                if (state.liabilities.isEmpty()) {
                    item {
                        VezoraCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No manual loans or credit card balances recorded. Active borrowed debts are included automatically.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(state.liabilities, key = { it.id }) { liability ->
                        VezoraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(liability.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(liability.liabilityType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(MoneyUtils.formatPhp(liability.amountCentavos), color = vezoraColors.expense, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onDeleteLiability(liability) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete liability", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun WalletEditorDialog(
    editing: WalletEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long) -> Unit
) {
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var walletType by remember { mutableStateOf(editing?.walletType ?: WalletTypes.CASH) }
    var balanceText by remember { mutableStateOf(editing?.let { MoneyUtils.formatEditableAmount(it.balanceCentavos) } ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Create Wallet" else "Edit Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Wallet Name") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(WalletTypes.CASH, WalletTypes.GCASH, WalletTypes.MAYA, WalletTypes.BANK, WalletTypes.SAVINGS, WalletTypes.CUSTOM)) { t ->
                        FilterChip(selected = walletType == t, onClick = { walletType = t }, label = { Text(t) })
                    }
                }
                if (editing == null) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("Initial Balance (₱)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val bal = MoneyUtils.parseToCentavos(balanceText) ?: 0L
                    onSave(name.trim(), walletType, bal, 0xFFE7C77AL)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WalletHistoryDialog(
    wallet: WalletEntity,
    transactions: List<TransactionEntity>,
    categories: Map<Long, CategoryEntity>,
    wallets: Map<Long, WalletEntity>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(wallet.name)
                Row {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit wallet") }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete wallet") }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Current Balance: ${MoneyUtils.formatPhp(wallet.balanceCentavos)}", fontWeight = FontWeight.Bold)
                HorizontalDivider()
                if (transactions.isEmpty()) {
                    Text("No transactions for this wallet yet.")
                } else {
                    transactions.take(8).forEach { tx ->
                        TransactionRowItem(
                            tx = tx,
                            category = categories[tx.categoryId],
                            wallet = wallets[tx.walletId],
                            targetWallet = tx.targetWalletId?.let { wallets[it] },
                            onClick = {}
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AssetLiabilityDialog(
    title: String,
    types: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(types.first()) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(types) { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₱)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty() && (MoneyUtils.parseToCentavos(amountText) ?: 0L) > 0L,
                onClick = {
                    val amt = MoneyUtils.parseToCentavos(amountText) ?: 0L
                    onConfirm(name.trim(), type, amt, notes.trim())
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
