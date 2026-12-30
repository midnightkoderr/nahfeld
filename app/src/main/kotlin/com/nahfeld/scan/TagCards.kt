package com.nahfeld.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nahfeld.R
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.nfc.toBigEndianDecimal
import com.nahfeld.nfc.toHex
import com.nahfeld.nfc.toLittleEndianDecimal
import com.nahfeld.ui.CopyableField
import com.nahfeld.ui.SectionCard

/** Chip, UID, write status and memory use. */
@Composable
fun TagHeaderCard(tag: ScannedTag) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tag.chip.label, style = MaterialTheme.typography.headlineSmall)
            Text(
                tag.displayUid.toHex(":"),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                stringResource(
                    when (tag.writable) {
                        true -> R.string.read_write
                        false -> R.string.read_only
                        null -> R.string.write_status_unknown
                    },
                ),
            )
            val capacity = tag.ndef?.maxSize ?: 0
            if (capacity > 0) {
                LinearProgressIndicator(
                    progress = { (tag.usedBytes.toFloat() / capacity).coerceIn(0f, 1f) },
                    Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                )
                Text(
                    stringResource(R.string.memory_used, tag.usedBytes, capacity),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
fun TagDetailsCard(tag: ScannedTag) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            CopyableField(stringResource(R.string.uid_hex), tag.displayUid.toHex(":"), monospace = true)
            CopyableField(stringResource(R.string.uid_big_endian), tag.displayUid.toBigEndianDecimal(), monospace = true)
            CopyableField(
                stringResource(R.string.uid_little_endian),
                tag.displayUid.toLittleEndianDecimal(),
                monospace = true,
            )
            // Written with the most significant byte first, as in data sheets.
            tag.atqa?.let { CopyableField("ATQA", "0x" + it.reversedArray().toHex(), monospace = true) }
            tag.sak?.let { CopyableField("SAK", "0x%02X".format(it), monospace = true) }
            tag.maxTransceiveLength?.let {
                CopyableField(stringResource(R.string.max_transceive), stringResource(R.string.byte_count, it))
            }
            CopyableField(stringResource(R.string.technologies), tag.techs.joinToString(", "))
        }
    }
}
