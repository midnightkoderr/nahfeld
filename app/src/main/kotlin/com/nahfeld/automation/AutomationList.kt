package com.nahfeld.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.ui.ConfirmDialog
import com.nahfeld.vault.AutomationEntity
import com.nahfeld.vault.Vault
import com.nahfeld.write.WriteOperation

@Composable
fun AutomationList(model: MainViewModel, vault: Vault) {
    // Null while loading.
    val automations by vault.automations.collectAsStateWithLifecycle(null)
    var deleting by remember { mutableStateOf<AutomationEntity?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "new") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.automation_hint))
                Button({ model.automation = AutomationDraft() }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.automation_new))
                }
            }
        }
        items(automations.orEmpty(), key = { it.id }) { automation ->
            AutomationCard(
                automation,
                canWrite = model.nfcStatus != NfcStatus.ABSENT,
                onWrite = { model.startSession(WriteOperation.Write(AutomationTrigger.message(automation.key))) },
                onEdit = { model.automation = AutomationDraft.of(automation) },
                onDelete = { deleting = automation },
            )
        }
    }
    deleting?.let { automation ->
        ConfirmDialog(
            stringResource(R.string.delete_title, automation.name),
            stringResource(R.string.delete_automation_text),
            stringResource(R.string.delete),
            onConfirm = { vault.delete(automation) },
            onDismiss = { deleting = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutomationCard(
    automation: AutomationEntity,
    canWrite: Boolean,
    onWrite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val count = remember(automation) { AutomationDraft.of(automation).entries.size }
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(automation.name, style = MaterialTheme.typography.titleMedium)
            Text(
                pluralStringResource(R.plurals.action_count, count, count),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onWrite, Modifier.fillMaxWidth(), enabled = canWrite) {
                Text(stringResource(R.string.write_to_tag))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ context.startActivity(TagActionActivity.intent(context, automation.key)) }) {
                    Text(stringResource(R.string.automation_run))
                }
                TextButton(onEdit) { Text(stringResource(R.string.edit)) }
                TextButton(onDelete) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
