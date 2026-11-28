package com.kasho.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kasho.app.KashoApp
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.data.update.UpdateCheckResult
import com.kasho.app.domain.FinanceCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import java.util.concurrent.TimeUnit

/** Daily check for debts that are due tomorrow, today, or overdue. Runs fully offline. */
class DebtReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val container = (ctx as KashoApp).container
        val settings = container.settings.current()
        if (!settings.debtReminders) return Result.success()
        val data = container.data.filterNotNull().first()
        val tomorrowEnd = Dates.toEpochMillis(Dates.today().plusDays(2))
        val due = data.debts.filter { d ->
            d.reminderEnabled && d.dueDate != null && d.dueDate < tomorrowEnd &&
                FinanceCalculator.remaining(d, data.paidByDebt[d.id] ?: 0) > 0
        }
        if (due.isEmpty()) return Result.success()
        val names = due.take(3).joinToString(ctx.getString(R.string.list_separator)) { it.personName } + if (due.size > 3) "…" else ""
        Notifications.post(
            ctx,
            Notifications.CHANNEL_DEBTS,
            Notifications.ID_DEBTS,
            ctx.resources.getQuantityString(R.plurals.debts_due_title, due.size, due.size),
            ctx.getString(R.string.debts_due_text, names),
            "debts",
        )
        return Result.success()
    }
}

/** Optional daily check for a new GitHub release. Sends nothing but a metadata request. */
class UpdateCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as KashoApp).container
        val settings = container.settings.current()
        if (!settings.autoUpdateCheck) return Result.success()
        when (val r = container.updates.check()) {
            is UpdateCheckResult.Available -> if (r.info.version != settings.skippedVersion) {
                val ctx = applicationContext
                Notifications.post(
                    ctx,
                    Notifications.CHANNEL_UPDATES,
                    Notifications.ID_UPDATE,
                    ctx.getString(R.string.update_available_title),
                    ctx.getString(R.string.update_available_text, r.info.version),
                    "updates",
                )
            }
            else -> Unit
        }
        return Result.success()
    }
}

object WorkScheduler {
    private const val DEBTS = "kasho_debt_reminders"
    private const val UPDATES = "kasho_update_check"

    fun schedule(context: Context, reminders: Boolean, autoUpdate: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (reminders) {
            wm.enqueueUniquePeriodicWork(
                DEBTS,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DebtReminderWorker>(1, TimeUnit.DAYS).build(),
            )
        } else {
            wm.cancelUniqueWork(DEBTS)
        }
        if (autoUpdate) {
            wm.enqueueUniquePeriodicWork(
                UPDATES,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build(),
            )
        } else {
            wm.cancelUniqueWork(UPDATES)
        }
    }
}
