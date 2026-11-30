package com.kasho.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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

    /** App lock: true until unlocked, and again after 30 s in the background. Only matters when the setting is on. */
    private var locked by mutableStateOf(true)
    private var stoppedAt = 0L
    private var prompting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as KashoApp).container
        // Keep the splash only until the first local data snapshot is ready (fast: local DB).
        splash.setKeepOnScreenCondition { container.data.value == null }
        enableEdgeToEdge()
        pendingDestination = intent?.getStringExtra(Notifications.EXTRA_DESTINATION)
        // Screen privacy: no screenshots / screen recording, blank preview in Recent apps.
        // Applied straight from the setting (not from a Compose frame), so it is in place
        // before anything is drawn and follows the switch immediately.
        lifecycleScope.launch {
            container.settings.settings.map { it.screenPrivacy }.distinctUntilChanged().collect { secure ->
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        setContent {
            val data by container.data.collectAsStateWithLifecycle()
            KashoRoot(data, pendingDestination, locked = locked, onUnlock = ::authenticate) { pendingDestination = null }
        }
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > LOCK_AFTER_MS) locked = true
        // Recurring expenses that fell due while KASHO was in the background.
        val container = (application as KashoApp).container
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (container.settings.current().onboardingDone) runCatching { container.recurring.postDue() }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) stoppedAt = System.currentTimeMillis()
    }

    /** Fingerprint / face, or the phone's PIN / pattern / password as a fallback. */
    private fun authenticate() {
        if (!locked || prompting) return
        val authenticators = androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
            androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (androidx.biometric.BiometricManager.from(this).canAuthenticate(authenticators) != androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
            // No screen lock on the phone any more: nothing to check against, so don't lock the user out.
            locked = false
            return
        }
        prompting = true
        val prompt = androidx.biometric.BiometricPrompt(
            this,
            androidx.core.content.ContextCompat.getMainExecutor(this),
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    prompting = false; locked = false
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { prompting = false }
            },
        )
        prompt.authenticate(
            androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.unlock_title))
                .setAllowedAuthenticators(authenticators)
                .build(),
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifications.EXTRA_DESTINATION)?.let { pendingDestination = it }
    }

    private companion object {
        const val LOCK_AFTER_MS = 30_000L
    }
}
