package com.nahfeld

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.ui.AppTab

/** Keeps the last scan when the screen rotates. */
class MainViewModel : ViewModel() {
    var tab by mutableStateOf(AppTab.SCAN)
    var nfcStatus by mutableStateOf(NfcStatus.ABSENT)
    var reading by mutableStateOf(false)
    var tag by mutableStateOf<ScannedTag?>(null)
}
