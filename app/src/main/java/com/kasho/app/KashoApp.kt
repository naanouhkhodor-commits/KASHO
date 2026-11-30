package com.kasho.app

import android.app.Application
import com.kasho.app.notifications.Notifications
import com.kasho.app.notifications.WorkScheduler
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class KashoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        // Freeze exchange rates once for records that have no snapshot for the current currency
        // pair (older records after the upgrade, or a newly chosen secondary currency).
        container.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            container.settings.settings
                .map { it.onboardingDone to it.currencyPair }
                .distinctUntilChanged()
                .collect { (ready, _) -> if (ready) container.backfillSnapshots() }
        }
        // Recurring expenses that fell due while the app was closed are recorded at start.
        container.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            container.settings.settings.map { it.onboardingDone }.distinctUntilChanged()
                .collect { ready -> if (ready) runCatching { container.recurring.postDue() } }
        }
        container.scope.launch {
            container.settings.settings
                .map { it.dailyReminder to (it.autoBackupUri != null) }
                .distinctUntilChanged()
                .collect { (daily, auto) -> runCatching { WorkScheduler.scheduleExtras(this@KashoApp, daily, auto) } }
        }
        container.scope.launch {
            container.settings.settings
                .map { it.debtReminders to it.autoUpdateCheck }
                .distinctUntilChanged()
                .collect { (reminders, updates) ->
                    runCatching { WorkScheduler.schedule(this@KashoApp, reminders, updates && BuildConfig.SELF_UPDATE) }
                }
        }
    }
}
