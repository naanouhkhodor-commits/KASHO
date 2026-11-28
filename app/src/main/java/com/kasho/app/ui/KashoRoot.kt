package com.kasho.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.navigation.KashoNavHost
import com.kasho.app.ui.theme.KashoTheme

@Composable
fun KashoRoot(data: FinanceData?, pendingDestination: String?, onDestinationHandled: () -> Unit) {
    if (data == null) return // splash screen stays visible
    // Decide the start destination once, so finishing onboarding doesn't rebuild the graph.
    val startOnboarding = remember { !data.settings.onboardingDone || data.wallets.isEmpty() }
    KashoTheme(mode = data.settings.themeMode) {
        KashoNavHost(startOnboarding, pendingDestination, onDestinationHandled)
    }
}
