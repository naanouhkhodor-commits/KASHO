package com.kasho.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kasho.app.notifications.Notifications
import com.kasho.app.ui.KashoRoot

class MainActivity : AppCompatActivity() {
    private var pendingDestination by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as KashoApp).container
        // Keep the splash only until the first local data snapshot is ready (fast: local DB).
        splash.setKeepOnScreenCondition { container.data.value == null }
        enableEdgeToEdge()
        pendingDestination = intent?.getStringExtra(Notifications.EXTRA_DESTINATION)
        setContent {
            val data by container.data.collectAsStateWithLifecycle()
            KashoRoot(data, pendingDestination) { pendingDestination = null }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifications.EXTRA_DESTINATION)?.let { pendingDestination = it }
    }
}
