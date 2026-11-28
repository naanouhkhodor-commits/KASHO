@file:OptIn(ExperimentalMaterial3Api::class)

package com.kasho.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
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
    val haptics = com.kasho.app.ui.components.LocalHaptics.current

    androidx.compose.runtime.LaunchedEffect(pendingDestination, route) {
        if (pendingDestination != null && route != null && route != Routes.ONBOARDING) {
            when (pendingDestination) {
                "debts" -> nav.navigateTab(Routes.DEBTS)
                "updates" -> nav.navigate(Routes.UPDATES)
            }
            onDestinationHandled()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(showBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.navigateTab(tab.route) },
                            modifier = Modifier.testTag("tab_${tab.route}"),
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label), maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (route == Routes.HOME || route == Routes.ACTIVITY) {
                FloatingActionButton(
                    onClick = { haptics.tap(); quickAdd = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.quick_add))
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
            modifier = Modifier.padding(bottom = if (showBar) padding.calculateBottomPadding() else 0.dp),
            enterTransition = { if (targetState.destination.route in Routes.tabs) fadeIn(tween(220)) else slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(260)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { if (initialState.destination.route in Routes.tabs) fadeOut(tween(180)) else slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(220)) },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onDone = {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    },
                    onRestore = { nav.navigate(Routes.BACKUP) },
                )
            }
            composable(Routes.HOME) { HomeScreen(nav) }
            composable(Routes.ACTIVITY) { ActivityScreen(nav) }
            composable(Routes.DEBTS) { DebtsScreen(nav) }
            composable(Routes.PLAN) { PlanScreen(nav) }
            composable(Routes.REPORTS) { ReportsScreen(nav) }
            composable(
                Routes.ENTRY,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { e ->
                EntryEditorScreen(nav, e.arguments?.getString("type") ?: "EXPENSE", e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.TRANSFER, arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { e ->
                TransferEditorScreen(nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(
                Routes.DEBT_EDIT,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("direction") { type = NavType.StringType; defaultValue = "OWED_TO_ME" },
                ),
            ) { e ->
                DebtEditorScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getString("direction") ?: "OWED_TO_ME")
            }
            composable(
                Routes.DEBT_DETAIL,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("pay") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { e ->
                DebtDetailScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getBoolean("pay") ?: false)
            }
            composable(Routes.PAY_PICKER) { PaymentPickerScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.WALLETS) { WalletsScreen(nav) }
            composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
            composable(Routes.RATES) { RatesScreen(nav) }
            composable(Routes.BACKUP) { BackupScreen(nav) }
            composable(Routes.UPDATES) { UpdatesScreen(nav) }
            composable(Routes.ABOUT) { AboutScreen(nav) }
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

@Composable
private fun QuickAddSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = Kasho.colors
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.quick_add), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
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
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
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
