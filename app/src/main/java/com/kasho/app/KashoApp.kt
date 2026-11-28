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
        container.scope.launch {
            container.settings.settings
                .map { it.debtReminders to it.autoUpdateCheck }
                .distinctUntilChanged()
                .collect { (reminders, updates) ->
                    runCatching { WorkScheduler.schedule(this@KashoApp, reminders, updates) }
                }
        }
    }
}
