package com.kasho.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kasho.app.core.money.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kasho_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val onboardingDone: Boolean = false,
    val baseCurrency: CurrencyCode = CurrencyCode.USD,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hideBalances: Boolean = false,
    val debtReminders: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheck: Long = 0,
    /** When the user last made a backup (saved or shared); 0 = never. */
    val lastBackupAt: Long = 0,
    val skippedVersion: String? = null,
    val defaultWalletId: Long? = null,
    val haptics: Boolean = true,
    val reduceEffects: Boolean = false,
    /** Blocks screenshots / screen recording and hides KASHO's content in Recent apps (FLAG_SECURE). */
    val screenPrivacy: Boolean = false,
    /** Advanced appearance customisation (sizes, colours, themes). Display only. */
    val appearance: com.kasho.app.ui.appearance.AppearanceConfig = com.kasho.app.ui.appearance.AppearanceConfig(),
    /** Optional second display currency (dual currency). Null = single currency. */
    val secondaryCurrency: CurrencyCode? = null,
    /** Decimal places used to DISPLAY secondary amounts; null = the currency's own precision. */
    val secondaryDecimals: Int? = null,
    /** LBP amounts are typed in thousands ("100" = 100,000 LBP). On by default. */
    val lbpThousands: Boolean = true,
    /** Ask for fingerprint / face / screen lock when opening KASHO. */
    val appLock: Boolean = false,
    /** Evening reminder to log the day's expenses (only if nothing was logged). */
    val dailyReminder: Boolean = false,
    /** Folder (SAF tree URI) for the automatic weekly backup; null = off. */
    val autoBackupUri: String? = null,
) {
    val currencyPair: com.kasho.app.domain.CurrencyPair
        get() = com.kasho.app.domain.CurrencyPair(baseCurrency, secondaryCurrency?.takeIf { it != baseCurrency })
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val base = stringPreferencesKey("base_currency")
        val theme = stringPreferencesKey("theme_mode")
        val hide = booleanPreferencesKey("hide_balances")
        val reminders = booleanPreferencesKey("debt_reminders")
        val autoUpdate = booleanPreferencesKey("auto_update_check")
        val lastCheck = longPreferencesKey("last_update_check")
        val lastBackup = longPreferencesKey("last_backup_at")
        val skipped = stringPreferencesKey("skipped_version")
        val defaultWallet = longPreferencesKey("default_wallet")
        val haptics = booleanPreferencesKey("haptics")
        val reduceEffects = booleanPreferencesKey("reduce_effects")
        val screenPrivacy = booleanPreferencesKey("screen_privacy")
        val appearance = stringPreferencesKey("appearance_json")
        val secondary = stringPreferencesKey("secondary_currency")
        val secondaryDecimals = intPreferencesKey("secondary_decimals")
        val lbpThousands = booleanPreferencesKey("lbp_thousands")
        val appLock = booleanPreferencesKey("app_lock")
        val dailyReminder = booleanPreferencesKey("daily_reminder")
        val autoBackupUri = stringPreferencesKey("auto_backup_uri")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            onboardingDone = p[Keys.onboarding] ?: false,
            baseCurrency = CurrencyCode.fromCode(p[Keys.base]) ?: CurrencyCode.USD,
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            hideBalances = p[Keys.hide] ?: false,
            debtReminders = p[Keys.reminders] ?: true,
            autoUpdateCheck = p[Keys.autoUpdate] ?: true,
            lastUpdateCheck = p[Keys.lastCheck] ?: 0,
            lastBackupAt = p[Keys.lastBackup] ?: 0,
            skippedVersion = p[Keys.skipped],
            defaultWalletId = p[Keys.defaultWallet],
            haptics = p[Keys.haptics] ?: true,
            reduceEffects = p[Keys.reduceEffects] ?: false,
            screenPrivacy = p[Keys.screenPrivacy] ?: false,
            appearance = com.kasho.app.ui.appearance.AppearanceConfig.decode(p[Keys.appearance]),
            secondaryCurrency = CurrencyCode.fromCode(p[Keys.secondary]),
            secondaryDecimals = p[Keys.secondaryDecimals]?.takeIf { it in 0..3 },
            lbpThousands = p[Keys.lbpThousands] ?: true,
            appLock = p[Keys.appLock] ?: false,
            dailyReminder = p[Keys.dailyReminder] ?: false,
            autoBackupUri = p[Keys.autoBackupUri],
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun completeOnboarding(base: CurrencyCode, defaultWalletId: Long) = context.dataStore.edit {
        it[Keys.base] = base.name
        it[Keys.defaultWallet] = defaultWalletId
        it[Keys.onboarding] = true
    }

    suspend fun setBaseCurrency(c: CurrencyCode) = context.dataStore.edit { it[Keys.base] = c.name }
    suspend fun setThemeMode(m: ThemeMode) = context.dataStore.edit { it[Keys.theme] = m.name }
    suspend fun setHideBalances(v: Boolean) = context.dataStore.edit { it[Keys.hide] = v }
    suspend fun setLbpThousands(v: Boolean) = context.dataStore.edit { it[Keys.lbpThousands] = v }
    suspend fun setAppLock(v: Boolean) = context.dataStore.edit { it[Keys.appLock] = v }
    suspend fun setDailyReminder(v: Boolean) = context.dataStore.edit { it[Keys.dailyReminder] = v }
    suspend fun setAutoBackupUri(v: String?) = context.dataStore.edit {
        if (v == null) it.remove(Keys.autoBackupUri) else it[Keys.autoBackupUri] = v
    }
    suspend fun setDebtReminders(v: Boolean) = context.dataStore.edit { it[Keys.reminders] = v }
    suspend fun setAutoUpdateCheck(v: Boolean) = context.dataStore.edit { it[Keys.autoUpdate] = v }
    suspend fun setLastUpdateCheck(v: Long) = context.dataStore.edit { it[Keys.lastCheck] = v }
    suspend fun setLastBackupAt(v: Long) = context.dataStore.edit { it[Keys.lastBackup] = v }
    suspend fun setSecondaryCurrency(c: CurrencyCode?) = context.dataStore.edit {
        if (c == null) it.remove(Keys.secondary) else it[Keys.secondary] = c.name
    }
    suspend fun setSecondaryDecimals(d: Int?) = context.dataStore.edit {
        if (d == null) it.remove(Keys.secondaryDecimals) else it[Keys.secondaryDecimals] = d
    }
    suspend fun setReduceEffects(v: Boolean) = context.dataStore.edit { it[Keys.reduceEffects] = v }
    suspend fun setScreenPrivacy(v: Boolean) = context.dataStore.edit { it[Keys.screenPrivacy] = v }
    suspend fun setAppearance(v: com.kasho.app.ui.appearance.AppearanceConfig) = context.dataStore.edit {
        it[Keys.appearance] = com.kasho.app.ui.appearance.AppearanceConfig.encode(v.sanitized())
    }
    suspend fun setHaptics(v: Boolean) = context.dataStore.edit { it[Keys.haptics] = v }
    suspend fun setDefaultWallet(id: Long) = context.dataStore.edit { it[Keys.defaultWallet] = id }
    suspend fun resetAll() = context.dataStore.edit { it.clear() }

    suspend fun setSkippedVersion(v: String?) = context.dataStore.edit {
        if (v == null) it.remove(Keys.skipped) else it[Keys.skipped] = v
    }
}
