package com.nahfeld.vault

import android.content.ActivityNotFoundException
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.R
import kotlinx.coroutines.launch

private sealed interface BackupDialog {
    data object NewPassphrase : BackupDialog

    class Choose(val files: List<BackupFile>) : BackupDialog

    /** The folder that was picked already has a backup. */
    class Found(val file: BackupFile) : BackupDialog

    /** @property retry the last passphrase was wrong */
    class Passphrase(val file: BackupFile, val retry: Boolean) : BackupDialog

    class Message(val text: String) : BackupDialog
}

/** A page of the settings. */
@Composable
fun BackupPage(vault: Vault, onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    val state by vault.backups.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<BackupDialog?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun work(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }

    fun restore(file: BackupFile, passphrase: String?) {
        dialog = null
        work {
            dialog = when (val result = vault.restore(file, passphrase)) {
                is RestoreResult.Restored -> BackupDialog.Message(
                    context.getString(R.string.restore_done, result.tags, result.automations),
                )
                RestoreResult.NeedsPassphrase -> BackupDialog.Passphrase(file, retry = passphrase != null)
                RestoreResult.Unusable -> BackupDialog.Message(context.getString(R.string.restore_unusable))
                RestoreResult.Unreadable -> BackupDialog.Message(context.getString(R.string.restore_unreadable))
            }
        }
    }

    val picker = rememberLauncherForActivityResult(OpenDocumentTree()) { tree ->
        if (tree != null) {
            work { vault.backups.chooseFolder(tree)?.let { dialog = BackupDialog.Found(it) } }
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            Text(stringResource(R.string.backup_and_restore), style = MaterialTheme.typography.headlineMedium)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.backup_folder), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.folder == null) stringResource(R.string.backup_folder_none)
                    else state.folderName ?: stringResource(R.string.backup_folder_unnamed),
                )
                when (state.problem) {
                    BackupProblem.FOLDER -> Problem(R.string.backup_folder_problem)
                    BackupProblem.PASSPHRASE -> Problem(R.string.backup_passphrase_problem)
                    null -> state.lastBackup?.let {
                        Text(
                            stringResource(
                                R.string.backup_last,
                                DateUtils.formatDateTime(
                                    context,
                                    it,
                                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
                                ),
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(
                    {
                        try {
                            picker.launch(state.folder)
                        } catch (_: ActivityNotFoundException) {
                            dialog = BackupDialog.Message(context.getString(R.string.backup_no_picker))
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.backup_choose_folder))
                }
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(state.automatic, role = Role.Switch, onValueChange = vault.backups::setAutomatic)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_automatic))
                        Text(
                            stringResource(R.string.backup_automatic_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(state.automatic, onCheckedChange = null)
                }
                Button(
                    {
                        work {
                            if (vault.backups.backUpNow()) {
                                dialog = BackupDialog.Message(context.getString(R.string.backup_done))
                            }
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !busy && state.folder != null,
                ) {
                    Text(stringResource(R.string.backup_now))
                }
                FilledTonalButton(
                    { work { vault.backups.files()?.let { dialog = BackupDialog.Choose(it) } } },
                    Modifier.fillMaxWidth(),
                    enabled = !busy && state.folder != null,
                ) {
                    Text(stringResource(R.string.restore))
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.passphrase), style = MaterialTheme.typography.titleMedium)
                if (state.encrypted) {
                    Text(stringResource(R.string.passphrase_on))
                } else {
                    Problem(R.string.passphrase_off)
                }
                FilledTonalButton(
                    { dialog = BackupDialog.NewPassphrase },
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                ) {
                    Text(stringResource(if (state.encrypted) R.string.passphrase_change else R.string.passphrase_set))
                }
                if (state.encrypted) {
                    TextButton(
                        { work { vault.backups.setPassphrase(null) } },
                        Modifier.fillMaxWidth(),
                        enabled = !busy,
                    ) {
                        Text(stringResource(R.string.passphrase_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    when (val open = dialog) {
        null -> Unit
        BackupDialog.NewPassphrase -> NewPassphraseDialog(
            onSet = {
                dialog = null
                work { vault.backups.setPassphrase(it) }
            },
            onDismiss = { dialog = null },
        )
        is BackupDialog.Choose -> ChooseDialog(open.files, { restore(it, null) }, { dialog = null })
        is BackupDialog.Found -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.restore_found_title)) },
            text = { Text(stringResource(R.string.restore_found, open.file.name)) },
            confirmButton = {
                TextButton({ restore(open.file, null) }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.not_now)) } },
        )
        is BackupDialog.Passphrase -> PassphraseDialog(
            open.retry,
            { restore(open.file, it) },
            { dialog = null },
        )
        is BackupDialog.Message -> AlertDialog(
            onDismissRequest = { dialog = null },
            text = { Text(open.text) },
            confirmButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.done)) } },
        )
    }
}

@Composable
private fun Problem(text: Int) = Text(stringResource(text), color = MaterialTheme.colorScheme.error)

@Composable
private fun ChooseDialog(files: List<BackupFile>, onChoose: (BackupFile) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (files.isEmpty()) R.string.restore_none else R.string.restore_hint))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(files) { file ->
                        Column(Modifier.fillMaxWidth().clickable { onChoose(file) }.padding(vertical = 8.dp)) {
                            Text(file.name)
                            if (file.modified > 0) {
                                Text(
                                    DateUtils.formatDateTime(
                                        context,
                                        file.modified,
                                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NewPassphraseDialog(onSet: (String) -> Unit, onDismiss: () -> Unit) {
    // Not saveable: a passphrase does not belong in the saved state.
    var passphrase by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.passphrase_set)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.passphrase_hint))
                PassphraseField(R.string.passphrase, passphrase) { passphrase = it }
                PassphraseField(
                    R.string.passphrase_repeat,
                    repeated,
                    isError = repeated.isNotEmpty() && repeated != passphrase,
                ) { repeated = it }
            }
        },
        confirmButton = {
            TextButton(
                { onSet(passphrase) },
                enabled = passphrase.length >= MIN_PASSPHRASE && passphrase == repeated,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PassphraseDialog(retry: Boolean, onEnter: (String) -> Unit, onDismiss: () -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.passphrase)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (retry) R.string.passphrase_wrong else R.string.passphrase_needed))
                PassphraseField(R.string.passphrase, passphrase, isError = retry) { passphrase = it }
            }
        },
        confirmButton = {
            TextButton({ onEnter(passphrase) }, enabled = passphrase.isNotEmpty()) {
                Text(stringResource(R.string.restore))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PassphraseField(label: Int, value: String, isError: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}

private const val MIN_PASSPHRASE = 8
