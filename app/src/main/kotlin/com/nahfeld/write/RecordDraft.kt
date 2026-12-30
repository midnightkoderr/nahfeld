package com.nahfeld.write

import com.nahfeld.automation.AutomationTrigger
import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.ndef.WifiSecurity
import com.nahfeld.ndef.WritableContent

/** A record while the user edits it. */
sealed interface RecordDraft {
    /** Null while the input is incomplete or wrong. */
    val content: WritableContent?

    data class Link(val uri: String = "") : RecordDraft {
        override val content get() = uri.trim().takeIf { isUsableUri(it) }?.let(NdefContent::Uri)
    }

    data class PlainText(val text: String = "", val language: String = "en", val utf16: Boolean = false) :
        RecordDraft {
        val validLanguage: Boolean get() = language.trim().matches(Regex("[A-Za-z0-9-]{1,63}"))

        override val content
            get() = if (text.isNotEmpty() && validLanguage) NdefContent.Text(text, language.trim(), utf16) else null
    }

    data class Wifi(
        val ssid: String = "",
        val security: WifiSecurity = WifiSecurity.WPA2,
        val password: String = "",
    ) : RecordDraft {
        private val record get() = NdefContent.Wifi(ssid, security, password)
        val validSsid: Boolean get() = record.validSsid
        val validPassword: Boolean get() = record.validPassword
        override val content get() = record.takeIf { it.validSsid && it.validPassword }
    }

    data class Contact(
        val name: String = "",
        val phone: String = "",
        val email: String = "",
        val organization: String = "",
    ) : RecordDraft {
        override val content
            get() = if (name.isBlank()) {
                null
            } else {
                NdefContent.Contact(
                    name.trim(),
                    listOf(phone.trim()).filter { it.isNotEmpty() },
                    listOf(email.trim()).filter { it.isNotEmpty() },
                    organization.trim(),
                )
            }
    }

    data class App(val packageName: String = "") : RecordDraft {
        override val content
            get() = packageName.trim()
                .takeIf { it.matches(Regex("[A-Za-z]\\w*(\\.[A-Za-z]\\w*)+")) }
                ?.let(NdefContent::App)
    }

    /** Starts the automation with this [key]. */
    data class Automation(val key: String = "") : RecordDraft {
        override val content get() = key.takeIf(AutomationTrigger::isKey)?.let(AutomationTrigger::content)
    }
}

/** A draft in the list. [id] stays the same while the draft changes. */
data class DraftEntry(val id: Int, val draft: RecordDraft)

/** The quick choices for a link. */
val URI_PREFIXES = listOf("https://", "tel:", "mailto:", "geo:", "upi://pay?")

/** Puts [prefix] in front of [uri], in place of another of the known prefixes. */
fun applyUriPrefix(uri: String, prefix: String): String {
    val old = (URI_PREFIXES + "http://").firstOrNull { uri.startsWith(it, ignoreCase = true) }
    return prefix + uri.substring(old?.length ?: 0)
}

/** A link needs a scheme and something after it, or phones can't open it. */
private fun isUsableUri(uri: String): Boolean =
    uri.matches(Regex("[A-Za-z][A-Za-z0-9+.-]*:\\S+")) &&
        (URI_PREFIXES + "http://").none { uri.equals(it, ignoreCase = true) }

/** The NDEF message with all records, or null if there is none or one of them is incomplete. */
fun messageOf(drafts: List<RecordDraft>): ByteArray? {
    val records = drafts.map { it.content?.toRecord() ?: return null }
    return if (records.isEmpty()) null else NdefMessageCodec.encode(records)
}
