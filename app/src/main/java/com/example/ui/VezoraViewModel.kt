package com.example.ui

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiMoneyAssistantRepository
import com.example.ai.AiStreamEvent
import com.example.ai.FinancialSnapshotForAi
import com.example.data.local.*
import com.example.data.repository.BackupRepository
import com.example.data.repository.CloudBackupRecord
import com.example.data.repository.CloudBackupRepository
import com.example.data.repository.FinanceRepository
import com.example.notifications.FinanceReminderWorker
import com.example.notifications.NotificationHelper
import com.example.ocr.ExtractedReceiptData
import com.example.ocr.ReceiptScannerProcessor
import com.example.util.CryptoBackupUtils
import com.example.util.CsvPdfExportHelper
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import com.example.widget.VezoraWidget
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

data class BudgetWithProgress(
    val budget: BudgetEntity,
    val spentCentavos: Long,
    val remainingCentavos: Long,
    val ratio: Float,
    val categoryName: String?
)

data class CategorySlice(
    val categoryId: Long,
    val name: String,
    val colorHex: Long,
    val amountCentavos: Long,
    val percentage: Float
)

data class MonthlyChartPoint(
    val label: String,
    val incomeCentavos: Long,
    val expenseCentavos: Long,
    val netWorthCentavos: Long
)

data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isCloudAi: Boolean = false,
    val isStreaming: Boolean = false
)

sealed interface CloudBackupListState {
    data object SignedOut : CloudBackupListState
    data object Loading : CloudBackupListState
    data class Success(val records: List<CloudBackupRecord>) : CloudBackupListState
    data class Error(val message: String) : CloudBackupListState
}

data class VezoraUiState(
    val isLoaded: Boolean = false,
    val userProfile: UserProfileEntity = UserProfileEntity(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgetsWithProgress: List<BudgetWithProgress> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsChallenges: List<SavingsChallengeEntity> = emptyList(),
    val savingsLogs: List<SavingsLogEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val assets: List<AssetEntity> = emptyList(),
    val liabilities: List<LiabilityEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList(),
    val backupHistory: List<BackupMetadataEntity> = emptyList(),
    val totalBalanceCentavos: Long = 0L,
    val monthIncomeCentavos: Long = 0L,
    val monthExpenseCentavos: Long = 0L,
    val monthlyBudgetLimitCentavos: Long = 0L,
    val availableBalanceCentavos: Long = 0L,
    val totalSavingsCentavos: Long = 0L,
    val totalSavingsTargetCentavos: Long = 0L,
    val totalAssetsCentavos: Long = 0L,
    val totalLiabilitiesCentavos: Long = 0L,
    val netWorthCentavos: Long = 0L,
    val expenseBreakdown: List<CategorySlice> = emptyList(),
    val monthlySeries: List<MonthlyChartPoint> = emptyList()
)

private data class LedgerBundle(
    val profile: UserProfileEntity?,
    val settings: AppSettingsEntity?,
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>
)

private data class PlanningBundle(
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val challenges: List<SavingsChallengeEntity>,
    val logs: List<SavingsLogEntity>,
    val debts: List<DebtEntity>,
    val debtPayments: List<DebtPaymentEntity>
)

private data class ObligationsBundle(
    val subscriptions: List<SubscriptionEntity>,
    val bills: List<BillEntity>,
    val assets: List<AssetEntity>,
    val liabilities: List<LiabilityEntity>,
    val achievements: List<AchievementEntity>,
    val backups: List<BackupMetadataEntity>
)

class VezoraViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = VezoraDatabase.getInstance(application)
    private val financeRepo = FinanceRepository(application, db)
    private val backupRepo = BackupRepository(db)
    private val cloudBackupRepo = CloudBackupRepository(application, db, backupRepo)
    private val aiRepo = AiMoneyAssistantRepository()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private var lastBackgroundedMillis: Long = 0L
    private var initialLockEvaluated = false

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _extractedReceipt = MutableStateFlow<ExtractedReceiptData?>(null)
    val extractedReceipt: StateFlow<ExtractedReceiptData?> = _extractedReceipt.asStateFlow()

    private val _isScanningReceipt = MutableStateFlow(false)
    val isScanningReceipt: StateFlow<Boolean> = _isScanningReceipt.asStateFlow()

    private fun safeFirebaseAuthOrNull(): FirebaseAuth? = runCatching {
        val app = getApplication<Application>()
        val ready = if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app) != null
        } else {
            true
        }
        if (ready) Firebase.auth else null
    }.getOrNull()

    private val authUserFlow: Flow<FirebaseUser?> = callbackFlow {
        val auth = safeFirebaseAuthOrNull()
        if (auth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        trySend(auth.currentUser)
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val currentCloudUser: StateFlow<FirebaseUser?> = authUserFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = safeFirebaseAuthOrNull()?.currentUser
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val cloudBackupsState: StateFlow<CloudBackupListState> = authUserFlow
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(CloudBackupListState.SignedOut)
            } else {
                cloudBackupRepo.observeCloudBackups(user.uid)
                    .map<List<CloudBackupRecord>, CloudBackupListState> { CloudBackupListState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(CloudBackupListState.Error(rootError.localizedMessage ?: "Failed to load cloud backups"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudBackupListState.SignedOut
        )

    private val ledgerBundleFlow: Flow<LedgerBundle> = combine(
        financeRepo.userProfile,
        financeRepo.appSettings,
        financeRepo.wallets,
        financeRepo.categories,
        financeRepo.transactions
    ) { profile, settings, wallets, categories, txs ->
        LedgerBundle(profile, settings, wallets, categories, txs)
    }

    private val planningBundleFlow: Flow<PlanningBundle> = combine(
        financeRepo.budgets,
        financeRepo.savingsGoals,
        financeRepo.savingsChallenges,
        financeRepo.savingsLogs,
        financeRepo.debts
    ) { budgets, goals, challenges, logs, debts ->
        PlanningBundle(budgets, goals, challenges, logs, debts, emptyList())
    }.combine(financeRepo.debtPayments) { bundle, payments ->
        bundle.copy(debtPayments = payments)
    }

    private val obligationsBundleFlow: Flow<ObligationsBundle> = combine(
        financeRepo.subscriptions,
        financeRepo.bills,
        financeRepo.assets,
        financeRepo.liabilities,
        financeRepo.achievements
    ) { subs, bills, assets, liabilities, achievements ->
        ObligationsBundle(subs, bills, assets, liabilities, achievements, emptyList())
    }.combine(financeRepo.backupHistory) { bundle, backups ->
        bundle.copy(backups = backups)
    }

    val uiState: StateFlow<VezoraUiState> = combine(
        ledgerBundleFlow,
        planningBundleFlow,
        obligationsBundleFlow
    ) { ledger, planning, obligations ->
        buildUiState(ledger, planning, obligations)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = VezoraUiState()
    )

    init {
        viewModelScope.launch {
            runCatching {
                financeRepo.ensureSeeded()
                val settings = db.appSettingsDao().getSettingsOnce()
                if (!initialLockEvaluated && settings?.pinHash != null) {
                    _isLocked.value = true
                    initialLockEvaluated = true
                }
            }
        }
        runCatching { NotificationHelper.ensureChannels(application) }
        runCatching { FinanceReminderWorker.schedule(application) }
    }

    private fun buildUiState(
        ledger: LedgerBundle,
        planning: PlanningBundle,
        obligations: ObligationsBundle
    ): VezoraUiState {
        val now = System.currentTimeMillis()
        val monthStart = DateUtils.startOfMonth(now)
        val weekStart = DateUtils.startOfWeek(now)
        val dayStart = DateUtils.startOfDay(now)

        val txs = ledger.transactions
        val wallets = ledger.wallets
        val categories = ledger.categories
        val categoryMap = categories.associateBy { it.id }

        val totalBalance = wallets.sumOf { it.balanceCentavos }
        val monthTxs = txs.filter { it.timestampMillis >= monthStart }
        val monthIncome = monthTxs.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
        val monthExpense = monthTxs.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }

        val budgetProgressList = planning.budgets.map { budget ->
            val periodStart = when (budget.period) {
                BudgetPeriods.DAILY -> dayStart
                BudgetPeriods.WEEKLY -> weekStart
                else -> monthStart
            }
            val spent = txs.filter { tx ->
                tx.type == TransactionTypes.EXPENSE &&
                    tx.timestampMillis >= periodStart &&
                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
            }.sumOf { it.amountCentavos }
            val remaining = budget.limitCentavos - spent
            val ratio = MoneyUtils.calculatePercentage(spent, budget.limitCentavos)
            val catName = budget.categoryId?.let { categoryMap[it]?.name }
            BudgetWithProgress(budget, spent, remaining, ratio, catName)
        }

        val overallMonthlyLimit = planning.budgets
            .filter { it.isActive && it.period == BudgetPeriods.MONTHLY && it.categoryId == null }
            .sumOf { it.limitCentavos }
            .takeIf { it > 0L }
            ?: planning.budgets
                .filter { it.isActive && it.period == BudgetPeriods.MONTHLY }
                .sumOf { it.limitCentavos }

        val availableBalance = if (overallMonthlyLimit > 0L) {
            overallMonthlyLimit - monthExpense
        } else {
            totalBalance
        }

        val totalSavings = planning.goals.sumOf { it.currentAmountCentavos }
        val totalSavingsTarget = planning.goals.sumOf { it.targetAmountCentavos }

        val expenseByCat = monthTxs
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
                    percentage = MoneyUtils.calculatePercentage(sum, monthExpense)
                )
            }
            .sortedByDescending { it.amountCentavos }

        // Net Worth: Total Assets (Wallet Balances + Custom Assets + Unpaid Money Lent) - Total Liabilities (Custom Liabilities + Unpaid Money Borrowed)
        val lentOutstanding = planning.debts
            .filter { !it.isPaid && it.direction == DebtDirections.LENT }
            .sumOf { (it.totalAmountCentavos - it.paidAmountCentavos).coerceAtLeast(0L) }
        val borrowedOutstanding = planning.debts
            .filter { !it.isPaid && it.direction == DebtDirections.BORROWED }
            .sumOf { (it.totalAmountCentavos - it.paidAmountCentavos).coerceAtLeast(0L) }

        val totalAssets = totalBalance + obligations.assets.sumOf { it.valueCentavos } + totalSavings + lentOutstanding
        val totalLiabilities = obligations.liabilities.sumOf { it.amountCentavos } + borrowedOutstanding
        val currentNetWorth = totalAssets - totalLiabilities

        // Build 6-month series working backwards from current Net Worth
        val monthlySeries = buildMonthlySeries(txs, currentNetWorth)

        val settings = ledger.settings ?: AppSettingsEntity()

        return VezoraUiState(
            isLoaded = true,
            userProfile = ledger.profile ?: UserProfileEntity(),
            settings = settings,
            wallets = wallets,
            categories = categories,
            transactions = txs,
            budgetsWithProgress = budgetProgressList,
            savingsGoals = planning.goals,
            savingsChallenges = planning.challenges,
            savingsLogs = planning.logs,
            debts = planning.debts,
            debtPayments = planning.debtPayments,
            subscriptions = obligations.subscriptions,
            bills = obligations.bills,
            assets = obligations.assets,
            liabilities = obligations.liabilities,
            achievements = obligations.achievements,
            backupHistory = obligations.backups,
            totalBalanceCentavos = totalBalance,
            monthIncomeCentavos = monthIncome,
            monthExpenseCentavos = monthExpense,
            monthlyBudgetLimitCentavos = overallMonthlyLimit,
            availableBalanceCentavos = availableBalance,
            totalSavingsCentavos = totalSavings,
            totalSavingsTargetCentavos = totalSavingsTarget,
            totalAssetsCentavos = totalAssets,
            totalLiabilitiesCentavos = totalLiabilities,
            netWorthCentavos = currentNetWorth,
            expenseBreakdown = expenseByCat,
            monthlySeries = monthlySeries
        )
    }

    private fun buildMonthlySeries(
        transactions: List<TransactionEntity>,
        currentNetWorth: Long
    ): List<MonthlyChartPoint> {
        val cal = Calendar.getInstance()
        val points = mutableListOf<MonthlyChartPoint>()
        var runningNetWorth = currentNetWorth

        for (offset in 0..5) {
            val monthCal = (cal.clone() as Calendar).apply {
                add(Calendar.MONTH, -offset)
            }
            val mStart = DateUtils.startOfMonth(monthCal.timeInMillis)
            val mEnd = DateUtils.endOfMonth(monthCal.timeInMillis)
            val mTxs = transactions.filter { it.timestampMillis in mStart..mEnd }
            val inc = mTxs.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
            val exp = mTxs.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }

            points.add(
                MonthlyChartPoint(
                    label = DateUtils.formatShortMonth(mStart),
                    incomeCentavos = inc,
                    expenseCentavos = exp,
                    netWorthCentavos = runningNetWorth
                )
            )
            runningNetWorth -= (inc - exp)
        }
        return points.reversed()
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun postStatus(message: String) {
        _statusBanner.value = message
    }

    private fun syncWidgets() {
        viewModelScope.launch {
            VezoraWidget.updateAllWidgets(getApplication())
        }
    }

    // --- App Lock ---
    fun onAppBackgrounded() {
        lastBackgroundedMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val settings = uiState.value.settings
        if (settings.pinHash != null && lastBackgroundedMillis > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - lastBackgroundedMillis) / 1000L
            if (elapsedSeconds >= settings.autoLockSeconds) {
                _isLocked.value = true
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val settings = uiState.value.settings
        val hash = settings.pinHash ?: return true
        val salt = settings.pinSalt ?: return false
        val valid = CryptoBackupUtils.verifyPin(pin, salt, hash)
        if (valid) _isLocked.value = false
        return valid
    }

    fun unlockWithBiometricSuccess() {
        _isLocked.value = false
    }

    fun lockNow() {
        if (uiState.value.settings.pinHash != null) {
            _isLocked.value = true
        }
    }

    // --- Transactions ---
    fun addTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            financeRepo.addTransaction(tx)
            syncWidgets()
            _statusBanner.value = "Transaction saved."
        }
    }

    fun updateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            financeRepo.updateTransaction(tx)
            syncWidgets()
            _statusBanner.value = "Transaction updated."
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            financeRepo.deleteTransaction(tx)
            syncWidgets()
            _statusBanner.value = "Transaction deleted."
        }
    }

    fun createCategory(name: String, type: String, iconName: String, colorHex: Long) {
        viewModelScope.launch {
            try {
                financeRepo.createCategory(name, type, iconName, colorHex)
                _statusBanner.value = "Category '$name' created."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Failed to create category."
            }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            financeRepo.deleteCategory(category)
        }
    }

    // --- Wallets ---
    fun saveWallet(name: String, walletType: String, balanceCentavos: Long, colorHex: Long, editing: WalletEntity? = null) {
        viewModelScope.launch {
            try {
                financeRepo.saveWallet(name, walletType, balanceCentavos, colorHex, editing)
                syncWidgets()
                _statusBanner.value = if (editing == null) "Wallet created." else "Wallet updated."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Failed to save wallet."
            }
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            val msg = financeRepo.deleteWalletSafely(wallet)
            syncWidgets()
            _statusBanner.value = msg
        }
    }

    // --- Budgets ---
    fun saveBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            financeRepo.saveBudget(budget)
            syncWidgets()
            _statusBanner.value = "Budget saved."
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            financeRepo.deleteBudget(budget)
            syncWidgets()
        }
    }

    // --- Savings Goals & Challenges ---
    fun saveSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            financeRepo.saveSavingsGoal(goal)
            _statusBanner.value = "Savings goal saved."
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            financeRepo.deleteSavingsGoal(goal)
        }
    }

    fun adjustSavingsGoal(goalId: Long, amountCentavos: Long, isDeposit: Boolean, walletId: Long?, note: String) {
        viewModelScope.launch {
            financeRepo.adjustSavingsGoal(goalId, amountCentavos, isDeposit, walletId, note)
            syncWidgets()
            _statusBanner.value = if (isDeposit) "Deposit recorded." else "Withdrawal recorded."
        }
    }

    fun createSavingsChallenge(challenge: SavingsChallengeEntity) {
        viewModelScope.launch {
            financeRepo.createSavingsChallenge(challenge)
            _statusBanner.value = "Savings challenge started."
        }
    }

    fun checkInChallenge(challengeId: Long, customAmountCentavos: Long? = null, walletId: Long? = null) {
        viewModelScope.launch {
            financeRepo.checkInChallenge(challengeId, customAmountCentavos, walletId)
            syncWidgets()
            _statusBanner.value = "Challenge check-in logged!"
        }
    }

    // --- Debts ---
    fun saveDebt(debt: DebtEntity) {
        viewModelScope.launch {
            financeRepo.saveDebt(debt)
            _statusBanner.value = "Debt record saved."
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            financeRepo.deleteDebt(debt)
        }
    }

    fun recordDebtPayment(debtId: Long, amountCentavos: Long, walletId: Long?, notes: String) {
        viewModelScope.launch {
            financeRepo.recordDebtPayment(debtId, amountCentavos, walletId, notes)
            syncWidgets()
            _statusBanner.value = "Debt payment recorded."
        }
    }

    // --- Subscriptions & Bills ---
    fun saveSubscription(sub: SubscriptionEntity) {
        viewModelScope.launch {
            financeRepo.saveSubscription(sub)
            _statusBanner.value = "Subscription saved."
        }
    }

    fun deleteSubscription(sub: SubscriptionEntity) {
        viewModelScope.launch { financeRepo.deleteSubscription(sub) }
    }

    fun toggleSubscriptionStatus(sub: SubscriptionEntity) {
        viewModelScope.launch { financeRepo.toggleSubscriptionStatus(sub) }
    }

    fun paySubscriptionCycle(sub: SubscriptionEntity, walletId: Long) {
        viewModelScope.launch {
            financeRepo.paySubscriptionCycle(sub, walletId)
            syncWidgets()
            _statusBanner.value = "Subscription payment logged."
        }
    }

    fun saveBill(bill: BillEntity) {
        viewModelScope.launch {
            financeRepo.saveBill(bill)
            _statusBanner.value = "Bill saved."
        }
    }

    fun deleteBill(bill: BillEntity) {
        viewModelScope.launch { financeRepo.deleteBill(bill) }
    }

    fun markBillPaid(bill: BillEntity, walletId: Long?) {
        viewModelScope.launch {
            financeRepo.markBillPaid(bill, walletId)
            syncWidgets()
            _statusBanner.value = "Bill marked as paid."
        }
    }

    // --- Net Worth Assets & Liabilities ---
    fun saveAsset(asset: AssetEntity) {
        viewModelScope.launch { financeRepo.saveAsset(asset) }
    }

    fun deleteAsset(asset: AssetEntity) {
        viewModelScope.launch { financeRepo.deleteAsset(asset) }
    }

    fun saveLiability(liability: LiabilityEntity) {
        viewModelScope.launch { financeRepo.saveLiability(liability) }
    }

    fun deleteLiability(liability: LiabilityEntity) {
        viewModelScope.launch { financeRepo.deleteLiability(liability) }
    }

    // --- Settings & Profile ---
    fun completeOnboarding() {
        viewModelScope.launch {
            financeRepo.updateSettings { it.copy(onboardingCompleted = true) }
        }
    }

    fun updateProfile(name: String, email: String, monthlyTargetCentavos: Long) {
        viewModelScope.launch {
            financeRepo.updateUserProfile(name, email, monthlyTargetCentavos)
            _statusBanner.value = "Profile updated."
        }
    }

    fun setThemeMode(themeMode: String) {
        viewModelScope.launch {
            financeRepo.updateSettings { it.copy(themeMode = themeMode) }
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            financeRepo.updateSettings { it.copy(language = lang) }
        }
    }

    fun setPin(pin: String?) {
        viewModelScope.launch {
            financeRepo.setPin(pin)
            _statusBanner.value = if (pin.isNullOrBlank()) "PIN lock removed." else "PIN lock enabled."
        }
    }

    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            financeRepo.updateSettings(transform)
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            financeRepo.resetAllData()
            syncWidgets()
            _statusBanner.value = "All financial data reset to clean defaults."
        }
    }

    // --- Receipt Scanner ---
    fun scanReceiptFromUri(uri: Uri) {
        viewModelScope.launch {
            _isScanningReceipt.value = true
            try {
                val path = ReceiptScannerProcessor.copyToLocalReceiptsDir(getApplication(), uri)
                val extracted = ReceiptScannerProcessor.extractReceiptFromFile(getApplication(), File(path))
                _extractedReceipt.value = extracted
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Receipt scan failed."
            } finally {
                _isScanningReceipt.value = false
            }
        }
    }

    fun scanReceiptFromFile(file: File) {
        viewModelScope.launch {
            _isScanningReceipt.value = true
            try {
                val extracted = ReceiptScannerProcessor.extractReceiptFromFile(getApplication(), file)
                _extractedReceipt.value = extracted
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Receipt OCR failed."
            } finally {
                _isScanningReceipt.value = false
            }
        }
    }

    fun clearExtractedReceipt() {
        _extractedReceipt.value = null
    }

    // --- AI Money Assistant ---
    fun sendAiMessage(question: String, useCloudGemini: Boolean) {
        val state = uiState.value
        val snapshot = FinancialSnapshotForAi(
            totalWalletBalanceCentavos = state.totalBalanceCentavos,
            monthIncomeCentavos = state.monthIncomeCentavos,
            monthExpenseCentavos = state.monthExpenseCentavos,
            netWorthCentavos = state.netWorthCentavos,
            topExpenseCategories = state.expenseBreakdown.map { it.name to it.amountCentavos },
            activeBudgets = state.budgetsWithProgress.map { Triple(it.budget.name, it.spentCentavos, it.budget.limitCentavos) },
            goals = state.savingsGoals,
            unpaidBillsCount = state.bills.count { !it.isPaid },
            unpaidBillsTotalCentavos = state.bills.filter { !it.isPaid }.sumOf { it.amountCentavos },
            activeSubscriptionsMonthlyCentavos = state.subscriptions
                .filter { it.status == SubscriptionStatuses.ACTIVE }
                .sumOf { if (it.billingCycle == SubscriptionCycles.YEARLY) it.amountCentavos / 12 else it.amountCentavos },
            recentTransactions = state.transactions,
            categoryMap = state.categories.associateBy { it.id }
        )

        val userMsg = AiChatMessage(
            id = System.nanoTime(),
            isUser = true,
            text = question
        )
        _aiMessages.update { it + userMsg }

        if (!useCloudGemini) {
            val reply = aiRepo.generateOfflineAnalysis(question, snapshot)
            _aiMessages.update {
                it + AiChatMessage(id = System.nanoTime(), isUser = false, text = reply, isCloudAi = false)
            }
            return
        }

        val botId = System.nanoTime() + 1L
        viewModelScope.launch {
            aiRepo.askCloudGeminiStream(question, snapshot).collect { event ->
                when (event) {
                    AiStreamEvent.Loading -> {
                        _aiMessages.update { list ->
                            if (list.any { it.id == botId }) list else list + AiChatMessage(
                                id = botId, isUser = false, text = "Analyzing your ledger...", isCloudAi = true, isStreaming = true
                            )
                        }
                    }
                    is AiStreamEvent.Streaming -> {
                        _aiMessages.update { list ->
                            list.map { if (it.id == botId) it.copy(text = event.partialText, isStreaming = true) else it }
                        }
                    }
                    is AiStreamEvent.Complete -> {
                        _aiMessages.update { list ->
                            list.map { if (it.id == botId) it.copy(text = event.fullText, isStreaming = false) else it }
                        }
                    }
                    is AiStreamEvent.Error -> {
                        _aiMessages.update { list ->
                            list.map {
                                if (it.id == botId) it.copy(text = "Cloud AI unavailable: ${event.message}", isStreaming = false) else it
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Export / Backup / Cloud Backup ---
    fun exportCsvToUri(uri: Uri, transactionsToExport: List<TransactionEntity> = uiState.value.transactions) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val csv = CsvPdfExportHelper.buildTransactionsCsv(
                    transactionsToExport,
                    state.categories.associateBy { it.id },
                    state.wallets.associateBy { it.id }
                )
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                backupRepo.recordCsvExportMetadata(transactionsToExport.size, csv)
                _statusBanner.value = "CSV exported (${transactionsToExport.size} transactions)."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "CSV export failed."
            }
        }
    }

    fun exportPdfToUri(uri: Uri, periodTitle: String, transactionsToExport: List<TransactionEntity>) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val catMap = state.categories.associateBy { it.id }
                val walletMap = state.wallets.associateBy { it.id }
                val inc = transactionsToExport.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
                val exp = transactionsToExport.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }
                val breakdown = transactionsToExport
                    .filter { it.type == TransactionTypes.EXPENSE }
                    .groupBy { it.categoryId }
                    .map { (id, list) -> (catMap[id]?.name ?: "Other") to list.sumOf { it.amountCentavos } }
                    .sortedByDescending { it.second }

                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    CsvPdfExportHelper.writeFinancialReportPdf(
                        context = getApplication(),
                        outputStream = out,
                        periodTitle = periodTitle,
                        totalBalanceCentavos = state.totalBalanceCentavos,
                        incomeCentavos = inc,
                        expenseCentavos = exp,
                        netWorthCentavos = state.netWorthCentavos,
                        categoryBreakdown = breakdown,
                        transactions = transactionsToExport,
                        categories = catMap,
                        wallets = walletMap
                    )
                }
                _statusBanner.value = "PDF financial report generated."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "PDF export failed."
            }
        }
    }

    fun exportBackupToUri(uri: Uri, encryptedPassphrase: String?) {
        viewModelScope.launch {
            try {
                val content = if (!encryptedPassphrase.isNullOrBlank()) {
                    backupRepo.exportEncryptedJson(encryptedPassphrase)
                } else {
                    backupRepo.exportPlainJson()
                }
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                _statusBanner.value = if (!encryptedPassphrase.isNullOrBlank()) {
                    "Encrypted VEZORA backup saved."
                } else {
                    "JSON data backup exported."
                }
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Backup export failed."
            }
        }
    }

    fun importBackupFromUri(uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            try {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file.")
                val count = backupRepo.restoreFromJsonOrEncrypted(raw, passphrase)
                syncWidgets()
                _statusBanner.value = "Restored $count financial records safely."
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "Restore failed. Verify passphrase and file format."
            }
        }
    }

    fun uploadCloudBackup(passphrase: String) {
        viewModelScope.launch {
            val res = cloudBackupRepo.uploadEncryptedBackup(passphrase)
            _statusBanner.value = res.fold(
                onSuccess = { "Encrypted cloud backup synced ($it)." },
                onFailure = { it.localizedMessage ?: "Cloud backup failed." }
            )
        }
    }

    fun restoreCloudBackup(record: CloudBackupRecord, passphrase: String) {
        viewModelScope.launch {
            val res = cloudBackupRepo.restoreFromCloudBackup(record, passphrase)
            syncWidgets()
            _statusBanner.value = res.fold(
                onSuccess = { "Restored $it records from cloud backup." },
                onFailure = { it.localizedMessage ?: "Cloud restore failed. Check passphrase." }
            )
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            val res = cloudBackupRepo.deleteCloudBackup(backupId)
            _statusBanner.value = res.fold(
                onSuccess = { "Cloud backup deleted." },
                onFailure = { it.localizedMessage ?: "Failed to delete cloud backup." }
            )
        }
    }

}
