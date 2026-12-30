package com.nahfeld

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nahfeld.nfc.NfcController
import com.nahfeld.nfc.NfcStatus
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.nfc.TagReader
import com.nahfeld.nfc.toHex
import com.nahfeld.settings.AppIconPicker

class MainActivity : ComponentActivity() {
    private val nfc by lazy { NfcController(this) }
    private var nfcStatus by mutableStateOf(NfcStatus.ABSENT)
    private var lastTag by mutableStateOf<ScannedTag?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(darkColorScheme(background = Color.Black, surface = Color.Black)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
                        NfcSummary()
                        AppIconPicker()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcStatus = nfc.status
        nfc.enable(this) { tag ->
            val scanned = TagReader.read(tag)
            runOnUiThread { lastTag = scanned }
        }
    }

    override fun onPause() {
        nfc.disable(this)
        super.onPause()
    }

    /** Stands in for the Scan tab. */
    @Composable
    private fun NfcSummary() {
        val tag = lastTag
        when {
            nfcStatus == NfcStatus.ABSENT -> Text(stringResource(R.string.nfc_absent))
            nfcStatus == NfcStatus.DISABLED -> Column {
                Text(stringResource(R.string.nfc_disabled))
                Button({ startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
                    Text(stringResource(R.string.nfc_open_settings))
                }
            }
            tag == null -> Text(stringResource(R.string.nfc_ready))
            else -> Column {
                Text(tag.chip.label, style = MaterialTheme.typography.titleLarge)
                Text(tag.displayUid.toHex(":"))
                tag.ndef?.let { Text("NDEF ${tag.usedBytes} / ${it.maxSize} B") }
                tag.memory?.let { Text("Memory ${it.readableUnits} / ${it.units.size}") }
                if (tag.classicUnsupported) Text(stringResource(R.string.classic_unsupported))
            }
        }
    }
}
