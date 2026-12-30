package com.nahfeld

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nahfeld.automation.AutomationDraft
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.ui.AppTab
import com.nahfeld.write.DraftEntry
import com.nahfeld.write.RecordDraft
import com.nahfeld.write.WriteOperation
import com.nahfeld.write.WriteSession

/** Keeps the last scan and the records being edited when the screen rotates. */
class MainViewModel : ViewModel() {
    var tab by mutableStateOf(AppTab.SCAN)
    var nfcStatus by mutableStateOf(NfcStatus.ABSENT)
    var reading by mutableStateOf(false)
    var tag by mutableStateOf<ScannedTag?>(null)

    /** The last scan that was saved to the vault. */
    var savedTag by mutableStateOf<ScannedTag?>(null)

    /** Not null while the automation editor is open. */
    var automation by mutableStateOf<AutomationDraft?>(null)

    val drafts = mutableStateListOf<DraftEntry>()
    private var lastDraftId = 0

    /** Not null while the write sheet is open. Tags are then written and not read. */
    var session by mutableStateOf<WriteSession?>(null)
        private set
    var writing by mutableStateOf(false)
    private var lastSessionId = 0

    fun addDraft(draft: RecordDraft) {
        drafts += DraftEntry(++lastDraftId, draft)
    }

    fun startSession(operation: WriteOperation) {
        session = WriteSession(++lastSessionId, operation)
    }

    fun endSession() {
        session = null
    }

    /** Does nothing if the session with [id] is over. */
    fun updateSession(id: Int, change: (WriteSession) -> WriteSession) {
        session?.takeIf { it.id == id }?.let { session = change(it) }
    }
}
