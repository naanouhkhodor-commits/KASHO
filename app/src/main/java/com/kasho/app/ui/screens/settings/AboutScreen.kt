package com.kasho.app.ui.screens.settings

import com.kasho.app.ui.glass.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.kasho.app.BuildConfig
import com.kasho.app.R
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.ListRow
import com.kasho.app.ui.navigation.Routes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.ui.platform.testTag

/** First year of publication; extend to a range ("2026–2027") in later years. */
private const val COPYRIGHT_YEARS = "2026"

@Composable
fun AboutScreen(nav: NavHostController) {
    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.about), onBack = { nav.popBackStack() })
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(painterResource(R.drawable.kasho_logo), contentDescription = null, modifier = Modifier.size(96.dp))
                Text("KASHO", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.slogan), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyMedium)
                }
                // Ownership: developer, copyright and rights notice.
                GlassCard(Modifier.fillMaxWidth().testTag("about_rights")) {
                    Text(stringResource(R.string.developer), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.developer_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.rights_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.rights_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.copyright_line, COPYRIGHT_YEARS),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.testTag("about_copyright"),
                    )
                }
                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(
                        stringResource(R.string.privacy_policy),
                        subtitle = stringResource(R.string.privacy_text),
                        icon = Icons.Filled.Shield,
                        onClick = { nav.navigate(Routes.PRIVACY) },
                    )
                }
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.licenses_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (BuildConfig.SELF_UPDATE) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "github.com/${BuildConfig.UPDATE_REPO}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
