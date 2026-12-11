package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        UserProfileEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        WalletEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        SavingsChallengeEntity::class,
        SavingsLogEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        SubscriptionEntity::class,
        BillEntity::class,
        ReminderEntity::class,
        AssetEntity::class,
        LiabilityEntity::class,
        AchievementEntity::class,
        AppSettingsEntity::class,
        BackupMetadataEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VezoraDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun walletDao(): WalletDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun savingsChallengeDao(): SavingsChallengeDao
    abstract fun savingsLogDao(): SavingsLogDao
    abstract fun debtDao(): DebtDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun billDao(): BillDao
    abstract fun reminderDao(): ReminderDao
    abstract fun assetDao(): AssetDao
    abstract fun liabilityDao(): LiabilityDao
    abstract fun achievementDao(): AchievementDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun backupMetadataDao(): BackupMetadataDao

    companion object {
        private const val DB_NAME = "vezora_finance.db"

        @Volatile
        private var INSTANCE: VezoraDatabase? = null

        private val seedMutex = Mutex()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `purchase_entitlements`")
                db.execSQL("UPDATE `savings_challenges` SET `isPremium` = 0")
            }
        }

        fun getInstance(context: Context): VezoraDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VezoraDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedDatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedDefaultsIfNeeded(db: VezoraDatabase) {
            seedMutex.withLock {
                if (db.userProfileDao().getProfileOnce() == null) {
                    db.userProfileDao().upsert(UserProfileEntity())
                }
                if (db.appSettingsDao().getSettingsOnce() == null) {
                    db.appSettingsDao().upsert(AppSettingsEntity())
                }
                if (db.categoryDao().getAllOnce().isEmpty()) {
                    db.categoryDao().insertAll(defaultCategories())
                }
                if (db.walletDao().getAllOnce().isEmpty()) {
                    db.walletDao().insertAll(defaultWallets())
                }
                if (db.savingsChallengeDao().getAllOnce().isEmpty()) {
                    db.savingsChallengeDao().insertAll(defaultChallenges())
                }
                if (db.achievementDao().getAllOnce().isEmpty()) {
                    db.achievementDao().insertAll(defaultAchievements())
                }
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            // Income categories
            CategoryEntity(name = "Salary", type = CategoryTypes.INCOME, iconName = "work", colorHex = 0xFF45C48AL, isDefault = true, sortOrder = 1),
            CategoryEntity(name = "Business", type = CategoryTypes.INCOME, iconName = "storefront", colorHex = 0xFF38B2ACL, isDefault = true, sortOrder = 2),
            CategoryEntity(name = "Freelance", type = CategoryTypes.INCOME, iconName = "laptop", colorHex = 0xFF4FD1C5L, isDefault = true, sortOrder = 3),
            CategoryEntity(name = "Allowance", type = CategoryTypes.INCOME, iconName = "redeem", colorHex = 0xFFE7C77AL, isDefault = true, sortOrder = 4),
            CategoryEntity(name = "Investment", type = CategoryTypes.INCOME, iconName = "trending_up", colorHex = 0xFF68D391L, isDefault = true, sortOrder = 5),
            CategoryEntity(name = "Other Income", type = CategoryTypes.INCOME, iconName = "add_card", colorHex = 0xFF9AE6B4L, isDefault = true, sortOrder = 6),
            // Expense categories
            CategoryEntity(name = "Food", type = CategoryTypes.EXPENSE, iconName = "restaurant", colorHex = 0xFFF07878L, isDefault = true, sortOrder = 1),
            CategoryEntity(name = "Transportation", type = CategoryTypes.EXPENSE, iconName = "directions_car", colorHex = 0xFFF6AD55L, isDefault = true, sortOrder = 2),
            CategoryEntity(name = "Shopping", type = CategoryTypes.EXPENSE, iconName = "shopping_bag", colorHex = 0xFFED64A6L, isDefault = true, sortOrder = 3),
            CategoryEntity(name = "Bills", type = CategoryTypes.EXPENSE, iconName = "receipt_long", colorHex = 0xFF63B3EDL, isDefault = true, sortOrder = 4),
            CategoryEntity(name = "Rent", type = CategoryTypes.EXPENSE, iconName = "home", colorHex = 0xFFB794F4L, isDefault = true, sortOrder = 5),
            CategoryEntity(name = "Entertainment", type = CategoryTypes.EXPENSE, iconName = "movie", colorHex = 0xFFFC8181L, isDefault = true, sortOrder = 6),
            CategoryEntity(name = "Health", type = CategoryTypes.EXPENSE, iconName = "medical_services", colorHex = 0xFF4FD1C5L, isDefault = true, sortOrder = 7),
            CategoryEntity(name = "Education", type = CategoryTypes.EXPENSE, iconName = "school", colorHex = 0xFF7F9CF5L, isDefault = true, sortOrder = 8),
            CategoryEntity(name = "Travel", type = CategoryTypes.EXPENSE, iconName = "flight", colorHex = 0xFFFBD38DL, isDefault = true, sortOrder = 9),
            CategoryEntity(name = "Family", type = CategoryTypes.EXPENSE, iconName = "family_restroom", colorHex = 0xFFE7C77AL, isDefault = true, sortOrder = 10),
            CategoryEntity(name = "Other Expenses", type = CategoryTypes.EXPENSE, iconName = "category", colorHex = 0xFFAAB5C8L, isDefault = true, sortOrder = 11)
        )

        fun defaultWallets(): List<WalletEntity> = listOf(
            WalletEntity(name = "Cash", walletType = WalletTypes.CASH, balanceCentavos = 0L, colorHex = 0xFFE7C77AL, iconName = "payments"),
            WalletEntity(name = "GCash", walletType = WalletTypes.GCASH, balanceCentavos = 0L, colorHex = 0xFF3B82F6L, iconName = "phone_android"),
            WalletEntity(name = "Maya", walletType = WalletTypes.MAYA, balanceCentavos = 0L, colorHex = 0xFF45C48AL, iconName = "account_balance_wallet"),
            WalletEntity(name = "Bank Account", walletType = WalletTypes.BANK, balanceCentavos = 0L, colorHex = 0xFFC5A45EL, iconName = "account_balance")
        )

        fun defaultChallenges(): List<SavingsChallengeEntity> = listOf(
            SavingsChallengeEntity(
                title = "30-Day ₱3,000 Challenge",
                challengeType = "DAY_30",
                targetAmountCentavos = 300_000L,
                totalSteps = 30,
                stepAmountCentavos = 10_000L,
                isPremium = false
            ),
            SavingsChallengeEntity(
                title = "52-Week Peso Builder",
                challengeType = "WEEK_52",
                targetAmountCentavos = 137_800_00L,
                totalSteps = 52,
                stepAmountCentavos = 26_500L,
                isPremium = false
            ),
            SavingsChallengeEntity(
                title = "Daily ₱50 Ipon Challenge",
                challengeType = "DAILY",
                targetAmountCentavos = 182_500_00L,
                totalSteps = 365,
                stepAmountCentavos = 5_000L,
                isPremium = false
            )
        )

        fun defaultAchievements(): List<AchievementEntity> = listOf(
            AchievementEntity(code = "FIRST_TX", title = "First Ledger Entry", description = "Record your first income or expense in VEZORA.", iconName = "stars", targetProgress = 1),
            AchievementEntity(code = "FIRST_GOAL", title = "Goal Setter", description = "Create your first savings goal.", iconName = "flag", targetProgress = 1),
            AchievementEntity(code = "STREAK_7", title = "7-Day Savings Streak", description = "Complete 7 savings deposits or challenge check-ins.", iconName = "local_fire_department", targetProgress = 7),
            AchievementEntity(code = "STREAK_30", title = "30-Day Wealth Habit", description = "Complete 30 savings deposits or challenge check-ins.", iconName = "workspace_premium", targetProgress = 30),
            AchievementEntity(code = "BUDGET_MASTER", title = "Budget Master", description = "Stay within an active budget with at least 10 logged expenses.", iconName = "verified", targetProgress = 10),
            AchievementEntity(code = "NO_SPEND_DAY", title = "No-Spend Day", description = "Log an income or savings entry without expenses today.", iconName = "shield", targetProgress = 1),
            AchievementEntity(code = "GOAL_COMPLETED", title = "Goal Achieved", description = "Reach 100% of any savings goal target.", iconName = "emoji_events", targetProgress = 1)
        )
    }

    private class SeedDatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    seedDefaultsIfNeeded(database)
                }
            }
        }
    }
}
