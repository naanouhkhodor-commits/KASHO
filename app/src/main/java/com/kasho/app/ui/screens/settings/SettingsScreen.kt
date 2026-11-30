package com.kasho.app.ui.screens.settings

import androidx.compose.material.icons.filled.Alarm

import androidx.compose.material.icons.filled.Fingerprint

import androidx.compose.material.icons.filled.EventRepeat

import androidx.compose.material3.Icon

import androidx.compose.foundation.layout.size

import androidx.compose.material.icons.filled.Check

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.background

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.layout.heightIn

import com.kasho.app.ui.glass.*

import android.Manifest
import com.kasho.app.core.util.findActivity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.data.settings.ThemeMode
import com.kasho.app.notifications.Notifications
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.ListRow
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val s = d.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var languageDialog by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var currencyDialog by remember { mutableStateOf(false) }
    var resetDialog by remember { mutableStateOf(false) }
    var resetConfirm2 by remember { mutableStateOf(false) }
    var lockError by remember { mutableStateOf<String?>(null) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').ifEmpty { "" }
    val languages = appLanguages()
    val langLabel = languages.firstOrNull { it.first.isNotEmpty() && it.first.substringBefore('-') == currentLang }?.second
        ?: stringResource(R.string.lang_system)
    val selectedLangTag = languages.firstOrNull { it.first.isNotEmpty() && it.first.substringBefore('-') == currentLang }?.first ?: ""

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.settings), onBack = { nav.popBackStack() })
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(stringResource(R.string.general))
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(
                        stringResource(R.string.reduce_effects),
                        subtitle = stringResource(R.string.reduce_effects_hint),
                        icon = Icons.Filled.Speed,
                        trailing = {
                            GlassSwitch(
                                s.reduceEffects,
                                { v -> scope.launch { container.settings.setReduceEffects(v) } },
                                modifier = Modifier.testTag("smooth_switch"),
                            )
                        },
                    )
                    ListRow(stringResource(R.string.language), subtitle = langLabel, icon = Icons.Filled.Language, onClick = { languageDialog = true })
                    ListRow(
                        stringResource(R.string.appearance_custom),
                        subtitle = stringResource(R.string.appearance_custom_hint),
                        icon = Icons.Filled.Palette,
                        onClick = { nav.navigate(Routes.APPEARANCE) },
                        modifier = Modifier.testTag("settings_appearance"),
                    )
                    ListRow(
                        stringResource(R.string.appearance),
                        subtitle = stringResource(themeLabel(s.themeMode)),
                        icon = Icons.Filled.DarkMode,
                        onClick = { themeDialog = true },
                    )
                    ListRow(
                        stringResource(R.string.haptics),
                        subtitle = stringResource(R.string.haptics_hint),
                        icon = Icons.Filled.Vibration,
                        trailing = { GlassSwitch(s.haptics, { v -> scope.launch { container.settings.setHaptics(v) } }) },
                    )
                    ListRow(
                        stringResource(R.string.currencies),
                        subtitle = s.baseCurrency.name + (s.currencyPair.secondary?.let { " · $it" } ?: ""),
                        icon = Icons.Filled.Paid,
                        onClick = { nav.navigate(Routes.CURRENCIES) },
                        modifier = Modifier.testTag("settings_currencies"),
                    )
                    ListRow(
                        stringResource(R.string.lbp_thousands),
                        subtitle = stringResource(R.string.lbp_thousands_setting_hint),
                        icon = Icons.Filled.Paid,
                        trailing = { GlassSwitch(s.lbpThousands, { v -> scope.launch { container.settings.setLbpThousands(v) } }) },
                        modifier = Modifier.testTag("settings_lbp_thousands"),
                    )
                }
                SectionHeader(stringResource(R.string.money))
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(stringResource(R.string.categories), subtitle = stringResource(R.string.categories_hint), icon = Icons.Filled.Category, onClick = { nav.navigate(Routes.CATEGORIES) })
                    ListRow(
                        stringResource(R.string.recurring),
                        subtitle = stringResource(R.string.recurring_hint),
                        icon = Icons.Filled.EventRepeat,
                        onClick = { nav.navigate(Routes.RECURRING) },
                        modifier = Modifier.testTag("settings_recurring"),
                    )
                }
                SectionHeader(stringResource(R.string.data_and_privacy))
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(stringResource(R.string.backup_restore), subtitle = stringResource(R.string.backup_hint), icon = Icons.Filled.Backup, onClick = { nav.navigate(Routes.BACKUP) })
                    ListRow(
                        stringResource(R.string.hide_balances),
                        subtitle = stringResource(R.string.hide_balances_hint),
                        icon = Icons.Filled.VisibilityOff,
                        trailing = { GlassSwitch(s.hideBalances, { v -> scope.launch { container.settings.setHideBalances(v) } }) },
                    )
                    ListRow(
                        stringResource(R.string.screen_privacy),
                        subtitle = stringResource(R.string.screen_privacy_hint),
                        icon = Icons.Filled.Lock,
                        trailing = {
                            GlassSwitch(
                                s.screenPrivacy,
                                { v -> scope.launch { container.settings.setScreenPrivacy(v) } },
                                modifier = Modifier.testTag("screen_privacy_switch"),
                            )
                        },
                    )
                    ListRow(
                        stringResource(R.string.app_lock),
                        subtitle = lockError ?: stringResource(R.string.app_lock_hint),
                        icon = Icons.Filled.Fingerprint,
                        trailing = {
                            GlassSwitch(
                                s.appLock,
                                { v ->
                                    val auth = androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                        androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                    if (v && androidx.biometric.BiometricManager.from(context).canAuthenticate(auth) != androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
                                        lockError = context.getString(R.string.app_lock_unavailable)
                                    } else {
                                        lockError = null
                                        scope.launch { container.settings.setAppLock(v) }
                                    }
                                },
                                modifier = Modifier.testTag("app_lock_switch"),
                            )
                        },
                    )
                    ListRow(
                        stringResource(R.string.privacy_policy),
                        subtitle = stringResource(R.string.privacy_text),
                        icon = Icons.Filled.Shield,
                        onClick = { nav.navigate(Routes.PRIVACY) },
                        modifier = Modifier.testTag("settings_privacy"),
                    )
                    ListRow(
                        stringResource(R.string.delete_all_data),
                        subtitle = stringResource(R.string.delete_all_hint),
                        icon = Icons.Filled.DeleteForever,
                        iconTint = Kasho.colors.expense,
                        onClick = { resetDialog = true },
                    )
                }
                SectionHeader(stringResource(R.string.notifications))
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(
                        stringResource(R.string.debt_reminders),
                        subtitle = stringResource(R.string.debt_reminders_hint),
                        icon = Icons.Filled.NotificationsActive,
                        trailing = {
                            GlassSwitch(s.debtReminders, { v ->
                                scope.launch { container.settings.setDebtReminders(v) }
                                if (v && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            })
                        },
                    )
                    ListRow(
                        stringResource(R.string.daily_reminder),
                        subtitle = stringResource(R.string.daily_reminder_hint),
                        icon = Icons.Filled.Alarm,
                        trailing = {
                            GlassSwitch(s.dailyReminder, { v ->
                                scope.launch { container.settings.setDailyReminder(v) }
                                if (v && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }, modifier = Modifier.testTag("daily_reminder_switch"))
                        },
                    )
                }
                SectionHeader(stringResource(R.string.app))
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    if (com.kasho.app.BuildConfig.SELF_UPDATE) {
                        ListRow(
                            stringResource(R.string.updates),
                            subtitle = stringResource(R.string.current_version, container.updates.currentVersion),
                            icon = Icons.Filled.SystemUpdate,
                            onClick = { nav.navigate(Routes.UPDATES) },
                        )
                    } else {
                        // Google Play build: the store delivers updates.
                        ListRow(
                            stringResource(R.string.updates),
                            subtitle = stringResource(R.string.updates_via_play, container.updates.currentVersion),
                            icon = Icons.Filled.SystemUpdate,
                        )
                    }
                    ListRow(stringResource(R.string.about), subtitle = stringResource(R.string.slogan), icon = Icons.Filled.Info, onClick = { nav.navigate(Routes.ABOUT) })
                }
                androidx.compose.foundation.layout.Spacer(Modifier.padding(12.dp))
            }
        }
    }

    if (languageDialog) {
        ChoiceDialog(
            title = stringResource(R.string.language),
            options = languages,
            selected = selectedLangTag,
            onDismiss = { languageDialog = false },
        ) { tag ->
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
            )
        }
    }
    if (themeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.appearance),
            options = ThemeMode.entries.map { it.name to stringResource(themeLabel(it)) },
            selected = s.themeMode.name,
            onDismiss = { themeDialog = false },
        ) { v -> scope.launch { container.settings.setThemeMode(ThemeMode.valueOf(v)) } }
    }
    if (currencyDialog) {
        CurrencyPickerDialog(s.baseCurrency, { c -> scope.launch { container.settings.setBaseCurrency(c) } }) { currencyDialog = false }
    }
    if (resetDialog) {
        ConfirmDialog(
            stringResource(R.string.delete_all_data), stringResource(R.string.delete_all_text), stringResource(R.string.continue_label),
            onConfirm = { resetConfirm2 = true }, onDismiss = { resetDialog = false },
        )
    }
    if (resetConfirm2) {
        ConfirmDialog(
            stringResource(R.string.are_you_sure), stringResource(R.string.delete_all_final), stringResource(R.string.delete_everything),
            onConfirm = {
                scope.launch {
                    container.resetAll()
                    container.data.filterNotNull().first { !it.settings.onboardingDone }
                    context.findActivity()?.recreate()
                }
            },
            onDismiss = { resetConfirm2 = false },
        )
    }
}

private fun themeLabel(m: ThemeMode) = when (m) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

/** Every UI language, each shown in its own name. Hebrew is deliberately not offered. */
@Composable
fun appLanguages(): List<Pair<String, String>> = listOf(
    "" to stringResource(R.string.lang_system),
    "en" to stringResource(R.string.lang_english),
    "ar" to stringResource(R.string.lang_arabic),
    "fr" to stringResource(R.string.lang_french),
    "es" to stringResource(R.string.lang_spanish),
    "de" to stringResource(R.string.lang_german),
    "tr" to stringResource(R.string.lang_turkish),
    "fa" to stringResource(R.string.lang_persian),
    "ur" to stringResource(R.string.lang_urdu),
    "ru" to stringResource(R.string.lang_russian),
    "pt" to stringResource(R.string.lang_portuguese),
    "id" to stringResource(R.string.lang_indonesian),
    "hi" to stringResource(R.string.lang_hindi),
    "zh-CN" to stringResource(R.string.lang_chinese),
)

@Composable
fun ChoiceDialog(title: String, options: List<Pair<String, String>>, selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // Scrolls when the list is long (13 languages) so no option is cut off.
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { onSelect(value); onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        confirmButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
