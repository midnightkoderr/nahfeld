package com.nahfeld

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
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
import com.nahfeld.settings.AppSettings
import com.nahfeld.ui.AppTab
import com.nahfeld.ui.NahfeldApp
import com.nahfeld.ui.NahfeldTheme

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val nfc by lazy { NfcController(this) }
    private val settings by lazy { AppSettings(this) }

    /** NFC can be switched in the quick settings, which does not pause the activity. */
    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = startReader()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is dark even if the system is not, so the bar icons must be light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            NahfeldTheme(settings.dynamicColor) {
                NahfeldApp(model, settings) {
                    settings.platformSounds = it
                    startReader()
                }
            }
        }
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

    private fun startReader() {
        model.nfcStatus = nfc.status
        nfc.enable(this, settings.platformSounds, ::onTag)
    }

    /** Runs on a background thread. */
    private fun onTag(tag: Tag) {
        runOnUiThread { model.reading = true }
        val scanned = TagReader.read(tag)
        runOnUiThread {
            model.reading = false
            model.tag = scanned
            model.tab = AppTab.SCAN
            window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
}
