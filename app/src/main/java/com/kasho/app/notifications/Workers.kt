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

/** Posts recurring expenses that became due (also runs at app start). */
class RecurringWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as KashoApp).container
        if (!container.settings.current().onboardingDone) return Result.success()
        runCatching { container.recurring.postDue() }
        return Result.success()
    }
}

/** Evening nudge: only when nothing was logged today. */
class DailyReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val container = (ctx as KashoApp).container
        val settings = container.settings.current()
        if (!settings.dailyReminder || !settings.onboardingDone) return Result.success()
        val data = container.data.filterNotNull().first()
        val start = Dates.toEpochMillis(Dates.today())
        val end = Dates.toEpochMillis(Dates.today().plusDays(1))
        val loggedToday = data.transactions.any { it.date in start until end && it.type == com.kasho.app.data.db.entity.TransactionType.EXPENSE }
        if (loggedToday) return Result.success()
        Notifications.post(
            ctx, Notifications.CHANNEL_DAILY, Notifications.ID_DAILY,
            ctx.getString(R.string.daily_reminder_title), ctx.getString(R.string.daily_reminder_text), "today",
        )
        return Result.success()
    }
}

/** Weekly backup file written to the folder the user picked. Nothing leaves the phone unless that folder syncs. */
class AutoBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val container = (ctx as KashoApp).container
        val settings = container.settings.current()
        val tree = settings.autoBackupUri ?: return Result.success()
        if (!settings.onboardingDone) return Result.success()
        return if (AutoBackup.writeNow(ctx, container, android.net.Uri.parse(tree))) Result.success() else Result.retry()
    }
}

object AutoBackup {
    /** Writes one backup file into the chosen folder. Returns false on failure (folder gone, no permission...). */
    suspend fun writeNow(ctx: Context, container: com.kasho.app.AppContainer, tree: android.net.Uri): Boolean = runCatching {
        val bytes = container.backup.export(com.kasho.app.BuildConfig.VERSION_NAME, null)
        val resolver = ctx.contentResolver
        val dir = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
        val file = android.provider.DocumentsContract.createDocument(
            resolver, dir, "application/octet-stream", "KASHO-auto-${Dates.today()}.kasho",
        ) ?: return false
        resolver.openOutputStream(file)?.use { it.write(bytes) } ?: return false
        container.settings.setLastBackupAt(System.currentTimeMillis())
        true
    }.getOrDefault(false)
}

object WorkScheduler {
    private const val DEBTS = "kasho_debt_reminders"
    private const val UPDATES = "kasho_update_check"

    private const val RECURRING = "kasho_recurring"
    private const val DAILY = "kasho_daily_reminder"
    private const val AUTO_BACKUP = "kasho_auto_backup"

    /** Recurring expenses, the evening reminder (around 21:00) and the weekly backup. */
    fun scheduleExtras(context: Context, dailyReminder: Boolean, autoBackup: Boolean) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            RECURRING, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RecurringWorker>(12, TimeUnit.HOURS).build(),
        )
        if (dailyReminder) {
            val now = java.time.LocalDateTime.now()
            var next = now.toLocalDate().atTime(21, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = java.time.Duration.between(now, next).toMinutes()
            wm.enqueueUniquePeriodicWork(
                DAILY, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS).setInitialDelay(delay, TimeUnit.MINUTES).build(),
            )
        } else {
            wm.cancelUniqueWork(DAILY)
        }
        if (autoBackup) {
            wm.enqueueUniquePeriodicWork(
                AUTO_BACKUP, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build(),
            )
        } else {
            wm.cancelUniqueWork(AUTO_BACKUP)
        }
    }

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
