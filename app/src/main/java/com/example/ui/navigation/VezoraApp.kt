package com.example.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionTypes
import com.example.ui.VezoraViewModel
import com.example.ui.components.TransactionEditorDialog
import com.example.ui.components.VezoraBottomBar
import com.example.ui.components.VezoraNavTab
import com.example.ui.screens.*
import com.example.ui.strings.VezoraStrings
import com.example.ui.theme.LocalVezoraColors
import com.example.ui.theme.VezoraTheme
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object LedgerRoute
@Serializable object WalletsRoute
@Serializable object PlanRoute
@Serializable object MoreRoute
@Serializable object ReportsRoute
@Serializable object CalendarRoute
@Serializable object ScannerRoute
@Serializable object AiAssistantRoute
@Serializable object AchievementsRoute
@Serializable object SettingsRoute

private data class TopTabItem(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private data class ScannedPrefill(
    val merchant: String,
    val amountCentavos: Long,
    val dateMillis: Long,
    val imagePath: String
)

@Composable
fun VezoraApp(
    viewModel: VezoraViewModel,
    quickAddIntentTrigger: Int
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val extractedReceipt by viewModel.extractedReceipt.collectAsStateWithLifecycle()
    val isScanningReceipt by viewModel.isScanningReceipt.collectAsStateWithLifecycle()
    val cloudUser by viewModel.currentCloudUser.collectAsStateWithLifecycle()
    val cloudBackupsState by viewModel.cloudBackupsState.collectAsStateWithLifecycle()

    val strings = remember(uiState.settings.language) {
        VezoraStrings.forLanguage(uiState.settings.language)
    }

    var splashFinished by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    var showTxDialog by remember { mutableStateOf(false) }
    var txDialogInitialType by remember { mutableStateOf(TransactionTypes.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var scannedPrefill by remember { mutableStateOf<ScannedPrefill?>(null) }

    LaunchedEffect(quickAddIntentTrigger) {
        if (quickAddIntentTrigger > 0) {
            editingTransaction = null
            scannedPrefill = null
            txDialogInitialType = TransactionTypes.EXPENSE
            showTxDialog = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    VezoraTheme(themeMode = uiState.settings.themeMode) {
        if (showPrivacyDialog) {
            PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
        }

        if (showTxDialog) {
            TransactionEditorDialog(
                initialType = txDialogInitialType,
                editingTransaction = editingTransaction,
                prefillMerchant = scannedPrefill?.merchant,
                prefillAmountCentavos = scannedPrefill?.amountCentavos,
                prefillDateMillis = scannedPrefill?.dateMillis,
                prefillReceiptPath = scannedPrefill?.imagePath,
                categories = uiState.categories,
                wallets = uiState.wallets,
                onDismiss = {
                    showTxDialog = false
                    editingTransaction = null
                    scannedPrefill = null
                },
                onSave = { tx ->
                    if (editingTransaction != null) {
                        viewModel.updateTransaction(tx)
                    } else {
                        viewModel.addTransaction(tx)
                    }
                    showTxDialog = false
                    editingTransaction = null
                    scannedPrefill = null
                },
                onDelete = { tx ->
                    viewModel.deleteTransaction(tx)
                    showTxDialog = false
                    editingTransaction = null
                }
            )
        }

        when {
            !splashFinished || !uiState.isLoaded -> {
                SplashScreen(
                    tagline = strings.tagline,
                    onFinished = { splashFinished = true }
                )
            }
            !uiState.settings.onboardingCompleted -> {
                OnboardingScreen(
                    strings = strings,
                    onComplete = { viewModel.completeOnboarding() }
                )
            }
            isLocked -> {
                LockScreen(
                    biometricEnabled = uiState.settings.biometricEnabled,
                    onValidatePin = { pin -> viewModel.unlockWithPin(pin) },
                    onBiometricSuccess = { viewModel.unlockWithBiometricSuccess() }
                )
            }
            else -> {
                MainShell(
                    viewModel = viewModel,
                    uiState = uiState,
                    strings = strings,
                    snackbarHostState = snackbarHostState,
                    aiMessages = aiMessages,
                    extractedReceipt = extractedReceipt,
                    isScanningReceipt = isScanningReceipt,
                    cloudUser = cloudUser,
                    cloudBackupsState = cloudBackupsState,
                    onOpenAddTx = { type ->
                        editingTransaction = null
                        scannedPrefill = null
                        txDialogInitialType = type
                        showTxDialog = true
                    },
                    onOpenEditTx = { tx ->
                        scannedPrefill = null
                        editingTransaction = tx
                        showTxDialog = true
                    },
                    onSaveScannedExpense = { merchant, amt, dateMillis, path ->
                        editingTransaction = null
                        txDialogInitialType = TransactionTypes.EXPENSE
                        scannedPrefill = ScannedPrefill(merchant, amt, dateMillis, path)
                        viewModel.clearExtractedReceipt()
                        showTxDialog = true
                    },
                    onOpenPrivacyPolicy = { showPrivacyDialog = true }
                )
            }
        }
    }
}

@Composable
private fun MainShell(
    viewModel: VezoraViewModel,
    uiState: com.example.ui.VezoraUiState,
    strings: com.example.ui.strings.AppStrings,
    snackbarHostState: SnackbarHostState,
    aiMessages: List<com.example.ui.AiChatMessage>,
    extractedReceipt: com.example.ocr.ExtractedReceiptData?,
    isScanningReceipt: Boolean,
    cloudUser: com.google.firebase.auth.FirebaseUser?,
    cloudBackupsState: com.example.ui.CloudBackupListState,
    onOpenAddTx: (String) -> Unit,
    onOpenEditTx: (TransactionEntity) -> Unit,
    onSaveScannedExpense: (String, Long, Long, String) -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val vezoraColors = LocalVezoraColors.current

    val topTabs = remember(strings) {
        listOf(
            TopTabItem(HomeRoute, strings.navDashboard, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            TopTabItem(LedgerRoute, strings.navLedger, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_ledger"),
            TopTabItem(WalletsRoute, strings.navWallets, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallets"),
            TopTabItem(PlanRoute, strings.navPlan, Icons.Filled.PieChart, Icons.Outlined.PieChart, "nav_plan"),
            TopTabItem(MoreRoute, strings.navMore, Icons.Filled.GridView, Icons.Outlined.GridView, "nav_more")
        )
    }

    val isTopLevelRoute = currentDest?.let { dest ->
        topTabs.any { dest.hasRoute(it.route::class) }
    } ?: true

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevelRoute) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topTabs.forEach { tab ->
                        val selected = currentDest?.hasRoute(tab.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = vezoraColors.goldPrimary,
                                selectedTextColor = vezoraColors.goldPrimary,
                                indicatorColor = vezoraColors.goldPrimary.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (isTopLevelRoute && (currentDest?.hasRoute(HomeRoute::class) == true || currentDest?.hasRoute(LedgerRoute::class) == true)) {
                        FloatingActionButton(
                            onClick = { onOpenAddTx(TransactionTypes.EXPENSE) },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = vezoraColors.goldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_quick_add")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = strings.quickAdd)
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && isTopLevelRoute) {
                        VezoraBottomBar(
                            tabs = topTabs.map { tab ->
                                val selected = currentDest?.hasRoute(tab.route::class) == true
                                VezoraNavTab(
                                    label = tab.label,
                                    selectedIcon = tab.selectedIcon,
                                    unselectedIcon = tab.unselectedIcon,
                                    testTag = tab.testTag,
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) }
                                )
                            }
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable<HomeRoute> {
                        DashboardScreen(
                            state = uiState,
                            strings = strings,
                            onQuickAdd = { onOpenAddTx(TransactionTypes.EXPENSE) },
                            onQuickTransfer = { onOpenAddTx(TransactionTypes.TRANSFER) },
                            onOpenScanner = { navController.navigate(ScannerRoute) },
                            onOpenAiAssistant = { navController.navigate(AiAssistantRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenAllTransactions = { navigateTopTab(LedgerRoute) },
                            onEditTransaction = onOpenEditTx
                        )
                    }
                    composable<LedgerRoute> {
                        TransactionsScreen(
                            state = uiState,
                            onAddTransaction = { onOpenAddTx(TransactionTypes.EXPENSE) },
                            onEditTransaction = onOpenEditTx,
                            onCreateCategory = { name, type, icon, color ->
                                viewModel.createCategory(name, type, icon, color)
                            },
                            onDeleteCategory = { viewModel.deleteCategory(it) }
                        )
                    }
                    composable<WalletsRoute> {
                        WalletsAndNetWorthScreen(
                            state = uiState,
                            onSaveWallet = { name, type, bal, color, editing ->
                                viewModel.saveWallet(name, type, bal, color, editing)
                            },
                            onDeleteWallet = { viewModel.deleteWallet(it) },
                            onOpenTransfer = { onOpenAddTx(TransactionTypes.TRANSFER) },
                            onSaveAsset = { viewModel.saveAsset(it) },
                            onDeleteAsset = { viewModel.deleteAsset(it) },
                            onSaveLiability = { viewModel.saveLiability(it) },
                            onDeleteLiability = { viewModel.deleteLiability(it) }
                        )
                    }
                    composable<PlanRoute> {
                        PlanningScreen(
                            state = uiState,
                            strings = strings,
                            onSaveBudget = { viewModel.saveBudget(it) },
                            onDeleteBudget = { viewModel.deleteBudget(it) },
                            onSaveGoal = { viewModel.saveSavingsGoal(it) },
                            onDeleteGoal = { viewModel.deleteSavingsGoal(it) },
                            onAdjustGoal = { gId, amt, dep, wId, note ->
                                viewModel.adjustSavingsGoal(gId, amt, dep, wId, note)
                            },
                            onCreateChallenge = { viewModel.createSavingsChallenge(it) },
                            onCheckInChallenge = { cId, amt, wId ->
                                viewModel.checkInChallenge(cId, amt, wId)
                            },
                            onSaveDebt = { viewModel.saveDebt(it) },
                            onDeleteDebt = { viewModel.deleteDebt(it) },
                            onRecordDebtPayment = { dId, amt, wId, note ->
                                viewModel.recordDebtPayment(dId, amt, wId, note)
                            },
                            onSaveBill = { viewModel.saveBill(it) },
                            onDeleteBill = { viewModel.deleteBill(it) },
                            onMarkBillPaid = { bill, wId -> viewModel.markBillPaid(bill, wId) },
                            onSaveSubscription = { viewModel.saveSubscription(it) },
                            onDeleteSubscription = { viewModel.deleteSubscription(it) },
                            onToggleSubscriptionStatus = { viewModel.toggleSubscriptionStatus(it) },
                            onPaySubscriptionCycle = { sub, wId -> viewModel.paySubscriptionCycle(sub, wId) }
                        )
                    }
                    composable<MoreRoute> {
                        MoreHubScreen(
                            state = uiState,
                            strings = strings,
                            onOpenReports = { navController.navigate(ReportsRoute) },
                            onOpenCalendar = { navController.navigate(CalendarRoute) },
                            onOpenScanner = { navController.navigate(ScannerRoute) },
                            onOpenAiAssistant = { navController.navigate(AiAssistantRoute) },
                            onOpenAchievements = { navController.navigate(AchievementsRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }
                    composable<ReportsRoute> {
                        ReportsAnalyticsScreen(
                            state = uiState,
                            onExportCsv = { uri, list -> viewModel.exportCsvToUri(uri, list) },
                            onExportPdf = { uri, title, list -> viewModel.exportPdfToUri(uri, title, list) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<CalendarRoute> {
                        FinancialCalendarScreen(
                            state = uiState,
                            onBack = { navController.popBackStack() },
                            onEditTransaction = onOpenEditTx
                        )
                    }
                    composable<ScannerRoute> {
                        ReceiptScannerScreen(
                            state = uiState,
                            extractedReceipt = extractedReceipt,
                            isScanning = isScanningReceipt,
                            onScanUri = { viewModel.scanReceiptFromUri(it) },
                            onScanFile = { viewModel.scanReceiptFromFile(it) },
                            onClearReceipt = { viewModel.clearExtractedReceipt() },
                            onConfirmScannedExpense = onSaveScannedExpense,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<AiAssistantRoute> {
                        AiMoneyAssistantScreen(
                            state = uiState,
                            messages = aiMessages,
                            onSendMessage = { q, useCloud -> viewModel.sendAiMessage(q, useCloud) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<AchievementsRoute> {
                        AchievementsScreen(
                            state = uiState,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            state = uiState,
                            cloudUser = cloudUser,
                            cloudBackupsState = cloudBackupsState,
                            onUpdateProfile = { n, e, t -> viewModel.updateProfile(n, e, t) },
                            onSetTheme = { viewModel.setThemeMode(it) },
                            onSetLanguage = { viewModel.setLanguage(it) },
                            onSetPin = { viewModel.setPin(it) },
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onLockNow = { viewModel.lockNow() },
                            onExportEncryptedBackup = { uri, pass -> viewModel.exportBackupToUri(uri, pass) },
                            onExportPlainJson = { uri -> viewModel.exportBackupToUri(uri, null) },
                            onImportBackup = { uri, pass -> viewModel.importBackupFromUri(uri, pass) },
                            onUploadCloudBackup = { pass -> viewModel.uploadCloudBackup(pass) },
                            onRestoreCloudBackup = { rec, pass -> viewModel.restoreCloudBackup(rec, pass) },
                            onDeleteCloudBackup = { id -> viewModel.deleteCloudBackup(id) },
                            onResetAllData = { viewModel.resetAllData() },
                            onPostStatus = { viewModel.postStatus(it) },
                            onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("VEZORA Privacy Policy & Terms", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("1. Offline-First Local Data", fontWeight = FontWeight.Bold)
                Text("Your Philippine Peso ledger, wallets, budgets, savings goals, debts, and bills are stored privately on your device inside an encrypted-capable Room SQLite database.")
                Text("2. Optional Cloud Sync & Gemini AI", fontWeight = FontWeight.Bold)
                Text("Cloud Backup (AES-256-GCM encrypted before upload) and Cloud Gemini AI insights are strictly opt-in. Cloud AI receives only your anonymized financial summary when you explicitly toggle Cloud mode.")
                Text("3. Permissions & Media", fontWeight = FontWeight.Bold)
                Text("Camera access is requested only when scanning receipts. Photo imports use Android's zero-permission Photo Picker. Notifications are optional for budget and bill reminders.")
                Text("4. 100% Free Access Policy", fontWeight = FontWeight.Bold)
                Text("VEZORA is completely free with zero subscriptions, zero in-app purchases, and zero ads. Optional Cloud Gemini AI and Cloud Backup require internet access and external cloud availability, while all core and offline features work anytime without internet.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
