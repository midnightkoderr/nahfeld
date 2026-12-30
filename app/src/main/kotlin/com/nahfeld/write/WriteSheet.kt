package com.nahfeld.write

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.nfc.WriteResult
import com.nahfeld.scan.RadarPulse

/** Open while the app waits for tags to change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriteSheet(model: MainViewModel, session: WriteSession) {
    ModalBottomSheet(
        onDismissRequest = model::endSession,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Part of the content, so that the outline goes around it.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, BottomSheetDefaults.ExpandedShape)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BottomSheetDefaults.DragHandle()
            Text(
                stringResource(
                    when (session.operation) {
                        is WriteOperation.Write -> R.string.sheet_write
                        WriteOperation.Erase -> R.string.erase
                        WriteOperation.Lock -> R.string.lock
                        is WriteOperation.Protect -> R.string.protect
                        is WriteOperation.Unprotect -> R.string.unprotect
                    },
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
            Waiting(model, session)
            Result(session)
            if (session.canContinue) {
                if (session.continuous || session.count > 1) {
                    Text(
                        pluralStringResource(R.plurals.tags_done, session.count, session.count),
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(session.continuous, role = Role.Switch) { on ->
                        model.updateSession(session.id) { it.copy(continuous = on) }
                    },
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.continuous_write), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.continuous_write_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(session.continuous, onCheckedChange = null)
                }
            }
            Button(model::endSession, Modifier.fillMaxWidth()) {
                Text(stringResource(if (session.count > 0) R.string.done else R.string.cancel))
            }
        }
    }
}

@Composable
private fun Waiting(model: MainViewModel, session: WriteSession) {
    val context = LocalContext.current
    when {
        model.writing -> {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(R.string.writing))
        }
        !session.armed -> Unit
        model.nfcStatus != NfcStatus.READY -> {
            Text(stringResource(R.string.nfc_disabled))
            FilledTonalButton({ context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
                Text(stringResource(R.string.nfc_open_settings))
            }
        }
        else -> {
            RadarPulse(Modifier.size(160.dp))
            Text(stringResource(if (session.count > 0) R.string.hold_next_tag else R.string.hold_tag))
        }
    }
}

/** What happened to the last tag. */
@Composable
private fun Result(session: WriteSession) {
    val result = session.last
    val success = !session.duplicate && result == WriteResult.Success
    val text = when {
        session.duplicate -> stringResource(R.string.result_duplicate)
        result == null -> return
        else -> when (result) {
            WriteResult.Success -> stringResource(
                when (session.operation) {
                    is WriteOperation.Write -> R.string.result_written
                    WriteOperation.Erase -> R.string.result_erased
                    WriteOperation.Lock -> R.string.result_locked
                    is WriteOperation.Protect -> R.string.result_protected
                    is WriteOperation.Unprotect -> R.string.result_unprotected
                },
            )
            is WriteResult.TooLarge -> stringResource(R.string.result_too_large, result.size, result.capacity)
            WriteResult.ReadOnly -> stringResource(R.string.result_read_only)
            WriteResult.NotSupported -> stringResource(
                if (session.operation == WriteOperation.Lock) R.string.result_not_supported_lock
                else R.string.result_not_supported,
            )
            WriteResult.TagLost -> stringResource(R.string.result_tag_lost)
            WriteResult.Failed -> stringResource(R.string.result_failed)
            WriteResult.WrongPassword -> stringResource(R.string.result_wrong_password)
            WriteResult.AlreadyProtected -> stringResource(R.string.result_already_protected)
            WriteResult.NotProtected -> stringResource(R.string.result_not_protected)
        }
    }
    Text(
        text,
        // Screen readers announce each new result.
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
        color = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
    )
}
