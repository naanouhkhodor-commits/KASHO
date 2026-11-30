package com.kasho.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.glass.GlassTheme
import com.kasho.app.ui.components.rememberKashoHaptics
import androidx.compose.runtime.remember
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.navigation.KashoNavHost
import com.kasho.app.ui.theme.KashoTheme

@Composable
fun KashoRoot(
    data: FinanceData?,
    pendingDestination: String?,
    locked: Boolean = false,
    onUnlock: () -> Unit = {},
    onDestinationHandled: () -> Unit,
) {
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
                    // App lock: the content is covered until the phone's fingerprint / screen lock confirms.
                    if (locked && data.settings.appLock && data.settings.onboardingDone) LockScreen(onUnlock)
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

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onUnlock() }
    // Fully opaque: nothing of the app may show through while locked.
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.fillMaxSize()
            .background(androidx.compose.material3.MaterialTheme.colorScheme.background),
    ) {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.fillMaxSize().padding(32.dp).testTag("lock_screen")
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(com.kasho.app.R.drawable.kasho_logo), contentDescription = null,
                modifier = androidx.compose.ui.Modifier.size(96.dp),
            )
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.size(20.dp))
            androidx.compose.material3.Text(
                androidx.compose.ui.res.stringResource(com.kasho.app.R.string.app_locked),
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
            )
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.size(24.dp))
            com.kasho.app.ui.glass.GlassButton(onClick = onUnlock, modifier = androidx.compose.ui.Modifier.testTag("unlock_button")) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Fingerprint, contentDescription = null)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.size(8.dp))
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.kasho.app.R.string.unlock))
            }
        }
    }
}
