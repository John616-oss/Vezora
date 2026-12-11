package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.BackupRepository
import com.example.data.repository.FinanceRepository
import com.example.ocr.ReceiptScannerProcessor
import com.example.util.CryptoBackupUtils
import com.example.util.MoneyUtils
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VezoraFinanceTest {

    private lateinit var context: Context
    private lateinit var db: VezoraDatabase
    private lateinit var repo: FinanceRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VezoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FinanceRepository(context, db)
        backupRepo = BackupRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `money utils centavo parsing and PHP formatting are exact`() {
        assertEquals(123456L, MoneyUtils.parseToCentavos("₱1,234.56"))
        assertEquals(9900L, MoneyUtils.parseToCentavos("99"))
        assertEquals("₱1,234.56", MoneyUtils.formatPhp(123456L))
        assertEquals(0.5f, MoneyUtils.calculatePercentage(5000L, 10000L), 0.001f)
    }

    @Test
    fun `aes gcm encryption roundtrip and pin hashing work securely`() {
        val salt = CryptoBackupUtils.generateSaltBase64()
        val hash = CryptoBackupUtils.hashPin("2580", salt)
        assertTrue(CryptoBackupUtils.verifyPin("2580", salt, hash))
        assertFalse(CryptoBackupUtils.verifyPin("1234", salt, hash))

        val payload = """{"app":"VEZORA","balance":50000}"""
        val envelope = CryptoBackupUtils.encryptText(payload, "vezora-pass-99")
        val decrypted = CryptoBackupUtils.decryptText(envelope, "vezora-pass-99")
        assertEquals(payload, decrypted)

        // Tampered checksum must fail
        assertThrows(IllegalArgumentException::class.java) {
            CryptoBackupUtils.decryptText(envelope.copy(checksumSha256 = "0".repeat(64)), "vezora-pass-99")
        }
    }

    @Test
    fun `receipt parser extracts merchant, PHP total, and date`() {
        val sampleReceipt = """
            MERCURY DRUG CORPORATION
            OR # 884210
            Date: 11/15/2026
            VITAMIN C 250.00
            GRAND TOTAL ₱ 458.75
            THANK YOU
        """.trimIndent()

        val parsed = ReceiptScannerProcessor.parseReceiptText(sampleReceipt, "/tmp/r.jpg")
        assertEquals("MERCURY DRUG CORPORATION", parsed.merchantName)
        assertEquals(45875L, parsed.amountCentavos)
        assertNotNull(parsed.dateMillis)
    }

    @Test
    fun `ledger transfers and savings deposits never inflate income or expenses`() = runTest {
        repo.ensureSeeded()
        val wallets = db.walletDao().getAllOnce()
        assertTrue(wallets.size >= 5)

        val cash = wallets.first { it.walletType == WalletTypes.CASH }
        val gcash = wallets.first { it.walletType == WalletTypes.GCASH }
        val salaryCat = db.categoryDao().getAllOnce().first { it.type == CategoryTypes.INCOME }
        val foodCat = db.categoryDao().getAllOnce().first { it.type == CategoryTypes.EXPENSE }

        // 1. Add ₱10,000.00 salary income into GCash
        repo.addTransaction(
            TransactionEntity(
                type = TransactionTypes.INCOME,
                amountCentavos = 1_000_000L,
                categoryId = salaryCat.id,
                walletId = gcash.id,
                description = "Monthly Salary"
            )
        )
        // 2. Add ₱500.00 food expense from Cash
        repo.addTransaction(
            TransactionEntity(
                type = TransactionTypes.EXPENSE,
                amountCentavos = 50_000L,
                categoryId = foodCat.id,
                walletId = cash.id,
                description = "Jollibee"
            )
        )
        // 3. Transfer ₱2,000.00 from GCash -> Cash
        repo.addTransaction(
            TransactionEntity(
                type = TransactionTypes.TRANSFER,
                amountCentavos = 200_000L,
                categoryId = 0L,
                walletId = gcash.id,
                targetWalletId = cash.id,
                description = "GCash Cash-out"
            )
        )

        val updatedGcash = db.walletDao().getById(gcash.id)!!
        val updatedCash = db.walletDao().getById(cash.id)!!
        assertEquals(800_000L, updatedGcash.balanceCentavos)
        assertEquals(150_000L, updatedCash.balanceCentavos)

        val allTxs = db.transactionDao().getAllOnce()
        val totalIncome = allTxs.filter { it.type == TransactionTypes.INCOME }.sumOf { it.amountCentavos }
        val totalExpense = allTxs.filter { it.type == TransactionTypes.EXPENSE }.sumOf { it.amountCentavos }
        assertEquals(1_000_000L, totalIncome)
        assertEquals(50_000L, totalExpense)

        // 4. Savings goal deposit deducts wallet without changing income/expense
        val goalId = db.savingsGoalDao().insert(
            SavingsGoalEntity(
                name = "Emergency Fund",
                goalType = "EMERGENCY_FUND",
                targetAmountCentavos = 1_000_000L,
                targetDateMillis = System.currentTimeMillis() + 86_400_000L * 90
            )
        )
        repo.adjustSavingsGoal(goalId, 100_000L, isDeposit = true, walletId = gcash.id, note = "Reserve")
        assertEquals(700_000L, db.walletDao().getById(gcash.id)!!.balanceCentavos)
        assertEquals(100_000L, db.savingsGoalDao().getById(goalId)!!.currentAmountCentavos)

        // 5. Encrypted Backup Export + Restore roundtrip
        val encrypted = backupRepo.exportEncryptedJson("secret-key")
        db.transactionDao().deleteAll()
        assertTrue(db.transactionDao().getAllOnce().isEmpty())

        val restoredCount = backupRepo.restoreFromJsonOrEncrypted(encrypted, "secret-key")
        assertTrue(restoredCount > 0)
        assertEquals(3, db.transactionDao().getAllOnce().size)
    }
}
