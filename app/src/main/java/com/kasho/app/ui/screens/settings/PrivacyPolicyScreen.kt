package com.kasho.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.kasho.app.BuildConfig
import com.kasho.app.R
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.glass.GlassCard

/**
 * The privacy policy, in the app itself. It describes exactly what this build does:
 * the GitHub build mentions its optional update check, the Google Play build has no network access.
 * The same text is published as docs/PRIVACY_POLICY.md for the store listing.
 */
@Composable
fun PrivacyPolicyScreen(nav: NavHostController) {
    val direct = BuildConfig.SELF_UPDATE
    val sections = listOf(
        R.string.pp_store_title to R.string.pp_store,
        R.string.pp_collect_title to R.string.pp_collect,
        R.string.pp_network_title to if (direct) R.string.pp_network_direct else R.string.pp_network_play,
        R.string.pp_permissions_title to if (direct) R.string.pp_permissions_direct else R.string.pp_permissions_play,
        R.string.pp_backup_title to R.string.pp_backup,
        R.string.pp_control_title to R.string.pp_control,
        R.string.pp_children_title to R.string.pp_children,
        R.string.pp_changes_title to R.string.pp_changes,
    )
    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.privacy_policy), onBack = { nav.popBackStack() })
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .testTag("privacy_policy"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pp_intro), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.pp_updated), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                sections.forEach { (title, body) ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
