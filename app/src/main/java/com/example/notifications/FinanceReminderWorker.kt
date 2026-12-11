package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.SubscriptionStatuses
import com.example.data.local.VezoraDatabase
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import java.util.concurrent.TimeUnit

class FinanceReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = VezoraDatabase.getInstance(applicationContext)
        val settings = db.appSettingsDao().getSettingsOnce() ?: return Result.success()
        val now = System.currentTimeMillis()

        if (settings.billReminderEnabled) {
            val upcomingBills = db.billDao().getAllOnce().filter { bill ->
                !bill.isPaid && DateUtils.daysUntil(bill.dueDateMillis, now) in 0..3
            }
            if (upcomingBills.isNotEmpty()) {
                val first = upcomingBills.first()
                val days = DateUtils.daysUntil(first.dueDateMillis, now)
                val dueLabel = if (days == 0) "due today" else "due in $days day(s)"
                NotificationHelper.showNotification(
                    applicationContext,
                    NotificationHelper.CHANNEL_BILLS,
                    2001,
                    "Upcoming Bill: ${first.title}",
                    "${MoneyUtils.formatPhp(first.amountCentavos)} is $dueLabel."
                )
            }
        }

        if (settings.subscriptionReminderEnabled) {
            val upcomingSubs = db.subscriptionDao().getAllOnce().filter { sub ->
                sub.status == SubscriptionStatuses.ACTIVE &&
                    sub.reminderEnabled &&
                    DateUtils.daysUntil(sub.nextDueDateMillis, now) in 0..3
            }
            if (upcomingSubs.isNotEmpty()) {
                val first = upcomingSubs.first()
                NotificationHelper.showNotification(
                    applicationContext,
                    NotificationHelper.CHANNEL_BILLS,
                    2002,
                    "Subscription Renewal: ${first.name}",
                    "${MoneyUtils.formatPhp(first.amountCentavos)} renews on ${DateUtils.formatShortDate(first.nextDueDateMillis)}."
                )
            }
        }

        if (settings.debtReminderEnabled) {
            val dueDebts = db.debtDao().getAllOnce().filter { debt ->
                !debt.isPaid && debt.dueDateMillis != null && DateUtils.daysUntil(debt.dueDateMillis, now) in -7..3
            }
            if (dueDebts.isNotEmpty()) {
                val first = dueDebts.first()
                val remaining = (first.totalAmountCentavos - first.paidAmountCentavos).coerceAtLeast(0L)
                NotificationHelper.showNotification(
                    applicationContext,
                    NotificationHelper.CHANNEL_BILLS,
                    2003,
                    "Debt Reminder: ${first.personName}",
                    "Remaining balance: ${MoneyUtils.formatPhp(remaining)}."
                )
            }
        }

        if (settings.dailyReminderEnabled) {
            val todayStart = DateUtils.startOfDay(now)
            val todayEnd = DateUtils.endOfDay(now)
            val todayCount = db.transactionDao().getAllOnce().count { it.timestampMillis in todayStart..todayEnd }
            if (todayCount == 0) {
                NotificationHelper.showNotification(
                    applicationContext,
                    NotificationHelper.CHANNEL_REMINDERS,
                    2004,
                    "VEZORA Daily Check-In",
                    "Keep your wealth ledger accurate — log today's expenses or check your budget."
                )
            }
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "vezora_periodic_reminders"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<FinanceReminderWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
