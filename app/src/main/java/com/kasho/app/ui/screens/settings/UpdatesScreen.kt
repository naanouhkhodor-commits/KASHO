package com.kasho.app.ui.screens.settings

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.data.update.UpdateCheckResult
import com.kasho.app.data.update.UpdateInfo
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateUi
    data class Ready(val info: UpdateInfo, val file: File) : UpdateUi
    data class Error(val reason: Throwable?, val checkReason: UpdateCheckResult.Reason? = null) : UpdateUi
}

class UpdatesViewModel(private val container: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val ui = _ui.asStateFlow()

    init { check() }

    fun check() = viewModelScope.launch {
        _ui.value = UpdateUi.Checking
        _ui.value = when (val r = container.updates.check()) {
            is UpdateCheckResult.Available -> UpdateUi.Available(r.info)
            UpdateCheckResult.UpToDate -> UpdateUi.UpToDate
            is UpdateCheckResult.Failed -> UpdateUi.Error(null, r.reason)
        }
    }

    fun download(info: UpdateInfo) = viewModelScope.launch {
        _ui.value = UpdateUi.Downloading(info, 0f)
        runCatching { container.updates.download(info) { p -> _ui.value = UpdateUi.Downloading(info, p) } }
            .onSuccess { _ui.value = UpdateUi.Ready(info, it) }
            .onFailure { _ui.value = UpdateUi.Error(it) }
    }

    fun later(info: UpdateInfo) = viewModelScope.launch {
        container.settings.setSkippedVersion(info.version)
        _ui.value = UpdateUi.Idle
    }

    fun setAuto(v: Boolean) = viewModelScope.launch { container.settings.setAutoUpdateCheck(v) }
}

@Composable
fun UpdatesScreen(nav: NavHostController) {
    val container = appContainer()
    val vm = kashoViewModel { UpdatesViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val data by container.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val s = data?.settings ?: return

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.updates), onBack = { nav.popBackStack() })
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.current_version, container.updates.currentVersion), style = MaterialTheme.typography.titleMedium)
                    if (s.lastUpdateCheck > 0) {
                        Text(
                            stringResource(R.string.last_checked, Labels.date(context, Dates.toLocalDate(s.lastUpdateCheck))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.auto_check), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.auto_check_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(s.autoUpdateCheck, vm::setAuto)
                    }
                }

                when (val u = ui) {
                    UpdateUi.Idle -> Button(onClick = { vm.check() }, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.check_now)) }
                    UpdateUi.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.padding(end = 12.dp))
                        Text(stringResource(R.string.checking))
                    }
                    UpdateUi.UpToDate -> GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.up_to_date), style = MaterialTheme.typography.titleMedium, color = Kasho.colors.income)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { vm.check() }, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.check_again)) }
                    }
                    is UpdateUi.Available -> ReleaseCard(u.info) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { vm.download(u.info) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.update_now)) }
                            OutlinedButton(onClick = { vm.later(u.info) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.later)) }
                        }
                    }
                    is UpdateUi.Downloading -> ReleaseCard(u.info) {
                        Text(stringResource(R.string.downloading, (u.progress * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateUi.Ready -> ReleaseCard(u.info) {
                        Text(stringResource(R.string.verified_ready), style = MaterialTheme.typography.bodyMedium, color = Kasho.colors.income)
                        Spacer(Modifier.height(8.dp))
                        if (!container.updates.canInstall()) {
                            Text(stringResource(R.string.install_permission_needed), style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(container.updates.installPermissionIntent()) }
                            }, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.allow_install)) }
                        }
                        Button(onClick = {
                            try {
                                context.startActivity(container.updates.installIntent(u.file))
                            } catch (_: ActivityNotFoundException) {
                            }
                        }, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.install)) }
                        Text(stringResource(R.string.data_kept_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    is UpdateUi.Error -> GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            when {
                                u.reason != null -> Labels.error(context, u.reason)
                                u.checkReason == UpdateCheckResult.Reason.NOT_FOUND -> stringResource(R.string.no_releases_yet)
                                u.checkReason == UpdateCheckResult.Reason.INVALID -> stringResource(R.string.err_update_invalid)
                                else -> stringResource(R.string.err_network)
                            },
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { vm.check() }, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.try_again)) }
                    }
                }
                Text(stringResource(R.string.update_security_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ReleaseCard(info: UpdateInfo, actions: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.new_version_available), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.version_from_to, com.kasho.app.BuildConfig.VERSION_NAME.substringBefore("-"), info.version), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.whats_new), style = MaterialTheme.typography.titleSmall)
        Text(
            info.changelog.ifBlank { stringResource(R.string.no_changelog) },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
        )
        Spacer(Modifier.height(12.dp))
        actions()
    }
}

