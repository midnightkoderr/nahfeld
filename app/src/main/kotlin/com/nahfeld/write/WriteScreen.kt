package com.nahfeld.write

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.ui.AppDialog
import com.nahfeld.ui.SectionCard

private enum class RecordKind(@StringRes val label: Int, val create: () -> RecordDraft) {
    LINK(R.string.record_uri, { RecordDraft.Link() }),
    TEXT(R.string.record_text, { RecordDraft.PlainText() }),
    WIFI(R.string.record_wifi, { RecordDraft.Wifi() }),
    CONTACT(R.string.record_contact, { RecordDraft.Contact() }),
    APP(R.string.record_app, { RecordDraft.App() }),
    PHONE(R.string.record_phone, { RecordDraft.Phone() }),
    SMS(R.string.record_sms, { RecordDraft.Sms() }),
    EMAIL(R.string.record_email, { RecordDraft.Email() }),
    LOCATION(R.string.record_location, { RecordDraft.Location() }),
    AUTOMATION(R.string.record_automation, { RecordDraft.Automation() }),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriteScreen(model: MainViewModel, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.tab_write), style = MaterialTheme.typography.headlineMedium)
        if (model.nfcStatus == NfcStatus.ABSENT) Text(stringResource(R.string.nfc_absent))
        if (model.drafts.isEmpty()) Text(stringResource(R.string.write_empty))
        model.drafts.forEachIndexed { index, entry ->
            key(entry.id) {
                DraftCard(
                    entry.draft,
                    onChange = { model.drafts[index] = entry.copy(draft = it) },
                    onMoveUp = if (index == 0) null else {
                        { model.drafts.add(index - 1, model.drafts.removeAt(index)) }
                    },
                    onRemove = { model.drafts.removeAt(index) },
                )
            }
        }

        Text(stringResource(R.string.add_record), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordKind.entries.forEach { kind ->
                AssistChip(onClick = { model.addDraft(kind.create()) }, label = { Text(stringResource(kind.label)) })
            }
        }

        val message = messageOf(model.drafts)
        if (message != null) {
            Text(stringResource(R.string.write_size, message.size))
        } else if (model.drafts.isNotEmpty()) {
            Text(stringResource(R.string.write_incomplete), color = MaterialTheme.colorScheme.error)
        }
        Button(
            { message?.let { model.startSession(WriteOperation.Write(it)) } },
            Modifier.fillMaxWidth(),
            enabled = message != null && model.nfcStatus != NfcStatus.ABSENT,
        ) {
            Text(stringResource(R.string.write_to_tag))
        }

        ToolsCard(model)
    }
}

@Composable
private fun ToolsCard(model: MainViewModel) {
    // 0 is closed, 1 the warning, 2 the last confirmation.
    var lockStep by rememberSaveable { mutableIntStateOf(0) }
    val enabled = model.nfcStatus != NfcStatus.ABSENT
    // 0 is closed, 1 sets a password, 2 removes one.
    var passwordStep by rememberSaveable { mutableIntStateOf(0) }
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.tools), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.erase_hint))
            FilledTonalButton(
                { model.startSession(WriteOperation.Erase) },
                Modifier.fillMaxWidth(),
                enabled = enabled,
            ) {
                Text(stringResource(R.string.erase))
            }
            Text(stringResource(R.string.protect_hint))
            FilledTonalButton({ passwordStep = 1 }, Modifier.fillMaxWidth(), enabled = enabled) {
                Text(stringResource(R.string.protect))
            }
            FilledTonalButton({ passwordStep = 2 }, Modifier.fillMaxWidth(), enabled = enabled) {
                Text(stringResource(R.string.unprotect))
            }
            Text(stringResource(R.string.lock_hint))
            OutlinedButton({ lockStep = 1 }, Modifier.fillMaxWidth(), enabled = enabled) {
                Text(stringResource(R.string.lock), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (passwordStep != 0) {
        val isNew = passwordStep == 1
        PasswordDialog(
            isNew,
            onConfirm = {
                passwordStep = 0
                model.startSession(if (isNew) WriteOperation.Protect(it) else WriteOperation.Unprotect(it))
            },
            onDismiss = { passwordStep = 0 },
        )
    }
    if (lockStep == 0) return
    val first = lockStep == 1
    AppDialog(
        onDismissRequest = { lockStep = 0 },
        title = { Text(stringResource(if (first) R.string.lock_warning_title else R.string.lock_confirm_title)) },
        text = { Text(stringResource(if (first) R.string.lock_warning else R.string.lock_confirm)) },
        confirmButton = {
            TextButton(
                {
                    if (first) {
                        lockStep = 2
                    } else {
                        lockStep = 0
                        model.startSession(WriteOperation.Lock)
                    }
                },
            ) {
                Text(
                    stringResource(if (first) R.string.next else R.string.lock_confirm_button),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = { TextButton({ lockStep = 0 }) { Text(stringResource(R.string.cancel)) } },
    )
}
