package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.CryptoBackupUtils
import com.example.util.EncryptedEnvelope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class VezoraBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val userProfile: UserProfileEntity? = null,
    val categories: List<CategoryEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsChallenges: List<SavingsChallengeEntity> = emptyList(),
    val savingsLogs: List<SavingsLogEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val assets: List<AssetEntity> = emptyList(),
    val liabilities: List<LiabilityEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList()
) {
    fun totalRecordCount(): Int =
        categories.size + wallets.size + transactions.size + budgets.size +
            savingsGoals.size + savingsChallenges.size + savingsLogs.size +
            debts.size + debtPayments.size + subscriptions.size + bills.size +
            reminders.size + assets.size + liabilities.size
}

@Serializable
data class EncryptedBackupFile(
    val format: String = "VEZORA_ENCRYPTED_BACKUP",
    val version: Int = 1,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val recordCount: Int,
    val checksumSha256: String,
    val ivBase64: String,
    val saltBase64: String,
    val ciphertextBase64: String
)

class BackupRepository(private val db: VezoraDatabase) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun buildSnapshot(): VezoraBackupPayload {
        return VezoraBackupPayload(
            schemaVersion = 1,
            exportedAtMillis = System.currentTimeMillis(),
            userProfile = db.userProfileDao().getProfileOnce(),
            categories = db.categoryDao().getAllOnce(),
            wallets = db.walletDao().getAllOnce(),
            transactions = db.transactionDao().getAllOnce(),
            budgets = db.budgetDao().getAllOnce(),
            savingsGoals = db.savingsGoalDao().getAllOnce(),
            savingsChallenges = db.savingsChallengeDao().getAllOnce(),
            savingsLogs = db.savingsLogDao().getAllOnce(),
            debts = db.debtDao().getAllOnce(),
            debtPayments = db.debtPaymentDao().getAllOnce(),
            subscriptions = db.subscriptionDao().getAllOnce(),
            bills = db.billDao().getAllOnce(),
            reminders = db.reminderDao().getAllOnce(),
            assets = db.assetDao().getAllOnce(),
            liabilities = db.liabilityDao().getAllOnce(),
            achievements = db.achievementDao().getAllOnce()
        )
    }

    suspend fun exportPlainJson(): String {
        val payload = buildSnapshot()
        val raw = json.encodeToString(payload)
        db.backupMetadataDao().insert(
            BackupMetadataEntity(
                backupType = "JSON_EXPORT",
                fileNameOrDocId = "vezora_export_${payload.exportedAtMillis}.json",
                recordCount = payload.totalRecordCount(),
                checksumSha256 = CryptoBackupUtils.sha256Hex(raw.toByteArray(Charsets.UTF_8))
            )
        )
        return raw
    }

    suspend fun exportEncryptedJson(passphrase: String): String {
        val payload = buildSnapshot()
        val raw = json.encodeToString(payload)
        val envelope = CryptoBackupUtils.encryptText(raw, passphrase)
        val fileObj = EncryptedBackupFile(
            recordCount = payload.totalRecordCount(),
            checksumSha256 = envelope.checksumSha256,
            ivBase64 = envelope.ivBase64,
            saltBase64 = envelope.saltBase64,
            ciphertextBase64 = envelope.ciphertextBase64
        )
        db.backupMetadataDao().insert(
            BackupMetadataEntity(
                backupType = "LOCAL_ENCRYPTED",
                fileNameOrDocId = "vezora_backup_${fileObj.createdAtMillis}.vezora",
                recordCount = payload.totalRecordCount(),
                checksumSha256 = envelope.checksumSha256
            )
        )
        return json.encodeToString(fileObj)
    }

    suspend fun restoreFromJsonOrEncrypted(rawContent: String, passphrase: String?): Int {
        val trimmed = rawContent.trim()
        val payloadJson = if (trimmed.contains("VEZORA_ENCRYPTED_BACKUP")) {
            val fileObj = json.decodeFromString<EncryptedBackupFile>(trimmed)
            require(fileObj.version <= 1) { "Unsupported backup version ${fileObj.version}" }
            require(!passphrase.isNullOrBlank()) { "Passphrase required to decrypt backup." }
            CryptoBackupUtils.decryptText(
                EncryptedEnvelope(
                    ivBase64 = fileObj.ivBase64,
                    saltBase64 = fileObj.saltBase64,
                    ciphertextBase64 = fileObj.ciphertextBase64,
                    checksumSha256 = fileObj.checksumSha256
                ),
                passphrase
            )
        } else {
            trimmed
        }

        val payload = json.decodeFromString<VezoraBackupPayload>(payloadJson)
        require(payload.schemaVersion <= 1) { "Unsupported schema version ${payload.schemaVersion}" }
        return applySnapshotSafely(payload)
    }

    suspend fun applySnapshotSafely(payload: VezoraBackupPayload): Int {
        // Duplicate prevention & validation using primary keys via REPLACE + clean replace inside transaction
        db.withTransaction {
            db.debtPaymentDao().deleteAll()
            db.debtDao().deleteAll()
            db.transactionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.savingsGoalDao().deleteAll()
            db.savingsChallengeDao().deleteAll()
            db.savingsLogDao().deleteAll()
            db.subscriptionDao().deleteAll()
            db.billDao().deleteAll()
            db.reminderDao().deleteAll()
            db.assetDao().deleteAll()
            db.liabilityDao().deleteAll()
            db.categoryDao().deleteAll()
            db.walletDao().deleteAll()

            payload.userProfile?.let { db.userProfileDao().upsert(it) }
            if (payload.categories.isNotEmpty()) db.categoryDao().insertAll(payload.categories.distinctBy { it.id })
            if (payload.wallets.isNotEmpty()) db.walletDao().insertAll(payload.wallets.distinctBy { it.id })
            if (payload.transactions.isNotEmpty()) db.transactionDao().insertAll(payload.transactions.distinctBy { it.id })
            if (payload.budgets.isNotEmpty()) db.budgetDao().insertAll(payload.budgets.distinctBy { it.id })
            if (payload.savingsGoals.isNotEmpty()) db.savingsGoalDao().insertAll(payload.savingsGoals.distinctBy { it.id })
            if (payload.savingsChallenges.isNotEmpty()) db.savingsChallengeDao().insertAll(payload.savingsChallenges.distinctBy { it.id })
            if (payload.savingsLogs.isNotEmpty()) db.savingsLogDao().insertAll(payload.savingsLogs.distinctBy { it.id })
            if (payload.debts.isNotEmpty()) db.debtDao().insertAll(payload.debts.distinctBy { it.id })
            if (payload.debtPayments.isNotEmpty()) db.debtPaymentDao().insertAll(payload.debtPayments.distinctBy { it.id })
            if (payload.subscriptions.isNotEmpty()) db.subscriptionDao().insertAll(payload.subscriptions.distinctBy { it.id })
            if (payload.bills.isNotEmpty()) db.billDao().insertAll(payload.bills.distinctBy { it.id })
            if (payload.reminders.isNotEmpty()) db.reminderDao().insertAll(payload.reminders.distinctBy { it.id })
            if (payload.assets.isNotEmpty()) db.assetDao().insertAll(payload.assets.distinctBy { it.id })
            if (payload.liabilities.isNotEmpty()) db.liabilityDao().insertAll(payload.liabilities.distinctBy { it.id })
            if (payload.achievements.isNotEmpty()) db.achievementDao().insertAll(payload.achievements.distinctBy { it.code })
        }
        VezoraDatabase.seedDefaultsIfNeeded(db)
        return payload.totalRecordCount()
    }

    suspend fun recordCsvExportMetadata(recordCount: Int, csvContent: String) {
        db.backupMetadataDao().insert(
            BackupMetadataEntity(
                backupType = "CSV_EXPORT",
                fileNameOrDocId = "vezora_transactions_${System.currentTimeMillis()}.csv",
                recordCount = recordCount,
                checksumSha256 = CryptoBackupUtils.sha256Hex(csvContent.toByteArray(Charsets.UTF_8))
            )
        )
    }
}
