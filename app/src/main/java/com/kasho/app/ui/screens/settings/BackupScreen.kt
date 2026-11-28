package com.kasho.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.BuildConfig
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.data.backup.BackupPayload
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.screens.reports.exportAllCsv
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fromOnboarding = remember { nav.previousBackStackEntry?.destination?.route == Routes.ONBOARDING }

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var createDialog by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingProtected by rememberSaveable { mutableStateOf(false) }
    var restoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var askPassword by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<BackupPayload?>(null) }

    fun report(ok: Boolean, text: String) { isError = !ok; message = text }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = pendingPassword
        pendingPassword = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (pendingProtected && pw == null) {
            report(false, context.getString(R.string.err_backup_retry)); return@rememberLauncherForActivityResult
        }
        scope.launch {
            busy = true
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = container.backup.export(BuildConfig.VERSION_NAME, pw)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("stream")
                }
            }
            pw?.fill('\u0000')
            busy = false
            report(r.isSuccess, context.getString(if (r.isSuccess) R.string.backup_done else R.string.err_backup_write))
        }
    }

    fun parse(password: CharArray?) {
        val bytes = restoreBytes ?: return
        scope.launch {
            busy = true
            val r = withContext(Dispatchers.Default) { runCatching { container.backup.parse(bytes, password) } }
            password?.fill('\u0000')
            busy = false
            r.onSuccess { preview = it; askPassword = false }
                .onFailure { report(false, Labels.error(context, it)) }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes == null || bytes.isEmpty()) { report(false, context.getString(R.string.err_invalid_backup)); return@launch }
            if (bytes.size > 100 * 1024 * 1024) { report(false, context.getString(R.string.err_invalid_backup)); return@launch }
            restoreBytes = bytes
            if (container.backup.needsPassword(bytes)) askPassword = true else parse(null)
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val d = data
        if (uri != null && d != null) scope.launch { exportAllCsv(context, container, d, uri) }
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.backup_restore), onBack = { nav.popBackStack() })
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.backup_explain), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!fromOnboarding) {
                    ActionCard(Icons.Filled.Backup, stringResource(R.string.create_backup), stringResource(R.string.create_backup_hint)) {
                        Button(onClick = { createDialog = true }, enabled = !busy, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.create_backup)) }
                    }
                }
                ActionCard(Icons.Filled.Restore, stringResource(R.string.restore_backup), stringResource(R.string.restore_backup_hint)) {
                    OutlinedButton(onClick = { openLauncher.launch(arrayOf("*/*")) }, enabled = !busy, shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.choose_file))
                    }
                }
                if (!fromOnboarding) {
                    ActionCard(Icons.Filled.FileDownload, stringResource(R.string.export_csv), stringResource(R.string.export_csv_hint)) {
                        OutlinedButton(
                            onClick = { csvLauncher.launch("KASHO-all-${Dates.today()}.csv") },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(stringResource(R.string.export_csv)) }
                    }
                }
                if (busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                message?.let {
                    Text(it, color = if (isError) MaterialTheme.colorScheme.error else Kasho.colors.income, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (createDialog) {
        CreateBackupDialog(onDismiss = { createDialog = false }) { password ->
            pendingProtected = password != null
            pendingPassword = password
            createLauncher.launch("KASHO-backup-${Dates.today()}.kasho")
        }
    }
    if (askPassword) {
        PasswordDialog(onDismiss = { askPassword = false; restoreBytes = null }) { pw -> parse(pw) }
    }
    preview?.let { p ->
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            text = stringResource(
                R.string.restore_confirm_text,
                Labels.date(context, Dates.toLocalDate(p.createdAt)),
                p.transactions.size, p.debts.size, p.wallets.size,
            ),
            confirmLabel = stringResource(R.string.restore),
            onConfirm = {
                scope.launch {
                    busy = true
                    val r = runCatching { container.backup.restore(p) }
                    busy = false
                    restoreBytes = null
                    if (r.isSuccess) {
                        report(true, context.getString(R.string.restore_done))
                        if (fromOnboarding) {
                            nav.navigate(Routes.HOME) { popUpTo(nav.graph.id) { inclusive = true } }
                        }
                    } else {
                        report(false, Labels.error(context, r.exceptionOrNull()!!))
                    }
                }
            },
            onDismiss = { preview = null },
        )
    }
}

@Composable
private fun ActionCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, hint: String, action: @Composable () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.padding(6.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        action()
    }
}

@Composable
private fun CreateBackupDialog(onDismiss: () -> Unit, onCreate: (CharArray?) -> Unit) {
    var protect by remember { mutableStateOf(true) }
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val tooShort = stringResource(R.string.err_password_short)
    val mismatch = stringResource(R.string.err_password_mismatch)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null) },
        title = { Text(stringResource(R.string.create_backup)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.protect_with_password), modifier = Modifier.weight(1f))
                    Switch(protect, { protect = it; error = null })
                }
                if (protect) {
                    OutlinedTextField(
                        pw, { pw = it; error = null }, label = { Text(stringResource(R.string.password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        pw2, { pw2 = it; error = null }, label = { Text(stringResource(R.string.confirm_password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = error != null, supportingText = error?.let { { Text(it) } },
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.password_warning), style = MaterialTheme.typography.bodySmall, color = Kasho.colors.warning)
                } else {
                    Text(stringResource(R.string.unprotected_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !protect -> { onCreate(null); onDismiss() }
                    pw.length < 6 -> error = tooShort
                    pw != pw2 -> error = mismatch
                    else -> { onCreate(pw.toCharArray()); onDismiss() }
                }
            }) { Text(stringResource(R.string.continue_label)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null) },
        title = { Text(stringResource(R.string.backup_password_title)) },
        text = {
            OutlinedTextField(
                pw, { pw = it }, label = { Text(stringResource(R.string.password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(pw.toCharArray()) }, enabled = pw.isNotEmpty()) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
