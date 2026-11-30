package com.kasho.app.ui.screens.settings

import android.content.Intent

import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.filled.CloudUpload
import com.kasho.app.ui.glass.*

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
            if (r.isSuccess) container.settings.setLastBackupAt(System.currentTimeMillis())
            report(r.isSuccess, context.getString(if (r.isSuccess) R.string.backup_done else R.string.err_backup_write))
        }
    }

    /** Share the backup file with any app: Google Drive, WhatsApp, e-mail, Files… */
    fun shareBackup(pw: CharArray?) = scope.launch {
        busy = true
        val file = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = container.backup.export(BuildConfig.VERSION_NAME, pw)
                com.kasho.app.data.export.ShareFiles.newFile(context, "KASHO-backup-${Dates.today()}.kasho").also { it.writeBytes(bytes) }
            }.getOrNull()
        }
        pw?.fill('\u0000')
        busy = false
        if (file == null) {
            report(false, context.getString(R.string.err_backup_write))
        } else {
            container.settings.setLastBackupAt(System.currentTimeMillis())
            runCatching { com.kasho.app.data.export.ShareFiles.share(context, file, "application/octet-stream", context.getString(R.string.share_backup)) }
            report(true, context.getString(R.string.backup_shared))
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

    // Automatic weekly backup: the user picks a folder once (phone, SD card, or a synced Drive folder).
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        scope.launch {
            container.settings.setAutoBackupUri(uri.toString())
            busy = true
            val ok = com.kasho.app.notifications.AutoBackup.writeNow(context, container, uri)
            busy = false
            report(ok, context.getString(if (ok) R.string.backup_done else R.string.err_backup_write))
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
                // Cloud: the Android file picker lists Google Drive, OneDrive, Dropbox… when their app is installed.
                GlassCard(Modifier.fillMaxWidth().testTag("cloud_hint"), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CloudUpload, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.cloud_backup_hint), style = MaterialTheme.typography.bodySmall)
                    }
                }
                val last = data?.settings?.lastBackupAt ?: 0L
                Text(
                    if (last > 0) stringResource(R.string.last_backup, Labels.date(context, Dates.toLocalDate(last))) else stringResource(R.string.no_backup_yet),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (last > 0) MaterialTheme.colorScheme.onSurfaceVariant else Kasho.colors.warning,
                    modifier = Modifier.testTag("last_backup"),
                )
                if (!fromOnboarding) {
                    ActionCard(Icons.Filled.Backup, stringResource(R.string.create_backup), stringResource(R.string.create_backup_hint)) {
                        GlassButton(onClick = { createDialog = true }, enabled = !busy, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.create_backup)) }
                    }
                }
                if (!fromOnboarding) {
                    val autoUri = data?.settings?.autoBackupUri
                    ActionCard(
                        Icons.Filled.Backup,
                        stringResource(R.string.auto_backup),
                        if (autoUri != null) stringResource(R.string.auto_backup_on, folderName(autoUri)) else stringResource(R.string.auto_backup_hint),
                    ) {
                        if (autoUri == null) {
                            GlassButton(onClick = { treeLauncher.launch(null) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.testTag("auto_backup_choose")) {
                                Text(stringResource(R.string.auto_backup_choose))
                            }
                        } else {
                            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassSecondaryButton(onClick = {
                                    scope.launch {
                                        busy = true
                                        val ok = com.kasho.app.notifications.AutoBackup.writeNow(context, container, Uri.parse(autoUri))
                                        busy = false
                                        report(ok, context.getString(if (ok) R.string.backup_done else R.string.err_backup_write))
                                    }
                                }, enabled = !busy, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.auto_backup_now)) }
                                GlassTextButton(onClick = {
                                    runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(autoUri), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                                    scope.launch { container.settings.setAutoBackupUri(null) }
                                }) { Text(stringResource(R.string.auto_backup_off)) }
                            }
                        }
                    }
                }
                ActionCard(Icons.Filled.Restore, stringResource(R.string.restore_backup), stringResource(R.string.restore_backup_hint)) {
                    GlassSecondaryButton(onClick = { openLauncher.launch(arrayOf("*/*")) }, enabled = !busy, shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.choose_file))
                    }
                }
                if (!fromOnboarding) {
                    ActionCard(Icons.Filled.FileDownload, stringResource(R.string.export_csv), stringResource(R.string.export_csv_hint)) {
                        GlassSecondaryButton(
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
        CreateBackupDialog(onDismiss = { createDialog = false }) { password, share ->
            if (share) {
                shareBackup(password)
            } else {
                pendingProtected = password != null
                pendingPassword = password
                createLauncher.launch("KASHO-backup-${Dates.today()}.kasho")
            }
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
private fun CreateBackupDialog(onDismiss: () -> Unit, onCreate: (CharArray?, Boolean) -> Unit) {
    var protect by remember { mutableStateOf(true) }
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val tooShort = stringResource(R.string.err_password_short)
    val mismatch = stringResource(R.string.err_password_mismatch)
    GlassDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null) },
        title = { Text(stringResource(R.string.create_backup)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.protect_with_password), modifier = Modifier.weight(1f))
                    GlassSwitch(protect, { protect = it; error = null })
                }
                if (protect) {
                    GlassTextField(
                        pw, { pw = it; error = null }, label = { Text(stringResource(R.string.password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    GlassTextField(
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
            // Two destinations: pick a place (Google Drive, OneDrive, phone…) or share to any app.
            fun go(share: Boolean) {
                when {
                    !protect -> { onCreate(null, share); onDismiss() }
                    pw.length < 6 -> error = tooShort
                    pw != pw2 -> error = mismatch
                    else -> { onCreate(pw.toCharArray(), share); onDismiss() }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                GlassTextButton(onClick = { go(false) }, modifier = Modifier.testTag("backup_save_to")) { Text(stringResource(R.string.save_to_drive_files)) }
                GlassTextButton(onClick = { go(true) }, modifier = Modifier.testTag("backup_share")) { Text(stringResource(R.string.share_backup)) }
            }
        },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var pw by remember { mutableStateOf("") }
    GlassDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null) },
        title = { Text(stringResource(R.string.backup_password_title)) },
        text = {
            GlassTextField(
                pw, { pw = it }, label = { Text(stringResource(R.string.password)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { GlassTextButton(onClick = { onConfirm(pw.toCharArray()) }, enabled = pw.isNotEmpty()) { Text(stringResource(R.string.ok)) } },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Readable folder name from a tree URI, e.g. "primary:Documents/KASHO" -> "Documents/KASHO". */
private fun folderName(uri: String): String = runCatching {
    android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifEmpty { "/" }
}.getOrDefault("…")
