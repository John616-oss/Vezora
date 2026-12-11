package com.example

import com.example.ai.AiMoneyAssistantRepository
import com.example.ai.FinancialSnapshotForAi
import com.example.data.local.*
import com.example.data.repository.VezoraBackupPayload
import com.example.ocr.ReceiptScannerProcessor
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class VezoraUnitTests {

    @Test
    fun `money utils centavo parsing and formatting are exact`() {
        assertEquals(123456L, MoneyUtils.parseToCentavos("₱1,234.56"))
        assertEquals(9900L, MoneyUtils.parseToCentavos("99"))
        assertEquals(50L, MoneyUtils.parseToCentavos("0.5"))
        assertNull(MoneyUtils.parseToCentavos("-10.00"))
        assertNull(MoneyUtils.parseToCentavos("abc"))
        assertEquals("₱1,234.56", MoneyUtils.formatPhp(123456L))
        assertEquals("₱0.00", MoneyUtils.formatPhp(0L))
        assertEquals(0.5f, MoneyUtils.calculatePercentage(5000L, 10000L), 0.001f)
        assertEquals(0f, MoneyUtils.calculatePercentage(5000L, 0L), 0.001f)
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
    fun `date utils month and calendar math are consistent`() {
        val feb2024 = DateUtils.daysInMonth(2024, 1)
        val feb2025 = DateUtils.daysInMonth(2025, 1)
        assertEquals(29, feb2024)
        assertEquals(28, feb2025)

        val dayMillis = DateUtils.dayMillis(2026, 4, 15)
        assertEquals("2026-05-15", DateUtils.formatDayKey(dayMillis))
    }

    @Test
    fun `backup payload serialization preserves all entities accurately`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val payload = VezoraBackupPayload(
            wallets = listOf(WalletEntity(id = 1L, name = "GCash", walletType = WalletTypes.GCASH, balanceCentavos = 250_000L)),
            transactions = listOf(
                TransactionEntity(
                    id = 1L,
                    type = TransactionTypes.EXPENSE,
                    amountCentavos = 15_000L,
                    categoryId = 7L,
                    walletId = 1L,
                    description = "Coffee"
                )
            ),
            budgets = listOf(BudgetEntity(id = 1L, name = "Monthly", limitCentavos = 500_000L))
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<VezoraBackupPayload>(encoded)
        assertEquals(1, decoded.wallets.size)
        assertEquals(250_000L, decoded.wallets.first().balanceCentavos)
        assertEquals("Coffee", decoded.transactions.first().description)
        assertEquals(3, decoded.totalRecordCount())
    }

    @Test
    fun `offline AI money analyst evaluates spending and affordability accurately`() {
        val ai = AiMoneyAssistantRepository()
        val snapshot = FinancialSnapshotForAi(
            totalWalletBalanceCentavos = 1_500_000L, // ₱15,000
            monthIncomeCentavos = 3_000_000L,
            monthExpenseCentavos = 1_200_000L,
            netWorthCentavos = 1_500_000L,
            topExpenseCategories = listOf("Food" to 600_000L),
            activeBudgets = listOf(Triple("Monthly Budget", 1_200_000L, 1_500_000L)),
            goals = listOf(SavingsGoalEntity(name = "Emergency Fund", targetAmountCentavos = 2_000_000L, currentAmountCentavos = 500_000L, targetDateMillis = 0L)),
            unpaidBillsCount = 1,
            unpaidBillsTotalCentavos = 150_000L,
            activeSubscriptionsMonthlyCentavos = 54_900L,
            recentTransactions = emptyList(),
            categoryMap = emptyMap()
        )

        val summary = ai.generateOfflineAnalysis("Summarize my spending this month", snapshot)
        assertTrue(summary.contains("₱15,000.00"))
        assertTrue(summary.contains("Food"))

        val budgetReply = ai.generateOfflineAnalysis("Check my budgets", snapshot)
        assertTrue(budgetReply.contains("Monthly Budget"))
        assertTrue(budgetReply.contains("80%"))

        val goalReply = ai.generateOfflineAnalysis("Review my savings goal", snapshot)
        assertTrue(goalReply.contains("Emergency Fund"))
    }

    @Test
    fun `all five theme modes are distinct and preserved in settings serialization`() {
        val modes = listOf(
            ThemeModes.DARK_NAVY,
            ThemeModes.LIGHT,
            ThemeModes.ROYAL_OBSIDIAN,
            ThemeModes.PINK_BLOSSOM,
            ThemeModes.VELVET_LAVENDER
        )
        assertEquals(5, modes.toSet().size)

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val pinkSettings = AppSettingsEntity(themeMode = ThemeModes.PINK_BLOSSOM)
        val decodedPink = json.decodeFromString<AppSettingsEntity>(json.encodeToString(pinkSettings))
        assertEquals(ThemeModes.PINK_BLOSSOM, decodedPink.themeMode)

        val lavenderSettings = AppSettingsEntity(themeMode = ThemeModes.VELVET_LAVENDER)
        val decodedLavender = json.decodeFromString<AppSettingsEntity>(json.encodeToString(lavenderSettings))
        assertEquals(ThemeModes.VELVET_LAVENDER, decodedLavender.themeMode)
    }
}
