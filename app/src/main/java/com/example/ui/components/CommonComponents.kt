package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.ui.theme.LocalVezoraColors
import com.example.util.DateUtils
import com.example.util.MoneyUtils

@Composable
fun VezoraCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlightGoldBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val borderColor = if (highlightGoldBorder) {
        vezoraColors.goldPrimary.copy(alpha = 0.55f)
    } else {
        vezoraColors.borderSubtle.copy(alpha = 0.65f)
    }
    Card(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val vezoraColors = LocalVezoraColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = vezoraColors.goldPrimary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HeaderAddButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vezoraColors = LocalVezoraColors.current
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = vezoraColors.goldPrimary.copy(alpha = 0.16f),
            contentColor = vezoraColors.goldPrimary
        )
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun EmptyVaultState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    VezoraCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_vault),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(12.dp))
                GoldPrimaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun TransactionRowItem(
    tx: TransactionEntity,
    category: CategoryEntity?,
    wallet: WalletEntity?,
    targetWallet: WalletEntity?,
    onClick: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val (amountColor, prefix) = when (tx.type) {
        TransactionTypes.INCOME -> vezoraColors.income to "+"
        TransactionTypes.EXPENSE -> vezoraColors.expense to "-"
        else -> vezoraColors.goldPrimary to "↔ "
    }
    val subtitle = when (tx.type) {
        TransactionTypes.TRANSFER -> "${wallet?.name ?: "Wallet"} → ${targetWallet?.name ?: "Wallet"} • ${DateUtils.formatShortDate(tx.timestampMillis)}"
        else -> "${category?.name ?: tx.type} • ${wallet?.name ?: "Wallet"} • ${DateUtils.formatShortDate(tx.timestampMillis)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    Color(category?.colorHex ?: 0xFFE7C77AL).copy(alpha = 0.18f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIconForName(
                    if (tx.type == TransactionTypes.TRANSFER) "transfer" else category?.iconName ?: "category"
                ),
                contentDescription = tx.description,
                tint = if (tx.type == TransactionTypes.TRANSFER) vezoraColors.goldPrimary else Color(category?.colorHex ?: 0xFFE7C77AL),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.description,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$prefix${MoneyUtils.formatPhp(tx.amountCentavos)}",
            style = MaterialTheme.typography.titleMedium,
            color = amountColor,
            fontWeight = FontWeight.Bold
        )
    }
}

fun categoryIconForName(name: String): ImageVector = when (name) {
    "work" -> Icons.Default.Work
    "storefront" -> Icons.Default.Storefront
    "laptop" -> Icons.Default.LaptopMac
    "redeem" -> Icons.Default.CardGiftcard
    "trending_up" -> Icons.Default.TrendingUp
    "add_card" -> Icons.Default.AddCard
    "restaurant" -> Icons.Default.Restaurant
    "directions_car" -> Icons.Default.DirectionsCar
    "shopping_bag" -> Icons.Default.ShoppingBag
    "receipt_long" -> Icons.Default.ReceiptLong
    "home" -> Icons.Default.Home
    "movie" -> Icons.Default.Movie
    "medical_services" -> Icons.Default.MedicalServices
    "school" -> Icons.Default.School
    "flight" -> Icons.Default.Flight
    "family_restroom" -> Icons.Default.FamilyRestroom
    "payments" -> Icons.Default.Payments
    "phone_android" -> Icons.Default.PhoneAndroid
    "account_balance_wallet" -> Icons.Default.AccountBalanceWallet
    "account_balance" -> Icons.Default.AccountBalance
    "transfer" -> Icons.AutoMirrored.Filled.CompareArrows
    else -> Icons.Default.Category
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorDialog(
    initialType: String = TransactionTypes.EXPENSE,
    editingTransaction: TransactionEntity? = null,
    prefillMerchant: String? = null,
    prefillAmountCentavos: Long? = null,
    prefillDateMillis: Long? = null,
    prefillReceiptPath: String? = null,
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null
) {
    val vezoraColors = LocalVezoraColors.current
    var selectedType by remember { mutableStateOf(editingTransaction?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(
            when {
                editingTransaction != null -> MoneyUtils.formatEditableAmount(editingTransaction.amountCentavos)
                prefillAmountCentavos != null -> MoneyUtils.formatEditableAmount(prefillAmountCentavos)
                else -> ""
            }
        )
    }
    var description by remember { mutableStateOf(editingTransaction?.description ?: prefillMerchant.orEmpty()) }
    var notes by remember { mutableStateOf(editingTransaction?.notes ?: "") }
    var timestampMillis by remember { mutableStateOf(editingTransaction?.timestampMillis ?: prefillDateMillis ?: System.currentTimeMillis()) }

    val filteredCategories = remember(categories, selectedType) {
        categories.filter {
            it.type == if (selectedType == TransactionTypes.INCOME) CategoryTypes.INCOME else CategoryTypes.EXPENSE
        }
    }
    var selectedCategoryId by remember(selectedType, filteredCategories) {
        mutableStateOf(
            editingTransaction?.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: filteredCategories.firstOrNull()?.id
                ?: 1L
        )
    }
    var selectedWalletId by remember {
        mutableStateOf(editingTransaction?.walletId ?: wallets.firstOrNull()?.id ?: 1L)
    }
    var targetWalletId by remember {
        mutableStateOf(
            editingTransaction?.targetWalletId
                ?: wallets.firstOrNull { it.id != selectedWalletId }?.id
                ?: wallets.firstOrNull()?.id
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { timestampMillis = it }
                    showDatePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction != null) "Edit Transaction" else "Record Transaction",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (editingTransaction != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(editingTransaction) },
                        modifier = Modifier.testTag("delete_transaction_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete transaction", tint = vezoraColors.expense)
                    }
                }
            }

            // Type tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    TransactionTypes.EXPENSE to "Expense",
                    TransactionTypes.INCOME to "Income",
                    TransactionTypes.TRANSFER to "Transfer"
                ).forEach { (typeKey, label) ->
                    val selected = selectedType == typeKey
                    FilterChip(
                        selected = selected,
                        onClick = { selectedType = typeKey },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_type_${typeKey.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text("Amount (₱ PHP)") },
                prefix = { Text("₱ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it; errorMessage = null },
                label = { Text(if (selectedType == TransactionTypes.TRANSFER) "Transfer Label" else "Description / Merchant") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_description_input")
            )

            if (selectedType != TransactionTypes.TRANSFER) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = vezoraColors.goldPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Icon(categoryIconForName(cat.iconName), contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }

            Text(
                text = if (selectedType == TransactionTypes.TRANSFER) "From Wallet" else "Wallet",
                style = MaterialTheme.typography.labelLarge,
                color = vezoraColors.goldPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wallets, key = { it.id }) { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text("${w.name} (${MoneyUtils.formatCompactPhp(w.balanceCentavos)})") }
                    )
                }
            }

            if (selectedType == TransactionTypes.TRANSFER) {
                Text("To Wallet", style = MaterialTheme.typography.labelLarge, color = vezoraColors.goldPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(wallets.filter { it.id != selectedWalletId }, key = { it.id }) { w ->
                        FilterChip(
                            selected = targetWalletId == w.id,
                            onClick = { targetWalletId = w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Date: ${DateUtils.formatDate(timestampMillis)}")
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            errorMessage?.let { msg ->
                Text(msg, color = vezoraColors.expense, style = MaterialTheme.typography.bodyMedium)
            }

            GoldPrimaryButton(
                text = if (editingTransaction != null) "Update Transaction" else "Save Transaction",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_transaction_button"),
                onClick = {
                    val centavos = MoneyUtils.parseToCentavos(amountText)
                    if (centavos == null || centavos <= 0L) {
                        errorMessage = "Enter a valid positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    if (selectedType == TransactionTypes.TRANSFER && (targetWalletId == null || targetWalletId == selectedWalletId)) {
                        errorMessage = "Select a different destination wallet."
                        return@GoldPrimaryButton
                    }
                    val finalDesc = description.trim().ifEmpty {
                        when (selectedType) {
                            TransactionTypes.TRANSFER -> "Wallet Transfer"
                            else -> filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: selectedType
                        }
                    }
                    val tx = TransactionEntity(
                        id = editingTransaction?.id ?: 0L,
                        type = selectedType,
                        amountCentavos = centavos,
                        categoryId = if (selectedType == TransactionTypes.TRANSFER) 0L else selectedCategoryId,
                        walletId = selectedWalletId,
                        targetWalletId = if (selectedType == TransactionTypes.TRANSFER) targetWalletId else null,
                        description = finalDesc,
                        notes = notes.trim(),
                        timestampMillis = timestampMillis,
                        receiptImagePath = editingTransaction?.receiptImagePath ?: prefillReceiptPath,
                        createdAt = editingTransaction?.createdAt ?: System.currentTimeMillis()
                    )
                    onSave(tx)
                }
            )
        }
    }
}

@Composable
fun HeroBalanceBackdrop(modifier: Modifier = Modifier) {
    val startBg = MaterialTheme.colorScheme.background.copy(alpha = 0.90f)
    val midSurface = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    val endCard = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = R.drawable.img_wealth_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.22f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(startBg, midSurface, endCard)
                    )
                )
        )
    }
}

data class VezoraNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

@Composable
fun VezoraBottomBar(
    tabs: List<VezoraNavTab>,
    modifier: Modifier = Modifier
) {
    val vezoraColors = LocalVezoraColors.current
    val dockShape = RoundedCornerShape(28.dp)
    val dockBorderBrush = Brush.horizontalGradient(
        listOf(
            vezoraColors.borderSubtle.copy(alpha = 0.8f),
            vezoraColors.goldPrimary.copy(alpha = 0.55f),
            vezoraColors.borderSubtle.copy(alpha = 0.8f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = vezoraColors.goldPrimary.copy(alpha = 0.25f)
                ),
            shape = dockShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, dockBorderBrush),
            tonalElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.selected
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
                        label = "navIconScale"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) vezoraColors.goldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = spring(stiffness = 500f),
                        label = "navContentColor"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) vezoraColors.goldPrimary.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = spring(stiffness = 500f),
                        label = "navPillColor"
                    )
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (selected) 20.dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = 450f),
                        label = "navIndicatorWidth"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        width = 0.75.dp,
                                        color = vezoraColors.goldPrimary.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = vezoraColors.goldPrimary),
                                onClick = tab.onClick
                            )
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(indicatorWidth)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(vezoraColors.goldPrimary)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .scale(iconScale)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
