@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)

package com.kasho.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import com.kasho.app.ui.motion.Motion
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import com.kasho.app.ui.glass.GlassBackdrop
import com.kasho.app.ui.glass.GlassBottomSheet
import com.kasho.app.ui.glass.GlassCard
import com.kasho.app.ui.glass.GlassFab
import com.kasho.app.ui.glass.GlassNavItem
import com.kasho.app.ui.glass.GlassNavigationBar
import com.kasho.app.ui.glass.LocalHazeState
import com.kasho.app.ui.glass.LocalNavAnimatedScope
import com.kasho.app.ui.glass.LocalSharedScope
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kasho.app.R
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.screens.activity.ActivityScreen
import com.kasho.app.ui.screens.debts.DebtDetailScreen
import com.kasho.app.ui.screens.debts.DebtEditorScreen
import com.kasho.app.ui.screens.debts.DebtsScreen
import com.kasho.app.ui.screens.debts.PaymentPickerScreen
import com.kasho.app.ui.screens.entry.EntryEditorScreen
import com.kasho.app.ui.screens.entry.TransferEditorScreen
import com.kasho.app.ui.screens.home.HomeScreen
import com.kasho.app.ui.screens.onboarding.OnboardingScreen
import com.kasho.app.ui.screens.plan.PlanScreen
import com.kasho.app.ui.screens.reports.ReportsScreen
import com.kasho.app.ui.screens.settings.AboutScreen
import com.kasho.app.ui.screens.settings.BackupScreen
import com.kasho.app.ui.screens.settings.CategoriesScreen
import com.kasho.app.ui.screens.settings.RatesScreen
import com.kasho.app.ui.screens.settings.SettingsScreen
import com.kasho.app.ui.screens.settings.UpdatesScreen
import com.kasho.app.ui.screens.settings.WalletsScreen
import com.kasho.app.ui.theme.Kasho

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.tab_home, Icons.Filled.SpaceDashboard),
    Tab(Routes.ACTIVITY, R.string.tab_activity, Icons.AutoMirrored.Filled.ReceiptLong),
    Tab(Routes.DEBTS, R.string.tab_debts, Icons.Filled.Handshake),
    Tab(Routes.PLAN, R.string.tab_plan, Icons.Filled.Savings),
    Tab(Routes.REPORTS, R.string.tab_reports, Icons.Filled.Insights),
)

@Composable
fun KashoNavHost(startOnboarding: Boolean, pendingDestination: String?, onDestinationHandled: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route in Routes.tabs
    var quickAdd by rememberSaveable { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(pendingDestination, route) {
        if (pendingDestination != null && route != null && route != Routes.ONBOARDING) {
            when (pendingDestination) {
                "debts" -> nav.navigateTab(Routes.DEBTS)
                "updates" -> nav.navigate(Routes.UPDATES)
            }
            onDestinationHandled()
        }
    }

    val hazeState = remember { HazeState() }
    val motion = Motion.prefs
    val navItems = tabs.map { GlassNavItem(it.route, stringResource(it.label), it.icon) }
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedScope provides this,
            LocalHazeState provides hazeState,
            // Default text/icon color (Scaffold used to provide it via its Surface).
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            Box(Modifier.fillMaxSize()) {
                // One lit backdrop for the whole app; its light drifts when the screen changes.
                GlassBackdrop(lightKey = lightKeyFor(route), modifier = Modifier.haze(hazeState)) {
                NavHost(
                    navController = nav,
                    startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    // Short, calm transitions. Smooth Experience keeps only quick fades (no slide);
                    // with Android animations removed, screens switch instantly.
                    enterTransition = {
                        when {
                            !motion.animate -> EnterTransition.None
                            motion.smooth || targetState.destination.route in Routes.tabs -> fadeIn(Motion.tween(motion, 220))
                            else -> slideInHorizontally(Motion.tween(motion, 260)) { it / 6 } + fadeIn(Motion.tween(motion, 260))
                        }
                    },
                    exitTransition = { if (!motion.animate) ExitTransition.None else fadeOut(Motion.tween(motion, 180)) },
                    popEnterTransition = { if (!motion.animate) EnterTransition.None else fadeIn(Motion.tween(motion, 220)) },
                    popExitTransition = {
                        when {
                            !motion.animate -> ExitTransition.None
                            motion.smooth || initialState.destination.route in Routes.tabs -> fadeOut(Motion.tween(motion, 180))
                            else -> slideOutHorizontally(Motion.tween(motion, 220)) { it / 6 } + fadeOut(Motion.tween(motion, 220))
                        }
                    },
                ) {
                    glassComposable(Routes.ONBOARDING) {
                        OnboardingScreen(
                            onDone = {
                                nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                            },
                            onRestore = { nav.navigate(Routes.BACKUP) },
                        )
                    }
                    glassComposable(Routes.HOME) { HomeScreen(nav) }
                    glassComposable(Routes.ACTIVITY) { ActivityScreen(nav) }
                    glassComposable(Routes.DEBTS) { DebtsScreen(nav) }
                    glassComposable(Routes.PLAN) { PlanScreen(nav) }
                    glassComposable(Routes.REPORTS) { ReportsScreen(nav) }
                    glassComposable(
                        Routes.ENTRY,
                        arguments = listOf(
                            navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
                            navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        ),
                    ) { e ->
                        EntryEditorScreen(nav, e.arguments?.getString("type") ?: "EXPENSE", e.arguments?.getLong("id") ?: 0L)
                    }
                    glassComposable(Routes.TRANSFER, arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { e ->
                        TransferEditorScreen(nav, e.arguments?.getLong("id") ?: 0L)
                    }
                    glassComposable(
                        Routes.DEBT_EDIT,
                        arguments = listOf(
                            navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                            navArgument("direction") { type = NavType.StringType; defaultValue = "OWED_TO_ME" },
                        ),
                    ) { e ->
                        DebtEditorScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getString("direction") ?: "OWED_TO_ME")
                    }
                    glassComposable(
                        Routes.DEBT_DETAIL,
                        arguments = listOf(
                            navArgument("id") { type = NavType.LongType },
                            navArgument("pay") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) { e ->
                        DebtDetailScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getBoolean("pay") ?: false)
                    }
                    glassComposable(Routes.PAY_PICKER) { PaymentPickerScreen(nav) }
                    glassComposable(Routes.TODAY) { com.kasho.app.ui.screens.today.TodayScreen(nav) }
                    glassComposable(Routes.SETTINGS) { SettingsScreen(nav) }
                    glassComposable(Routes.WALLETS) { WalletsScreen(nav) }
                    glassComposable(Routes.CATEGORIES) { CategoriesScreen(nav) }
                    glassComposable(Routes.RATES) { RatesScreen(nav) }
                    glassComposable(Routes.CURRENCIES) { com.kasho.app.ui.screens.settings.CurrenciesScreen(nav) }
                    glassComposable(Routes.BACKUP) { BackupScreen(nav) }
                    glassComposable(Routes.UPDATES) { UpdatesScreen(nav) }
                    glassComposable(Routes.ABOUT) { AboutScreen(nav) }
                    glassComposable(Routes.PRIVACY) { com.kasho.app.ui.screens.settings.PrivacyPolicyScreen(nav) }
                }
                }
                AnimatedVisibility(
                    showBar,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(Motion.tween(motion, 260)) { it } + fadeIn(Motion.tween(motion, 200)),
                    exit = slideOutVertically(Motion.tween(motion, 220)) { it } + fadeOut(Motion.tween(motion, 160)),
                ) {
                    GlassNavigationBar(navItems, route, onSelect = { nav.navigateTab(it) })
                }
                AnimatedVisibility(
                    route == Routes.HOME || route == Routes.ACTIVITY,
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 104.dp),
                    enter = scaleIn(Motion.tween(motion, 200), initialScale = 0.85f) + fadeIn(Motion.tween(motion, 200)),
                    exit = scaleOut(Motion.tween(motion, 160), targetScale = 0.85f) + fadeOut(Motion.tween(motion, 160)),
                ) {
                    GlassFab(onClick = { quickAdd = true }, contentDescription = stringResource(R.string.quick_add)) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }

    if (quickAdd) {
        QuickAddSheet(
            onDismiss = { quickAdd = false },
            onPick = { dest ->
                quickAdd = false
                nav.navigate(dest)
            },
        )
    }
}

fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Each screen gets its own lighting so the backdrop's light drifts as you navigate. */
private fun lightKeyFor(route: String?): Int = when {
    route == null -> 0
    route == Routes.HOME -> 0
    route == Routes.ACTIVITY -> 1
    route == Routes.DEBTS || route.startsWith("debt") || route == Routes.PAY_PICKER -> 2
    route == Routes.PLAN -> 3
    route == Routes.REPORTS -> 4
    route.startsWith("settings") -> 1
    else -> 3
}

/** NavHost destination that exposes its AnimatedVisibilityScope for shared-element transitions. */
private fun NavGraphBuilder.glassComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route, arguments = arguments) { entry ->
        CompositionLocalProvider(LocalNavAnimatedScope provides this) { content(entry) }
    }
}

@Composable
private fun QuickAddSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val colors = Kasho.colors
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.quick_add), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
            QuickOption(Icons.Filled.Bolt, colors.expense, R.string.quick_expense, R.string.quick_expense_hint) { onPick(Routes.TODAY) }
            QuickOption(Icons.Filled.ArrowUpward, colors.expense, R.string.add_expense, R.string.add_expense_hint) { onPick(Routes.entry("EXPENSE")) }
            QuickOption(Icons.Filled.ArrowDownward, colors.income, R.string.add_income, R.string.add_income_hint) { onPick(Routes.entry("INCOME")) }
            QuickOption(Icons.Filled.Handshake, MaterialTheme.colorScheme.primary, R.string.add_debt, R.string.add_debt_hint) { onPick(Routes.debtEdit()) }
            QuickOption(Icons.Filled.PriceCheck, MaterialTheme.colorScheme.primary, R.string.record_payment, R.string.record_payment_hint) { onPick(Routes.PAY_PICKER) }
            QuickOption(Icons.Filled.SwapHoriz, colors.neutral, R.string.add_transfer, R.string.add_transfer_hint) { onPick(Routes.transfer()) }
        }
    }
}

@Composable
private fun QuickOption(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: Int, hint: Int, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = onClick, padding = 12.dp, corner = 22.dp, elevation = 2.dp) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
}
