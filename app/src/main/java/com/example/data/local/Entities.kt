package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object TransactionTypes {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    const val TRANSFER = "TRANSFER"
}

object CategoryTypes {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}

object WalletTypes {
    const val CASH = "CASH"
    const val GCASH = "GCASH"
    const val MAYA = "MAYA"
    const val BANK = "BANK"
    const val SAVINGS = "SAVINGS"
    const val CUSTOM = "CUSTOM"
}

object BudgetPeriods {
    const val MONTHLY = "MONTHLY"
    const val WEEKLY = "WEEKLY"
    const val DAILY = "DAILY"
}

object DebtDirections {
    const val BORROWED = "BORROWED"
    const val LENT = "LENT"
}

object SubscriptionCycles {
    const val MONTHLY = "MONTHLY"
    const val YEARLY = "YEARLY"
}

object SubscriptionStatuses {
    const val ACTIVE = "ACTIVE"
    const val CANCELLED = "CANCELLED"
}

object ThemeModes {
    const val DARK_NAVY = "DARK_NAVY"
    const val LIGHT = "LIGHT"
    const val ROYAL_OBSIDIAN = "ROYAL_OBSIDIAN" // Free Royal Obsidian theme
    const val PINK_BLOSSOM = "PINK_BLOSSOM"
    const val VELVET_LAVENDER = "VELVET_LAVENDER"
}

@Serializable
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val name: String = "VEZORA Member",
    val email: String = "",
    val currencyCode: String = "PHP",
    val currencySymbol: String = "₱",
    val monthlyIncomeTargetCentavos: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "transactions",
    indices = [
        Index("timestampMillis"),
        Index("categoryId"),
        Index("walletId"),
        Index("targetWalletId"),
        Index("type")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val amountCentavos: Long,
    val categoryId: Long,
    val walletId: Long,
    val targetWalletId: Long? = null,
    val description: String,
    val notes: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val receiptImagePath: String? = null,
    val isRecurring: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "categories",
    indices = [Index("type"), Index("name")]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val iconName: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "wallets",
    indices = [Index("walletType")]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val walletType: String,
    val balanceCentavos: Long = 0L,
    val initialBalanceCentavos: Long = 0L,
    val colorHex: Long = 0xFFE7C77AL,
    val iconName: String = "wallet",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "budgets",
    indices = [Index("period"), Index("categoryId")]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val period: String = BudgetPeriods.MONTHLY,
    val categoryId: Long? = null,
    val limitCentavos: Long,
    val notified50: Boolean = false,
    val notified80: Boolean = false,
    val notified100: Boolean = false,
    val startDateMillis: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "savings_goals",
    indices = [Index("goalType")]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val goalType: String = "CUSTOM",
    val targetAmountCentavos: Long,
    val currentAmountCentavos: Long = 0L,
    val targetDateMillis: Long,
    val linkedWalletId: Long? = null,
    val isCompleted: Boolean = false,
    val notifiedCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "savings_challenges",
    indices = [Index("challengeType")]
)
data class SavingsChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val challengeType: String,
    val targetAmountCentavos: Long,
    val savedAmountCentavos: Long = 0L,
    val totalSteps: Int,
    val completedSteps: Int = 0,
    val stepAmountCentavos: Long,
    val isPremium: Boolean = false,
    val lastCheckInMillis: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "savings_logs",
    indices = [Index("goalId"), Index("challengeId"), Index("timestampMillis")]
)
data class SavingsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long? = null,
    val challengeId: Long? = null,
    val walletId: Long? = null,
    val isDeposit: Boolean,
    val amountCentavos: Long,
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "debts",
    indices = [Index("direction"), Index("isPaid"), Index("dueDateMillis")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: String,
    val personName: String,
    val totalAmountCentavos: Long,
    val paidAmountCentavos: Long = 0L,
    val dueDateMillis: Long? = null,
    val notes: String = "",
    val isPaid: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("debtId"), Index("paidAtMillis")]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val debtId: Long,
    val amountCentavos: Long,
    val paidAtMillis: Long = System.currentTimeMillis(),
    val walletId: Long? = null,
    val notes: String = ""
)

@Serializable
@Entity(
    tableName = "subscriptions",
    indices = [Index("status"), Index("nextDueDateMillis")]
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val amountCentavos: Long,
    val billingCycle: String = SubscriptionCycles.MONTHLY,
    val nextDueDateMillis: Long,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val status: String = SubscriptionStatuses.ACTIVE,
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "bills",
    indices = [Index("isPaid"), Index("dueDateMillis")]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val billType: String = "OTHER",
    val amountCentavos: Long,
    val dueDateMillis: Long,
    val isPaid: Boolean = false,
    val paidAtMillis: Long? = null,
    val walletId: Long? = null,
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "reminders",
    indices = [Index("reminderType"), Index("triggerAtMillis")]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val reminderType: String,
    val triggerAtMillis: Long,
    val isEnabled: Boolean = true,
    val referenceId: Long? = null
)

@Serializable
@Entity(
    tableName = "assets",
    indices = [Index("assetType")]
)
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val assetType: String,
    val valueCentavos: Long,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "liabilities",
    indices = [Index("liabilityType")]
)
data class LiabilityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val liabilityType: String,
    val amountCentavos: Long,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "achievements",
    indices = [Index(value = ["code"], unique = true)]
)
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val code: String,
    val title: String,
    val description: String,
    val iconName: String,
    val targetProgress: Int,
    val currentProgress: Int = 0,
    val isUnlocked: Boolean = false,
    val unlockedAtMillis: Long? = null
)

@Serializable
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Long = 1L,
    val themeMode: String = ThemeModes.DARK_NAVY,
    val language: String = "en",
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 60,
    val onboardingCompleted: Boolean = false,
    val dailyReminderEnabled: Boolean = true,
    val billReminderEnabled: Boolean = true,
    val subscriptionReminderEnabled: Boolean = true,
    val budgetWarningEnabled: Boolean = true,
    val savingsReminderEnabled: Boolean = true,
    val debtReminderEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "backup_metadata",
    indices = [Index("createdAtMillis")]
)
data class BackupMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val backupType: String,
    val fileNameOrDocId: String,
    val recordCount: Int,
    val checksumSha256: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
