package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.data.local.BudgetPeriods
import com.example.data.local.TransactionTypes
import com.example.data.local.VezoraDatabase
import com.example.util.DateUtils
import com.example.util.MoneyUtils

class VezoraWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = VezoraDatabase.getInstance(context)
        val wallets = db.walletDao().getAllOnce().filter { !it.isArchived }
        val totalBalance = wallets.sumOf { it.balanceCentavos }

        val monthStart = DateUtils.startOfMonth()
        val monthExpenses = db.transactionDao().getAllOnce()
            .filter { it.type == TransactionTypes.EXPENSE && it.timestampMillis >= monthStart }
            .sumOf { it.amountCentavos }

        val monthlyBudgetLimit = db.budgetDao().getAllOnce()
            .filter { it.isActive && it.period == BudgetPeriods.MONTHLY && it.categoryId == null }
            .sumOf { it.limitCentavos }
            .takeIf { it > 0L }
            ?: db.budgetDao().getAllOnce()
                .filter { it.isActive && it.period == BudgetPeriods.MONTHLY }
                .sumOf { it.limitCentavos }

        val remainingBudgetText = if (monthlyBudgetLimit > 0L) {
            MoneyUtils.formatCompactPhp(monthlyBudgetLimit - monthExpenses)
        } else {
            "No limit"
        }

        val quickAddIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.example.vezora.QUICK_ADD_EXPENSE"
            putExtra("quick_add_expense", true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF101B32)))
                    .padding(14.dp)
                    .clickable(actionStartActivity(openAppIntent))
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "VEZORA BALANCE",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFE7C77A)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = MoneyUtils.formatPhp(totalBalance),
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Box(
                        modifier = GlanceModifier
                            .background(ColorProvider(Color(0xFFE7C77A)))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable(actionStartActivity(quickAddIntent))
                    ) {
                        Text(
                            text = "+ Expense",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF101B32)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(10.dp))

                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "Month Expenses",
                            style = TextStyle(color = ColorProvider(Color(0xFFAAB5C8)), fontSize = 11.sp)
                        )
                        Text(
                            text = MoneyUtils.formatCompactPhp(monthExpenses),
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFF07878)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "Remaining Budget",
                            style = TextStyle(color = ColorProvider(Color(0xFFAAB5C8)), fontSize = 11.sp)
                        )
                        Text(
                            text = remainingBudgetText,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF45C48A)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            try {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(VezoraWidget::class.java)
                val widget = VezoraWidget()
                ids.forEach { widget.update(context, it) }
            } catch (_: Exception) {
                // Safe no-op if widget host is unavailable in tests.
            }
        }
    }
}

class VezoraWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VezoraWidget()
}
