package com.nahfeld.scan

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.R
import com.nahfeld.nfc.DumpTools
import com.nahfeld.nfc.MemoryDump
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.nfc.toHex
import com.nahfeld.ui.AppDialog
import com.nahfeld.vault.Vault
import com.nahfeld.vault.toScannedTag
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Saves the memory of [tag] to a file, or compares it with a saved tag. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DumpActions(tag: ScannedTag, dump: MemoryDump) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var comparing by rememberSaveable { mutableStateOf(false) }
    val binary = remember(dump) { DumpTools.binary(dump) }

    fun save(target: Uri?, bytes: ByteArray) {
        if (target == null) return
        scope.launch {
            val saved = withContext(Dispatchers.IO) { context.write(target, bytes) }
            val text = if (saved) R.string.dump_saved else R.string.dump_not_saved
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    val textPicker = rememberLauncherForActivityResult(CreateDocument("text/plain")) {
        save(it, DumpTools.text(tag.chip.label, tag.displayUid, dump).toByteArray())
    }
    val binaryPicker = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) {
        if (binary != null) save(it, binary)
    }
    // A phone without a file manager has nothing to pick the place with.
    fun open(pick: () -> Unit) {
        runCatching(pick).onFailure {
            Toast.makeText(context, R.string.backup_no_picker, Toast.LENGTH_SHORT).show()
        }
    }

    val name = "nahfeld-" + tag.displayUid.toHex()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ open { textPicker.launch("$name.txt") } }) {
            Text(stringResource(R.string.dump_save_text))
        }
        FilledTonalButton({ open { binaryPicker.launch("$name.bin") } }, enabled = binary != null) {
            Text(stringResource(R.string.dump_save_binary))
        }
        FilledTonalButton({ comparing = true }) { Text(stringResource(R.string.dump_compare)) }
    }
    if (comparing) CompareDialog(dump, onDismiss = { comparing = false })
}

private fun Context.write(target: Uri, bytes: ByteArray): Boolean = try {
    contentResolver.openOutputStream(target, "wt")?.use { it.write(bytes) } != null
} catch (_: IOException) {
    false
} catch (_: SecurityException) {
    false
}

/** Picks a saved tag, then lists where [dump] differs from it. */
@Composable
private fun CompareDialog(dump: MemoryDump, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tags by remember { Vault.get(context).tags("") }.collectAsStateWithLifecycle(null)
    var chosen by rememberSaveable { mutableStateOf(0L) }
    // Pages and blocks can't be compared with each other.
    val comparable = tags.orEmpty().filter { it.memory != null && it.memoryUnitSize == dump.unitSize }
    val other = comparable.find { it.id == chosen }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(other?.nickname ?: stringResource(R.string.dump_compare)) },
        text = {
            if (other == null) {
                LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                    if (tags != null && comparable.isEmpty()) {
                        item { Text(stringResource(R.string.dump_nothing_to_compare)) }
                    }
                    items(comparable, key = { it.id }) {
                        Column(Modifier.fillMaxWidth().clickable { chosen = it.id }.padding(vertical = 12.dp)) {
                            Text(it.nickname, style = MaterialTheme.typography.titleMedium)
                            Text(it.uid, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                val differences = remember(other) {
                    val saved = other.toScannedTag().memory ?: return@remember emptyList()
                    DumpTools.differences(saved, dump)
                }
                LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                    item {
                        Text(
                            if (differences.isEmpty()) stringResource(R.string.dump_same)
                            else stringResource(R.string.dump_different, differences.size),
                            Modifier.padding(bottom = 8.dp),
                        )
                    }
                    items(differences) {
                        val style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        Column(Modifier.padding(bottom = 8.dp)) {
                            Text("%02X".format(it.index), style = style, color = MaterialTheme.colorScheme.primary)
                            Text("- " + (it.before?.toHex(" ") ?: "??"), style = style)
                            Text("+ " + (it.after?.toHex(" ") ?: "??"), style = style)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
