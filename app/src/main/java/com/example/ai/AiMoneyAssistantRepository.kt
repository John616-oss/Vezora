package com.example.ai

import android.util.Log
import com.example.data.local.*
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

data class FinancialSnapshotForAi(
    val totalWalletBalanceCentavos: Long,
    val monthIncomeCentavos: Long,
    val monthExpenseCentavos: Long,
    val netWorthCentavos: Long,
    val topExpenseCategories: List<Pair<String, Long>>,
    val activeBudgets: List<Triple<String, Long, Long>>, // name, spent, limit
    val goals: List<SavingsGoalEntity>,
    val unpaidBillsCount: Int,
    val unpaidBillsTotalCentavos: Long,
    val activeSubscriptionsMonthlyCentavos: Long,
    val recentTransactions: List<TransactionEntity>,
    val categoryMap: Map<Long, CategoryEntity>
)

sealed interface AiStreamEvent {
    data object Loading : AiStreamEvent
    data class Streaming(val partialText: String) : AiStreamEvent
    data class Complete(val fullText: String) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

class AiMoneyAssistantRepository {

    companion object {
        private const val TAG = "VezoraAiAssistant"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val systemPrompt: Content = content {
        text(
            "You are VEZORA AI Money Assistant, a concise, practical Philippine Peso (₱ PHP) personal finance coach. " +
                "Base all numbers strictly on the provided user ledger summary. Never invent transactions. " +
                "Give actionable, clear advice in clean bullet points without excessive markdown."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * 100% offline deterministic financial analysis derived strictly from Room records.
     */
    fun generateOfflineAnalysis(query: String, snapshot: FinancialSnapshotForAi): String {
        val q = query.lowercase()
        val savingsRate = if (snapshot.monthIncomeCentavos > 0L) {
            val net = snapshot.monthIncomeCentavos - snapshot.monthExpenseCentavos
            ((net.toDouble() / snapshot.monthIncomeCentavos.toDouble()) * 100).toInt()
        } else 0

        // Check if user asks about a specific category
        val matchedCategory = snapshot.categoryMap.values.firstOrNull { cat ->
            q.contains(cat.name.lowercase())
        }
        if (matchedCategory != null) {
            val monthStart = DateUtils.startOfMonth()
            val catTotal = snapshot.recentTransactions.filter {
                it.categoryId == matchedCategory.id && it.timestampMillis >= monthStart
            }.sumOf { it.amountCentavos }
            val count = snapshot.recentTransactions.count {
                it.categoryId == matchedCategory.id && it.timestampMillis >= monthStart
            }
            return buildString {
                appendLine("Offline Category Insight: ${matchedCategory.name}")
                appendLine("• This month: ${MoneyUtils.formatPhp(catTotal)} across $count transaction(s).")
                if (snapshot.monthExpenseCentavos > 0L && matchedCategory.type == CategoryTypes.EXPENSE) {
                    val share = ((catTotal.toDouble() / snapshot.monthExpenseCentavos.toDouble()) * 100).toInt()
                    appendLine("• Share of monthly spending: $share%.")
                }
            }.trim()
        }

        if (q.contains("budget") || q.contains("overspend")) {
            return buildString {
                appendLine("Offline Budget Review:")
                if (snapshot.activeBudgets.isEmpty()) {
                    appendLine("• No active budgets configured yet. Set a Monthly Budget in Plan -> Budgets to track 50%, 80%, and 100% thresholds.")
                } else {
                    snapshot.activeBudgets.forEach { (name, spent, limit) ->
                        val pct = (MoneyUtils.calculatePercentage(spent, limit) * 100).toInt()
                        val remaining = limit - spent
                        appendLine("• $name: $pct% used (${MoneyUtils.formatPhp(spent)} / ${MoneyUtils.formatPhp(limit)}). Remaining: ${MoneyUtils.formatPhp(remaining)}.")
                    }
                }
            }.trim()
        }

        if (q.contains("save") || q.contains("goal") || q.contains("target")) {
            return buildString {
                appendLine("Offline Savings Target Calculator:")
                if (snapshot.goals.isEmpty()) {
                    val suggestedTarget = (snapshot.monthIncomeCentavos * 0.20).toLong()
                    appendLine("• Recommended monthly savings (20% rule): ${MoneyUtils.formatPhp(suggestedTarget)}.")
                } else {
                    snapshot.goals.filter { !it.isCompleted }.forEach { goal ->
                        val remaining = (goal.targetAmountCentavos - goal.currentAmountCentavos).coerceAtLeast(0L)
                        val daysLeft = DateUtils.daysUntil(goal.targetDateMillis).coerceAtLeast(1)
                        val monthsLeft = (daysLeft / 30.0).coerceAtLeast(1.0)
                        val monthlyNeeded = (remaining / monthsLeft).toLong()
                        appendLine("• ${goal.name}: ${MoneyUtils.formatPhp(remaining)} left ($daysLeft days). Save ~${MoneyUtils.formatPhp(monthlyNeeded)}/month to hit target.")
                    }
                }
            }.trim()
        }

        // Default comprehensive offline summary
        return buildString {
            appendLine("VEZORA Offline Financial Summary (This Month)")
            appendLine("• Total Wallet Balance: ${MoneyUtils.formatPhp(snapshot.totalWalletBalanceCentavos)}")
            appendLine("• Monthly Income: ${MoneyUtils.formatPhp(snapshot.monthIncomeCentavos)}")
            appendLine("• Monthly Expenses: ${MoneyUtils.formatPhp(snapshot.monthExpenseCentavos)}")
            appendLine("• Net Worth: ${MoneyUtils.formatPhp(snapshot.netWorthCentavos)}")
            if (snapshot.monthIncomeCentavos > 0L) {
                appendLine("• Savings Rate: $savingsRate% (Target: 20%+)")
            }
            if (snapshot.topExpenseCategories.isNotEmpty()) {
                appendLine("\nTop Spending Categories:")
                snapshot.topExpenseCategories.take(3).forEachIndexed { idx, (name, amt) ->
                    appendLine("${idx + 1}. $name: ${MoneyUtils.formatPhp(amt)}")
                }
            }
            if (snapshot.unpaidBillsCount > 0) {
                appendLine("\nUpcoming Unpaid Bills: ${snapshot.unpaidBillsCount} (${MoneyUtils.formatPhp(snapshot.unpaidBillsTotalCentavos)})")
            }
            if (snapshot.activeSubscriptionsMonthlyCentavos > 0L) {
                appendLine("Recurring Active Subscriptions: ~${MoneyUtils.formatPhp(snapshot.activeSubscriptionsMonthlyCentavos)}/mo")
            }
        }.trim()
    }

    fun askCloudGeminiStream(
        question: String,
        snapshot: FinancialSnapshotForAi
    ): Flow<AiStreamEvent> = flow {
        emit(AiStreamEvent.Loading)
        val contextSummary = buildString {
            appendLine("User Financial Summary (Philippine Peso ₱):")
            appendLine("Total Wallet Balance: ${MoneyUtils.formatPhp(snapshot.totalWalletBalanceCentavos)}")
            appendLine("This Month Income: ${MoneyUtils.formatPhp(snapshot.monthIncomeCentavos)}")
            appendLine("This Month Expenses: ${MoneyUtils.formatPhp(snapshot.monthExpenseCentavos)}")
            appendLine("Net Worth: ${MoneyUtils.formatPhp(snapshot.netWorthCentavos)}")
            appendLine("Top Categories: " + snapshot.topExpenseCategories.take(5).joinToString { "${it.first}=${MoneyUtils.formatPhp(it.second)}" })
            appendLine("Active Budgets: " + snapshot.activeBudgets.joinToString { "${it.first}(${MoneyUtils.formatPhp(it.second)}/${MoneyUtils.formatPhp(it.third)})" })
            appendLine("Savings Goals: " + snapshot.goals.take(5).joinToString { "${it.name}(${MoneyUtils.formatPhp(it.currentAmountCentavos)}/${MoneyUtils.formatPhp(it.targetAmountCentavos)})" })
            appendLine("Unpaid Bills: ${snapshot.unpaidBillsCount} totaling ${MoneyUtils.formatPhp(snapshot.unpaidBillsTotalCentavos)}")
            appendLine("Recent Transactions:")
            snapshot.recentTransactions.take(15).forEach { tx ->
                val cat = snapshot.categoryMap[tx.categoryId]?.name ?: tx.type
                appendLine("- ${DateUtils.formatShortDate(tx.timestampMillis)} | ${tx.type} | $cat | ${tx.description} | ${MoneyUtils.formatPhp(tx.amountCentavos)}")
            }
            appendLine("\nUser Question: $question")
        }

        try {
            val fullText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(contextSummary).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Streaming(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isNotBlank()) {
                emit(AiStreamEvent.Complete(fullText))
            } else {
                emit(AiStreamEvent.Error("AI returned an empty response. Try offline analysis or retry."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cloud AI timed out after failover", e)
            emit(AiStreamEvent.Error("Cloud AI request timed out. Offline analysis remains available anytime."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud AI failure", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Cloud AI request failed."))
        }
    }
}
