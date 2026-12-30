package com.nahfeld.vault

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.automation.AutomationEditor
import com.nahfeld.automation.AutomationList
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.ndef.RawRecord
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.scan.TagInspector
import com.nahfeld.ui.ConfirmDialog
import com.nahfeld.ui.SectionCard
import com.nahfeld.write.WriteOperation

/** Saved tags and automations. An open automation or tag takes the whole tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(model: MainViewModel, vault: Vault, modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    // 0 is none.
    var openTag by rememberSaveable { mutableStateOf(0L) }
    val draft = model.automation
    when {
        draft != null -> AutomationEditor(model, vault, draft, modifier)
        openTag != 0L -> SavedTag(model, vault, openTag, onClose = { openTag = 0L }, modifier)
        else -> Column(modifier.fillMaxSize().imePadding()) {
            Text(
                stringResource(R.string.tab_vault),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            SecondaryTabRow(page) {
                listOf(R.string.vault_tags, R.string.vault_automations)
                    .forEachIndexed { index, title ->
                        Tab(page == index, { page = index }, text = { Text(stringResource(title)) })
                    }
            }
            when (page) {
                0 -> TagList(vault, onOpen = { openTag = it })
                else -> AutomationList(model, vault)
            }
        }
    }
}

@Composable
private fun TagList(vault: Vault, onOpen: (Long) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    // Null while loading.
    val tags by remember(query) { vault.tags(query) }.collectAsStateWithLifecycle(null)
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "search") {
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.vault_search)) },
                singleLine = true,
            )
        }
        if (tags?.isEmpty() == true) {
            item(key = "empty") {
                Text(stringResource(if (query.isBlank()) R.string.vault_empty else R.string.vault_no_match))
            }
        }
        items(tags.orEmpty(), key = { it.id }) { tag ->
            SectionCard(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).clickable { onOpen(tag.id) },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(tag.nickname, style = MaterialTheme.typography.titleMedium)
                    Text(remember(tag) { tag.toScannedTag().chip.label })
                    val date = DateUtils.formatDateTime(
                        context,
                        tag.savedAt,
                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
                    )
                    Text(
                        if (tag.folder.isEmpty()) date else "${tag.folder} · $date",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedTag(model: MainViewModel, vault: Vault, id: Long, onClose: () -> Unit, modifier: Modifier) {
    BackHandler(onBack = onClose)
    val tag = remember(id) { vault.tag(id) }.collectAsStateWithLifecycle(null).value ?: return
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val message = tag.ndefMessage?.takeIf { it.isNotEmpty() }
    // Empty for a damaged message, which can still be cloned as it is.
    val records = remember(tag) {
        runCatching { message?.let(NdefMessageCodec::decode) }.getOrNull().orEmpty()
            .filter { it.tnf != RawRecord.TNF_EMPTY }
    }
    var replacing by rememberSaveable { mutableStateOf(false) }

    TagInspector(remember(tag) { tag.toScannedTag() }, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tag.nickname, style = MaterialTheme.typography.headlineMedium)
            if (tag.folder.isNotEmpty()) Text(tag.folder, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                { message?.let { model.startSession(WriteOperation.Write(it)) } },
                Modifier.fillMaxWidth(),
                enabled = message != null && model.nfcStatus != NfcStatus.ABSENT,
            ) {
                Text(stringResource(R.string.clone))
            }
            Text(
                stringResource(if (message == null) R.string.clone_nothing else R.string.clone_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (records.isNotEmpty()) {
                FilledTonalButton(
                    { if (model.drafts.isEmpty()) model.editRecords(records) else replacing = true },
                    Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.edit_records))
                }
            }
            FilledTonalButton({ editing = true }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.edit_name))
            }
            OutlinedButton({ deleting = true }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (replacing) {
        ConfirmDialog(
            stringResource(R.string.replace_title),
            stringResource(R.string.replace_text),
            stringResource(R.string.replace),
            onConfirm = { model.editRecords(records) },
            onDismiss = { replacing = false },
        )
    }
    if (editing) {
        TagNameDialog(
            tag.nickname,
            tag.folder,
            onSave = { nickname, folder ->
                editing = false
                vault.save(tag.copy(nickname = nickname, folder = folder))
            },
            onDismiss = { editing = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_title, tag.nickname),
            stringResource(R.string.delete_tag_text),
            stringResource(R.string.delete),
            onConfirm = {
                vault.delete(tag)
                onClose()
            },
            onDismiss = { deleting = false },
        )
    }
}
