package com.nahfeld.automation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.nahfeld.R
import com.nahfeld.vault.Vault
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Runs the automation of a tag, then finishes. It is transparent and shows nothing itself. */
class TagActionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not again after the system has restarted the app.
        val key = if (savedInstanceState == null) keyOf(intent) else null
        if (key == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            run(key)
            finish()
        }
    }

    private suspend fun run(key: String) {
        val automation = Vault.get(this).automation(key)
        if (automation == null) {
            toast(getString(R.string.automation_unknown))
            return
        }
        var first = true
        var failed = false
        // Direct actions first: they only work while this activity is still in front.
        val (direct, opening) = ActionCodec.decode(automation.actions).partition { it.direct }
        for (action in direct) {
            if (!action.perform(this)) failed = true
        }
        for (action in opening) {
            val intents = action.intents(this, automation.name)
            if (intents == null) {
                failed = true
                continue
            }
            for (intent in intents) {
                // An activity that is covered at once may never start, and then a timer would not be set.
                if (!first) delay(STEP)
                first = false
                try {
                    startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    failed = true
                } catch (_: SecurityException) {
                    failed = true
                }
            }
        }
        if (failed) toast(getString(R.string.automation_incomplete, automation.name))
    }

    private fun toast(text: String) = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()

    companion object {
        private const val EXTRA_KEY = "key"
        private val STEP = 800.milliseconds

        /** Runs an automation without a tag. */
        fun intent(context: Context, key: String): Intent =
            Intent(context, TagActionActivity::class.java)
                .putExtra(EXTRA_KEY, key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        private fun keyOf(intent: Intent): String? {
            if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return intent.getStringExtra(EXTRA_KEY)
            return IntentCompat.getParcelableArrayExtra(
                intent,
                NfcAdapter.EXTRA_NDEF_MESSAGES,
                NdefMessage::class.java,
            )
                ?.filterIsInstance<NdefMessage>()
                ?.flatMap { it.records.toList() }
                ?.filter { it.toMimeType() == AutomationTrigger.MIME_TYPE }
                ?.firstNotNullOfOrNull { AutomationTrigger.keyOf(it.payload) }
        }
    }
}
