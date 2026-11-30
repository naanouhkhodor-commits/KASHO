package com.kasho.app.ui.screens.onboarding

import androidx.compose.foundation.layout.heightIn
import com.kasho.app.ui.glass.*

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.FieldSurface
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.Labels
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.platform.testTag
import com.kasho.app.ui.navigation.appContainer
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onDone: () -> Unit, onRestore: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val defaultWalletName = stringResource(R.string.default_wallet_name)
    var currency by rememberSaveable { mutableStateOf(CurrencyCode.USD) }
    var walletName by rememberSaveable { mutableStateOf("") }
    var opening by rememberSaveable { mutableStateOf("") }
    var pickCurrency by remember { mutableStateOf(false) }
    var secondary by rememberSaveable { mutableStateOf<CurrencyCode?>(null) }
    var pickSecondary by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val lang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')

    KashoBackground {
        val motion = com.kasho.app.ui.motion.Motion.prefs
        AnimatedContent(step, transitionSpec = { fadeIn(com.kasho.app.ui.motion.Motion.tween(motion, 220)) togetherWith fadeOut(com.kasho.app.ui.motion.Motion.tween(motion, 160)) }, label = "onboarding") { s ->
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (s == 0) {
                    Spacer(Modifier.heightIn(min = 48.dp))
                    Image(painterResource(R.drawable.kasho_logo), contentDescription = null, modifier = Modifier.size(120.dp))
                    Text("KASHO", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.slogan), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.onboarding_intro),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    // Language choice: every supported language, not just English/Arabic.
                    val languages = com.kasho.app.ui.screens.settings.appLanguages()
                    val current = languages.firstOrNull { it.first.isNotEmpty() && it.first.substringBefore('-') == lang }
                    var langDialog by remember { mutableStateOf(false) }
                    GlassTextButton(onClick = { langDialog = true }, modifier = Modifier.testTag("onboarding_language")) {
                        Icon(androidx.compose.material.icons.Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("${stringResource(R.string.language)}: ${current?.second ?: stringResource(R.string.lang_system)}")
                    }
                    if (langDialog) {
                        com.kasho.app.ui.screens.settings.ChoiceDialog(
                            title = stringResource(R.string.language),
                            options = languages,
                            selected = current?.first ?: "",
                            onDismiss = { langDialog = false },
                        ) { tag ->
                            AppCompatDelegate.setApplicationLocales(
                                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    GlassButton(
                        onClick = { step = 1 },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) { Text(stringResource(R.string.get_started), style = MaterialTheme.typography.titleMedium) }
                    GlassTextButton(onClick = onRestore) { Text(stringResource(R.string.restore_from_backup)) }
                } else {
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.setup_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.base_currency), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.base_currency_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        FieldSurface(onClick = { pickCurrency = true }) {
                            Text("${currency.name} · ${stringResource(Labels.currencyName(currency))}", style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.secondary_currency_optional), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.secondary_currency_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        FieldSurface(onClick = { pickSecondary = true }) {
                            Text(
                                secondary?.takeIf { it != currency }?.let { "${it.name} · ${stringResource(Labels.currencyName(it))}" } ?: stringResource(R.string.no_secondary),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    // Spending manager: no wallet or balance to set up — one main wallet is created silently.
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTextButton(onClick = { step = 0 }, modifier = Modifier.heightIn(min = 50.dp)) { Text(stringResource(R.string.back)) }
                        GlassButton(
                            onClick = {
                                val minor = 0L
                                saving = true
                                scope.launch {
                                    runCatching {
                                        val id = container.wallets.save(
                                            WalletEntity(
                                                name = defaultWalletName,
                                                currency = currency,
                                                initialBalanceMinor = minor,
                                                iconKey = "cash",
                                                createdAt = 0,
                                            ),
                                        )
                                        container.settings.completeOnboarding(currency, id)
                                        container.settings.setSecondaryCurrency(secondary?.takeIf { it != currency })
                                    }.onSuccess { onDone() }
                                        .onFailure { error = Labels.error(context, it); saving = false }
                                }
                            },
                            enabled = !saving,
                            modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) { Text(stringResource(R.string.start), style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
    if (pickCurrency) CurrencyPickerDialog(currency, { currency = it }) { pickCurrency = false }
    if (pickSecondary) CurrencyPickerDialog(secondary ?: currency, { secondary = it.takeIf { c -> c != currency } }) { pickSecondary = false }
}
