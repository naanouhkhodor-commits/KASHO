package com.kasho.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.glass.GlassTheme
import com.kasho.app.ui.components.rememberKashoHaptics
import androidx.compose.runtime.remember
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.navigation.KashoNavHost
import com.kasho.app.ui.theme.KashoTheme

@Composable
fun KashoRoot(data: FinanceData?, pendingDestination: String?, onDestinationHandled: () -> Unit) {
    if (data == null) return // splash screen stays visible
    com.kasho.app.core.money.Money.lbpThousands = data.settings.lbpThousands
    // Decide the start destination once, so finishing onboarding doesn't rebuild the graph.
    val startOnboarding = remember { !data.settings.onboardingDone || data.wallets.isEmpty() }
    val appearance = data.settings.appearance
    AppearanceScope(appearance) {
        KashoTheme(mode = data.settings.themeMode, appearance = appearance) {
            GlassTheme(smooth = data.settings.reduceEffects, appearance = appearance) {
                val haptics = rememberKashoHaptics(data.settings.haptics)
                CompositionLocalProvider(LocalHaptics provides haptics) {
                    KashoNavHost(startOnboarding, pendingDestination, onDestinationHandled)
                }
            }
        }
    }
}

/**
 * Sizes from Settings › Appearance: text size scales every text (sp), interface size scales every
 * dp (cards, buttons, icons, spacing, list items), and the per-component multipliers reach the
 * shared glass components through [LocalUiTokens].
 */
@Composable
fun AppearanceScope(appearance: com.kasho.app.ui.appearance.AppearanceConfig, content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalDensity.current
    val density = remember(base, appearance.uiScale, appearance.fontScale) {
        androidx.compose.ui.unit.Density(base.density * appearance.uiScale, base.fontScale * appearance.fontScale)
    }
    val tokens = remember(appearance) {
        com.kasho.app.ui.appearance.UiTokens(appearance.cardScale, appearance.buttonScale, appearance.iconScale, appearance.density.factor)
    }
    CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides density,
        com.kasho.app.ui.appearance.LocalUiTokens provides tokens,
        content = content,
    )
}
