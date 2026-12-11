package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.*
import com.example.notifications.NotificationHelper
import com.example.util.CryptoBackupUtils
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import kotlinx.coroutines.flow.Flow

class FinanceRepository(
    private val context: Context,
    private val db: VezoraDatabase
) {
    val userProfile: Flow<UserProfileEntity?> = db.userProfileDao().observeProfile()
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val wallets: Flow<List<WalletEntity>> = db.walletDao().observeActive()
    val budgets: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = db.savingsGoalDao().observeAll()
    val savingsChallenges: Flow<List<SavingsChallengeEntity>> = db.savingsChallengeDao().observeAll()
    val savingsLogs: Flow<List<SavingsLogEntity>> = db.savingsLogDao().observeAll()
    val debts: Flow<List<DebtEntity>> = db.debtDao().observeAll()
    val debtPayments: Flow<List<DebtPaymentEntity>> = db.debtPaymentDao().observeAll()
    val subscriptions: Flow<List<SubscriptionEntity>> = db.subscriptionDao().observeAll()
    val bills: Flow<List<BillEntity>> = db.billDao().observeAll()
    val reminders: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val assets: Flow<List<AssetEntity>> = db.assetDao().observeAll()
    val liabilities: Flow<List<LiabilityEntity>> = db.liabilityDao().observeAll()
    val achievements: Flow<List<AchievementEntity>> = db.achievementDao().observeAll()
    val appSettings: Flow<AppSettingsEntity?> = db.appSettingsDao().observeSettings()
    val backupHistory: Flow<List<BackupMetadataEntity>> = db.backupMetadataDao().observeAll()

    suspend fun ensureSeeded() {
        VezoraDatabase.seedDefaultsIfNeeded(db)
    }

    suspend fun addTransaction(tx: TransactionEntity): Long {
        val insertedId = db.withTransaction {
            val id = db.transactionDao().insert(tx)
            applyWalletEffect(tx, multiplier = 1L)
            id
        }
        evaluateBudgetsAndNotifications()
        evaluateAchievements()
        return insertedId
    }

    suspend fun updateTransaction(updated: TransactionEntity) {
        db.withTransaction {
            val existing = db.transactionDao().getById(updated.id)
            if (existing != null) {
                applyWalletEffect(existing, multiplier = -1L)
            }
            db.transactionDao().update(updated.copy(updatedAt = System.currentTimeMillis()))
            applyWalletEffect(updated, multiplier = 1L)
        }
        evaluateBudgetsAndNotifications()
        evaluateAchievements()
    }

    suspend fun deleteTransaction(tx: TransactionEntity) {
        db.withTransaction {
            val existing = db.transactionDao().getById(tx.id) ?: tx
            applyWalletEffect(existing, multiplier = -1L)
            db.transactionDao().delete(existing)
        }
        evaluateBudgetsAndNotifications()
    }

    /**
     * Adjusts wallet balances atomically.
     * TRANSFER moves funds between source and target wallets without altering income/expense totals.
     */
    private suspend fun applyWalletEffect(tx: TransactionEntity, multiplier: Long) {
        val amount = tx.amountCentavos * multiplier
        when (tx.type) {
            TransactionTypes.INCOME -> {
                db.walletDao().adjustBalance(tx.walletId, amount)
            }
            TransactionTypes.EXPENSE -> {
                db.walletDao().adjustBalance(tx.walletId, -amount)
            }
            TransactionTypes.TRANSFER -> {
                db.walletDao().adjustBalance(tx.walletId, -amount)
                tx.targetWalletId?.let { targetId ->
                    db.walletDao().adjustBalance(targetId, amount)
                }
            }
        }
    }

    suspend fun createCategory(name: String, type: String, iconName: String, colorHex: Long) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        db.categoryDao().insert(
            CategoryEntity(
                name = trimmed,
                type = type,
                iconName = iconName,
                colorHex = colorHex,
                isDefault = false,
                isCustom = true,
                sortOrder = 99
            )
        )
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        if (!category.isDefault) {
            db.categoryDao().delete(category)
        }
    }

    suspend fun saveWallet(name: String, walletType: String, balanceCentavos: Long, colorHex: Long, editingWallet: WalletEntity? = null) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Wallet name cannot be empty" }
        if (editingWallet == null) {
            db.walletDao().insert(
                WalletEntity(
                    name = trimmed,
                    walletType = walletType,
                    balanceCentavos = balanceCentavos,
                    initialBalanceCentavos = balanceCentavos,
                    colorHex = colorHex
                )
            )
        } else {
            db.walletDao().update(
                editingWallet.copy(
                    name = trimmed,
                    walletType = walletType,
                    colorHex = colorHex,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    /**
     * Deletes a wallet safely: prevents deletion if it is the last active wallet
     * or if transactions still reference it (archives instead when referenced).
     */
    suspend fun deleteWalletSafely(wallet: WalletEntity): String {
        val activeWallets = db.walletDao().getAllOnce().filter { !it.isArchived }
        if (activeWallets.size <= 1) {
            return "Cannot delete your only active wallet."
        }
        val referenced = db.transactionDao().getAllOnce().any {
            it.walletId == wallet.id || it.targetWalletId == wallet.id
        }
        if (referenced) {
            db.walletDao().update(wallet.copy(isArchived = true, updatedAt = System.currentTimeMillis()))
            return "Wallet archived to preserve existing transaction history."
        }
        db.walletDao().delete(wallet)
        return "Wallet deleted."
    }

    suspend fun saveBudget(budget: BudgetEntity) {
        db.budgetDao().insert(budget)
        evaluateBudgetsAndNotifications()
        evaluateAchievements()
    }

    suspend fun deleteBudget(budget: BudgetEntity) {
        db.budgetDao().delete(budget)
    }

    suspend fun saveSavingsGoal(goal: SavingsGoalEntity) {
        db.savingsGoalDao().insert(goal)
        evaluateAchievements()
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        db.savingsGoalDao().delete(goal)
    }

    /**
     * Deposits or withdraws from a Savings Goal.
     * Intentionally does NOT create an income or expense transaction so savings transfers
     * never distort income or spending analytics.
     */
    suspend fun adjustSavingsGoal(
        goalId: Long,
        amountCentavos: Long,
        isDeposit: Boolean,
        walletId: Long?,
        note: String = ""
    ) {
        require(amountCentavos > 0L) { "Amount must be positive" }
        var completedNow = false
        var goalName = ""
        db.withTransaction {
            val goal = db.savingsGoalDao().getById(goalId) ?: return@withTransaction
            goalName = goal.name
            val nextAmount = if (isDeposit) {
                goal.currentAmountCentavos + amountCentavos
            } else {
                (goal.currentAmountCentavos - amountCentavos).coerceAtLeast(0L)
            }
            val nowCompleted = nextAmount >= goal.targetAmountCentavos
            if (nowCompleted && !goal.notifiedCompleted) {
                completedNow = true
            }
            db.savingsGoalDao().update(
                goal.copy(
                    currentAmountCentavos = nextAmount,
                    isCompleted = nowCompleted,
                    notifiedCompleted = goal.notifiedCompleted || nowCompleted
                )
            )
            walletId?.let { wId ->
                val delta = if (isDeposit) -amountCentavos else amountCentavos
                db.walletDao().adjustBalance(wId, delta)
            }
            db.savingsLogDao().insert(
                SavingsLogEntity(
                    goalId = goalId,
                    walletId = walletId,
                    isDeposit = isDeposit,
                    amountCentavos = amountCentavos,
                    note = note
                )
            )
        }
        if (completedNow) {
            val settings = db.appSettingsDao().getSettingsOnce()
            if (settings?.savingsReminderEnabled != false) {
                NotificationHelper.showNotification(
                    context,
                    NotificationHelper.CHANNEL_BUDGET,
                    3001 + goalId.toInt(),
                    "Savings Goal Reached!",
                    "Congratulations! You completed your \"$goalName\" goal."
                )
            }
        }
        evaluateAchievements()
    }

    suspend fun createSavingsChallenge(challenge: SavingsChallengeEntity) {
        db.savingsChallengeDao().insert(challenge)
    }

    suspend fun checkInChallenge(challengeId: Long, customAmountCentavos: Long? = null, walletId: Long? = null) {
        db.withTransaction {
            val challenge = db.savingsChallengeDao().getById(challengeId) ?: return@withTransaction
            val amount = customAmountCentavos ?: challenge.stepAmountCentavos
            val nextSaved = challenge.savedAmountCentavos + amount
            val nextSteps = (challenge.completedSteps + 1).coerceAtMost(challenge.totalSteps)
            val completed = nextSaved >= challenge.targetAmountCentavos || nextSteps >= challenge.totalSteps
            db.savingsChallengeDao().update(
                challenge.copy(
                    savedAmountCentavos = nextSaved,
                    completedSteps = nextSteps,
                    lastCheckInMillis = System.currentTimeMillis(),
                    isCompleted = completed
                )
            )
            walletId?.let { db.walletDao().adjustBalance(it, -amount) }
            db.savingsLogDao().insert(
                SavingsLogEntity(
                    challengeId = challengeId,
                    walletId = walletId,
                    isDeposit = true,
                    amountCentavos = amount,
                    note = challenge.title
                )
            )
        }
        evaluateAchievements()
    }

    suspend fun saveDebt(debt: DebtEntity) {
        db.debtDao().insert(debt)
    }

    suspend fun deleteDebt(debt: DebtEntity) {
        db.debtDao().delete(debt)
    }

    suspend fun recordDebtPayment(debtId: Long, amountCentavos: Long, walletId: Long?, notes: String = "") {
        require(amountCentavos > 0L) { "Payment must be positive" }
        db.withTransaction {
            val debt = db.debtDao().getById(debtId) ?: return@withTransaction
            val nextPaid = (debt.paidAmountCentavos + amountCentavos).coerceAtMost(debt.totalAmountCentavos)
            val fullyPaid = nextPaid >= debt.totalAmountCentavos
            db.debtDao().update(
                debt.copy(
                    paidAmountCentavos = nextPaid,
                    isPaid = fullyPaid,
                    updatedAt = System.currentTimeMillis()
                )
            )
            db.debtPaymentDao().insert(
                DebtPaymentEntity(
                    debtId = debtId,
                    amountCentavos = amountCentavos,
                    walletId = walletId,
                    notes = notes
                )
            )
            walletId?.let { wId ->
                val delta = if (debt.direction == DebtDirections.LENT) amountCentavos else -amountCentavos
                db.walletDao().adjustBalance(wId, delta)
            }
        }
    }

    suspend fun saveSubscription(sub: SubscriptionEntity) {
        db.subscriptionDao().insert(sub)
    }

    suspend fun deleteSubscription(sub: SubscriptionEntity) {
        db.subscriptionDao().delete(sub)
    }

    suspend fun toggleSubscriptionStatus(sub: SubscriptionEntity) {
        val nextStatus = if (sub.status == SubscriptionStatuses.ACTIVE) {
            SubscriptionStatuses.CANCELLED
        } else {
            SubscriptionStatuses.ACTIVE
        }
        db.subscriptionDao().update(sub.copy(status = nextStatus))
    }

    suspend fun paySubscriptionCycle(sub: SubscriptionEntity, walletId: Long) {
        val billsCatId = db.categoryDao().getAllOnce()
            .firstOrNull { it.type == CategoryTypes.EXPENSE && it.name.equals("Bills", ignoreCase = true) }?.id
            ?: sub.categoryId
            ?: 1L
        addTransaction(
            TransactionEntity(
                type = TransactionTypes.EXPENSE,
                amountCentavos = sub.amountCentavos,
                categoryId = sub.categoryId ?: billsCatId,
                walletId = walletId,
                description = "${sub.name} Subscription",
                notes = "Recurring ${sub.billingCycle.lowercase()} subscription",
                isRecurring = true
            )
        )
        val nextDue = if (sub.billingCycle == SubscriptionCycles.YEARLY) {
            DateUtils.addYears(sub.nextDueDateMillis, 1)
        } else {
            DateUtils.addMonths(sub.nextDueDateMillis, 1)
        }
        db.subscriptionDao().update(sub.copy(nextDueDateMillis = nextDue))
    }

    suspend fun saveBill(bill: BillEntity) {
        db.billDao().insert(bill)
    }

    suspend fun deleteBill(bill: BillEntity) {
        db.billDao().delete(bill)
    }

    suspend fun markBillPaid(bill: BillEntity, walletId: Long?) {
        val now = System.currentTimeMillis()
        db.billDao().update(bill.copy(isPaid = true, paidAtMillis = now, walletId = walletId))
        if (walletId != null) {
            val billsCatId = db.categoryDao().getAllOnce()
                .firstOrNull { it.type == CategoryTypes.EXPENSE && it.name.equals("Bills", ignoreCase = true) }?.id
                ?: 1L
            addTransaction(
                TransactionEntity(
                    type = TransactionTypes.EXPENSE,
                    amountCentavos = bill.amountCentavos,
                    categoryId = billsCatId,
                    walletId = walletId,
                    description = "${bill.title} Bill",
                    notes = bill.notes
                )
            )
        }
    }

    suspend fun saveAsset(asset: AssetEntity) {
        db.assetDao().insert(asset.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteAsset(asset: AssetEntity) {
        db.assetDao().delete(asset)
    }

    suspend fun saveLiability(liability: LiabilityEntity) {
        db.liabilityDao().insert(liability.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteLiability(liability: LiabilityEntity) {
        db.liabilityDao().delete(liability)
    }

    suspend fun updateUserProfile(name: String, email: String, monthlyTargetCentavos: Long) {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
        db.userProfileDao().upsert(
            current.copy(
                name = name.ifBlank { "VEZORA Member" },
                email = email.trim(),
                monthlyIncomeTargetCentavos = monthlyTargetCentavos,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = db.appSettingsDao().getSettingsOnce() ?: AppSettingsEntity()
        db.appSettingsDao().upsert(transform(current).copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun setPin(pin: String?) {
        updateSettings { current ->
            if (pin.isNullOrBlank()) {
                current.copy(pinHash = null, pinSalt = null, biometricEnabled = false)
            } else {
                val salt = CryptoBackupUtils.generateSaltBase64()
                val hash = CryptoBackupUtils.hashPin(pin, salt)
                current.copy(pinHash = hash, pinSalt = salt)
            }
        }
    }

    suspend fun resetAllData() {
        db.withTransaction {
            db.transactionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.savingsGoalDao().deleteAll()
            db.savingsChallengeDao().deleteAll()
            db.savingsLogDao().deleteAll()
            db.debtPaymentDao().deleteAll()
            db.debtDao().deleteAll()
            db.subscriptionDao().deleteAll()
            db.billDao().deleteAll()
            db.reminderDao().deleteAll()
            db.assetDao().deleteAll()
            db.liabilityDao().deleteAll()
            db.categoryDao().deleteAll()
            db.walletDao().deleteAll()
            db.achievementDao().deleteAll()
        }
        VezoraDatabase.seedDefaultsIfNeeded(db)
    }

    private suspend fun evaluateBudgetsAndNotifications() {
        val settings = db.appSettingsDao().getSettingsOnce()
        val alertsEnabled = settings?.budgetWarningEnabled != false
        val budgets = db.budgetDao().getAllOnce().filter { it.isActive }
        if (budgets.isEmpty()) return

        val transactions = db.transactionDao().getAllOnce()
        val now = System.currentTimeMillis()

        for (budget in budgets) {
            val periodStart = when (budget.period) {
                BudgetPeriods.DAILY -> DateUtils.startOfDay(now)
                BudgetPeriods.WEEKLY -> DateUtils.startOfWeek(now)
                else -> DateUtils.startOfMonth(now)
            }
            val spent = transactions.filter { tx ->
                tx.type == TransactionTypes.EXPENSE &&
                    tx.timestampMillis >= periodStart &&
                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
            }.sumOf { it.amountCentavos }

            val ratio = MoneyUtils.calculatePercentage(spent, budget.limitCentavos)
            var updated = budget
            var alertThreshold: Int? = null

            if (ratio >= 1.0f && !budget.notified100) {
                updated = updated.copy(notified50 = true, notified80 = true, notified100 = true)
                alertThreshold = 100
            } else if (ratio >= 0.8f && !budget.notified80) {
                updated = updated.copy(notified50 = true, notified80 = true)
                alertThreshold = 80
            } else if (ratio >= 0.5f && !budget.notified50) {
                updated = updated.copy(notified50 = true)
                alertThreshold = 50
            }

            if (updated != budget) {
                db.budgetDao().update(updated)
                if (alertsEnabled && alertThreshold != null) {
                    val title = if (alertThreshold == 100) {
                        "Budget Limit Reached: ${budget.name}"
                    } else {
                        "${alertThreshold}% Budget Used: ${budget.name}"
                    }
                    val body = "Spent ${MoneyUtils.formatPhp(spent)} of ${MoneyUtils.formatPhp(budget.limitCentavos)}."
                    NotificationHelper.showNotification(
                        context,
                        NotificationHelper.CHANNEL_BUDGET,
                        1000 + budget.id.toInt() + alertThreshold,
                        title,
                        body
                    )
                }
            }
        }
    }

    suspend fun evaluateAchievements() {
        val achievements = db.achievementDao().getAllOnce()
        if (achievements.isEmpty()) return
        val txs = db.transactionDao().getAllOnce()
        val goals = db.savingsGoalDao().getAllOnce()
        val logs = db.savingsLogDao().getAllOnce().filter { it.isDeposit }
        val budgets = db.budgetDao().getAllOnce().filter { it.isActive }
        val now = System.currentTimeMillis()
        val todayStart = DateUtils.startOfDay(now)
        val todayEnd = DateUtils.endOfDay(now)

        val todayExpenses = txs.count { it.type == TransactionTypes.EXPENSE && it.timestampMillis in todayStart..todayEnd }
        val todayNonExpense = txs.count { it.type != TransactionTypes.EXPENSE && it.timestampMillis in todayStart..todayEnd } +
            logs.count { it.timestampMillis in todayStart..todayEnd }

        val monthStart = DateUtils.startOfMonth(now)
        val monthExpenses = txs.filter { it.type == TransactionTypes.EXPENSE && it.timestampMillis >= monthStart }
        val withinAnyBudget = budgets.any { b ->
            val spent = monthExpenses.filter { b.categoryId == null || it.categoryId == b.categoryId }.sumOf { it.amountCentavos }
            spent <= b.limitCentavos
        }

        val updatedList = achievements.map { item ->
            val progress = when (item.code) {
                "FIRST_TX" -> txs.size.coerceAtMost(1)
                "FIRST_GOAL" -> goals.size.coerceAtMost(1)
                "STREAK_7" -> logs.size.coerceAtMost(7)
                "STREAK_30" -> logs.size.coerceAtMost(30)
                "BUDGET_MASTER" -> if (withinAnyBudget) monthExpenses.size.coerceAtMost(10) else 0
                "NO_SPEND_DAY" -> if (todayExpenses == 0 && todayNonExpense > 0) 1 else item.currentProgress
                "GOAL_COMPLETED" -> goals.count { it.isCompleted }.coerceAtMost(1)
                else -> item.currentProgress
            }
            val unlocked = item.isUnlocked || progress >= item.targetProgress
            item.copy(
                currentProgress = progress.coerceAtLeast(item.currentProgress),
                isUnlocked = unlocked,
                unlockedAtMillis = if (unlocked && item.unlockedAtMillis == null) now else item.unlockedAtMillis
            )
        }
        db.achievementDao().insertAll(updatedList)
    }
}
