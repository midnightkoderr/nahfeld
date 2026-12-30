package com.nahfeld.nfc

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle

enum class NfcStatus { ABSENT, DISABLED, READY }

/** Reader mode for one activity: tags come to the app, and the system tag popup stays away. */
class NfcController(context: Context) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)

    val status: NfcStatus
        get() = when {
            adapter == null -> NfcStatus.ABSENT
            !adapter.isEnabled -> NfcStatus.DISABLED
            else -> NfcStatus.READY
        }

    /** Call from onResume. [onTag] runs on a background thread, so it may do tag I/O. */
    fun enable(activity: Activity, platformSounds: Boolean = false, onTag: (Tag) -> Unit) {
        var flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
        if (!platformSounds) flags = flags or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        // Frequent presence checks disturb long reads on some phones.
        val extras = Bundle().apply { putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 500) }
        adapter?.enableReaderMode(activity, { onTag(it) }, flags, extras)
    }

    /** Call from onPause. */
    fun disable(activity: Activity) {
        adapter?.disableReaderMode(activity)
    }
}
