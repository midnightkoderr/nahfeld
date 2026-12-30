package com.nahfeld

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.nahfeld.nfc.NfcController
import com.nahfeld.nfc.TagReader
import com.nahfeld.nfc.TagWriter
import com.nahfeld.nfc.WriteResult
import com.nahfeld.nfc.toHex
import com.nahfeld.settings.AppSettings
import com.nahfeld.ui.AppTab
import com.nahfeld.ui.NahfeldApp
import com.nahfeld.ui.NahfeldTheme
import com.nahfeld.write.WriteOperation
import com.nahfeld.write.WriteSession
import com.nahfeld.write.draftOfShared

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val nfc by lazy { NfcController(this) }
    private val settings by lazy { AppSettings(this) }

    /** Created on first use. Null if the audio system refuses. */
    private val tones by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull()
    }

    /** A session that got its one tag, until the main thread knows. Only used by the reader thread. */
    private var spentSession: WriteSession? = null

    /** NFC can be switched in the quick settings, which does not pause the activity. */
    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = startReader()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is dark even if the system is not, so the bar icons must be light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        // Not again for a restored activity, whose intent has been handled.
        if (savedInstanceState == null) receiveShare(intent)
        setContent {
            NahfeldTheme(settings.dynamicColor) {
                NahfeldApp(model, settings) {
                    settings.platformSounds = it
                    startReader()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShare(intent)
    }

    private fun receiveShare(intent: Intent) {
        val draft = intent.getStringExtra(EXTRA_SHARED_TEXT)?.let(::draftOfShared) ?: return
        intent.removeExtra(EXTRA_SHARED_TEXT)
        // A waiting write would take the next tag before the user has seen the new record.
        model.endSession()
        model.addDraft(draft)
        model.tab = AppTab.WRITE
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this,
            nfcStateReceiver,
            IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        startReader()
    }

    override fun onPause() {
        unregisterReceiver(nfcStateReceiver)
        nfc.disable(this)
        super.onPause()
    }

    override fun onDestroy() {
        tones?.release()
        super.onDestroy()
    }

    private fun startReader() {
        model.nfcStatus = nfc.status
        nfc.enable(this, settings.platformSounds, ::onTag)
    }

    /** Runs on a background thread. */
    private fun onTag(tag: Tag) {
        val session = model.session
        if (session == null) read(tag) else write(tag, session)
    }

    private fun read(tag: Tag) {
        runOnUiThread { model.reading = true }
        val scanned = TagReader.read(tag)
        runOnUiThread {
            model.reading = false
            model.tag = scanned
            model.tab = AppTab.SCAN
            vibrate(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private fun write(tag: Tag, session: WriteSession) {
        if (session === spentSession || !session.armed) return
        val uid = tag.id.toHex()
        if (uid in session.written) {
            runOnUiThread { model.updateSession(session.id) { it.afterDuplicate() } }
            return
        }
        runOnUiThread { model.writing = true }
        val result = when (val operation = session.operation) {
            is WriteOperation.Write -> TagWriter.write(tag, operation.message)
            WriteOperation.Erase -> TagWriter.erase(tag)
            WriteOperation.Lock -> TagWriter.lock(tag)
            is WriteOperation.Protect -> TagWriter.protect(tag, operation.secret)
            is WriteOperation.Unprotect -> TagWriter.unprotect(tag, operation.secret)
        }
        if (!session.after(uid, result).armed) spentSession = session
        runOnUiThread {
            model.writing = false
            model.updateSession(session.id) { it.after(uid, result) }
            signal(result == WriteResult.Success)
        }
    }

    private fun signal(success: Boolean) {
        vibrate(if (success) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.REJECT)
        if (settings.writeSounds) {
            tones?.startTone(if (success) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK)
        }
    }

    companion object {
        const val EXTRA_SHARED_TEXT = "com.nahfeld.SHARED_TEXT"
    }

    private fun vibrate(feedback: Int) {
        if (settings.vibration) window.decorView.performHapticFeedback(feedback)
    }
}
