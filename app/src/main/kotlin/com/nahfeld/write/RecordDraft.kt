package com.nahfeld.write

import com.nahfeld.automation.AutomationTrigger
import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.ndef.RawRecord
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

    data class Phone(val number: String = "") : RecordDraft {
        override val content get() = dialable(number)?.let { NdefContent.Uri("tel:$it") }
    }

    data class Sms(val number: String = "", val message: String = "") : RecordDraft {
        override val content
            get() = dialable(number)?.let {
                NdefContent.Uri("sms:$it" + query("body" to message))
            }
    }

    data class Email(val address: String = "", val subject: String = "", val message: String = "") : RecordDraft {
        override val content
            get() = address.trim()
                .takeIf { it.matches(Regex("[^@\\s?&#%]+@[^@\\s?&#%]+")) }
                ?.let { NdefContent.Uri("mailto:$it" + query("subject" to subject, "body" to message)) }
    }

    data class Location(val latitude: String = "", val longitude: String = "") : RecordDraft {
        override val content: NdefContent.Uri?
            get() {
                val lat = coordinate(latitude, 90) ?: return null
                val lon = coordinate(longitude, 180) ?: return null
                return NdefContent.Uri("geo:$lat,$lon")
            }
    }

    /** A record from a tag that can't be edited, only kept, moved or removed. */
    data class Kept(val record: RawRecord) : RecordDraft {
        override val content: WritableContent? get() = null
    }

    /** Starts the automation with this [key]. */
    data class Automation(val key: String = "") : RecordDraft {
        override val content get() = key.takeIf(AutomationTrigger::isKey)?.let(AutomationTrigger::content)
    }
}

/** A record taken from a tag, and the draft that was made from it. */
data class RecordSource(val draft: RecordDraft, val record: RawRecord)

/** A draft in the list. [id] stays the same while the draft changes. */
data class DraftEntry(val id: Int, val draft: RecordDraft, val source: RecordSource? = null) {
    /** An unchanged record stays byte for byte, so nothing the editor does not show gets lost. */
    val record: RawRecord?
        get() = when {
            draft is RecordDraft.Kept -> draft.record
            source != null && source.draft == draft -> source.record
            else -> draft.content?.toRecord()
        }
}

/** The draft to edit [record] with. */
fun draftOf(record: RawRecord): RecordDraft {
    if (record.tnf == RawRecord.TNF_MIME && record.typeName.equals(AutomationTrigger.MIME_TYPE, ignoreCase = true)) {
        return AutomationTrigger.keyOf(record.payload)?.let { RecordDraft.Automation(it) } ?: RecordDraft.Kept(record)
    }
    return when (val content = NdefContent.decode(record)) {
        is NdefContent.Uri -> RecordDraft.Link(content.uri)
        is NdefContent.Text -> RecordDraft.PlainText(content.text, content.language, content.utf16)
        is NdefContent.Wifi ->
            if (content.security == WifiSecurity.OTHER) RecordDraft.Kept(record)
            else RecordDraft.Wifi(content.ssid, content.security, content.password)
        // The editor has room for one of each.
        is NdefContent.Contact ->
            if (content.phones.size > 1 || content.emails.size > 1) RecordDraft.Kept(record)
            else RecordDraft.Contact(
                content.name,
                content.phones.firstOrNull().orEmpty(),
                content.emails.firstOrNull().orEmpty(),
                content.organization,
            )
        is NdefContent.App -> RecordDraft.App(content.packageName)
        else -> RecordDraft.Kept(record)
    }
}

/** The quick choices for a link. */
val URI_PREFIXES = listOf("https://", "tel:", "mailto:", "geo:", "upi://pay?")

/** Puts [prefix] in front of [uri], in place of another of the known prefixes. */
fun applyUriPrefix(uri: String, prefix: String): String {
    val old = (URI_PREFIXES + "http://").firstOrNull { uri.startsWith(it, ignoreCase = true) }
    return prefix + uri.substring(old?.length ?: 0)
}

/** [number] as it goes into a link, or null if it is not a phone number. */
private fun dialable(number: String): String? = number
    .filterNot { it.isWhitespace() || it in "-()./" }
    .takeIf { it.matches(Regex("\\+?[0-9*#]+")) }
    ?.replace("#", "%23")

/** Accepts a comma as the decimal separator. */
private fun coordinate(text: String, limit: Int): String? = text.trim().replace(',', '.')
    .takeIf { it.matches(Regex("-?\\d{1,3}(\\.\\d+)?")) && it.toDouble() in -limit.toDouble()..limit.toDouble() }

/** The query of a link, without the empty values. */
private fun query(vararg values: Pair<String, String>): String = values
    .filter { it.second.isNotEmpty() }
    .joinToString("&") { (name, value) -> "$name=${percentEncode(value)}" }
    .let { if (it.isEmpty()) "" else "?$it" }

private fun percentEncode(text: String): String = text.toByteArray().joinToString("") {
    val char = (it.toInt() and 0xFF).toChar()
    if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char in "-._~") char.toString()
    else "%%%02X".format(char.code)
}

/** A link needs a scheme and something after it, or phones can't open it. */
private fun isUsableUri(uri: String): Boolean =
    uri.matches(Regex("[A-Za-z][A-Za-z0-9+.-]*:\\S+")) &&
        (URI_PREFIXES + "http://").none { uri.equals(it, ignoreCase = true) }

/** The NDEF message with all records, or null if there is none or one of them is incomplete. */
fun messageOf(entries: List<DraftEntry>): ByteArray? {
    val records = entries.map { it.record ?: return null }
    return if (records.isEmpty()) null else NdefMessageCodec.encode(records)
}
