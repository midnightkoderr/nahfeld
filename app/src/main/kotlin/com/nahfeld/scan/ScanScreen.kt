package com.nahfeld.scan

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.nfc.HexDump
import com.nahfeld.nfc.HexLine
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.ui.SectionCard
import com.nahfeld.ui.copyText
import com.nahfeld.vault.TagNameDialog
import com.nahfeld.vault.Vault
import com.nahfeld.vault.toEntity

/** The previous tag stays visible while the next one is being read. */
@Composable
fun ScanScreen(model: MainViewModel, vault: Vault, modifier: Modifier = Modifier) {
    val status = model.nfcStatus
    val reading = model.reading
    val tag = model.tag
    Column(modifier.fillMaxSize()) {
        if (reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (tag == null) {
            WaitingForTag(status, reading)
        } else {
            // A new tag starts at the top of the list.
            key(tag) {
                TagInspector(tag) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderStatus(status, reading)
                        SaveButton(model, vault, tag)
                    }
                }
            }
        }
    }
}

@Composable
private fun WaitingForTag(status: NfcStatus, reading: Boolean) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        if (status == NfcStatus.READY) RadarPulse(Modifier.size(260.dp))
        StatusText(status, reading)
        if (status == NfcStatus.DISABLED) NfcSettingsButton()
    }
}

@Composable
private fun StatusText(status: NfcStatus, reading: Boolean) {
    Text(
        stringResource(
            when {
                reading -> R.string.nfc_reading
                status == NfcStatus.ABSENT -> R.string.nfc_absent
                status == NfcStatus.DISABLED -> R.string.nfc_disabled
                else -> R.string.nfc_ready
            },
        ),
        Modifier.widthIn(max = 360.dp),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun NfcSettingsButton() {
    val context = LocalContext.current
    FilledTonalButton({ context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
        Text(stringResource(R.string.nfc_open_settings))
    }
}

@Composable
private fun ReaderStatus(status: NfcStatus, reading: Boolean) {
    if (status == NfcStatus.READY) {
        Text(
            stringResource(if (reading) R.string.nfc_reading else R.string.nfc_ready_for_next),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        StatusText(status, reading)
        NfcSettingsButton()
    }
}

@Composable
private fun SaveButton(model: MainViewModel, vault: Vault, tag: ScannedTag) {
    var naming by rememberSaveable { mutableStateOf(false) }
    val saved = model.savedTag === tag
    FilledTonalButton({ naming = true }, Modifier.fillMaxWidth(), enabled = !saved) {
        Text(stringResource(if (saved) R.string.saved_to_vault else R.string.save_to_vault))
    }
    if (naming) {
        TagNameDialog(
            tag.chip.label,
            "",
            onSave = { nickname, folder ->
                naming = false
                vault.save(tag.toEntity(nickname, folder, System.currentTimeMillis()))
                model.savedTag = tag
            },
            onDismiss = { naming = false },
        )
    }
}

/** Everything known about a scanned or saved [tag], below [top]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagInspector(tag: ScannedTag, modifier: Modifier = Modifier, top: @Composable () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val message = tag.ndef?.message
    // Null for a damaged message.
    val records = remember(tag) {
        try {
            message?.let { NdefMessageCodec.decode(it).map(NdefContent::decode) }.orEmpty()
        } catch (_: IllegalArgumentException) {
            null
        }
    }
    val hexLines = remember(tag) { tag.memory?.let(HexDump::lines).orEmpty() }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        section { top() }
        section { TagHeaderCard(tag) }
        if (tag.classicUnsupported) section { Notice(R.string.classic_unsupported) }
        section { TagDetailsCard(tag) }
        section {
            SecondaryTabRow(page) {
                Tab(page == 0, { page = 0 }, text = { Text(stringResource(R.string.records)) })
                Tab(page == 1, { page = 1 }, text = { Text(stringResource(R.string.memory)) })
            }
        }
        if (page == 0) {
            when {
                records == null -> section { Notice(R.string.records_damaged) }
                records.isNotEmpty() -> items(records) { RecordCard(it, Modifier.padding(bottom = 12.dp)) }
                tag.ndef != null -> section { Notice(R.string.records_none) }
                tag.formatable -> section { Notice(R.string.records_unformatted) }
                else -> section { Notice(R.string.records_unsupported) }
            }
        } else {
            memory(tag, hexLines)
        }
    }
}

/** A list item with space below it. The hex lines must not have any, so the list can't add it. */
private fun LazyListScope.section(content: @Composable () -> Unit) {
    item {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) { content() }
    }
}

private fun LazyListScope.memory(tag: ScannedTag, lines: List<HexLine>) {
    val dump = tag.memory
    if (dump == null) {
        section { Notice(R.string.memory_unsupported) }
        return
    }
    if (dump.readableUnits == 0) {
        section { Notice(R.string.memory_unreadable) }
        return
    }
    section {
        val context = LocalContext.current
        val label = stringResource(R.string.memory)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    if (dump.unitSize == 4) R.string.pages_readable else R.string.blocks_readable,
                    dump.readableUnits,
                    dump.units.size,
                ),
                Modifier.weight(1f),
            )
            FilledTonalButton({ context.copyText(label, lines.joinToString("\n")) }) {
                Text(stringResource(R.string.copy))
            }
        }
    }
    section { DumpActions(tag, dump) }
    items(lines) { HexRow(it) }
}

@Composable
private fun HexRow(line: HexLine) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        Text(line.address.padEnd(2), style = style, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        Text(line.hex, style = style, maxLines = 1)
        Text(line.ascii, style = style, color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
    }
}

@Composable
private fun Notice(text: Int) {
    SectionCard(Modifier.fillMaxWidth()) {
        Text(stringResource(text), Modifier.padding(16.dp))
    }
}
