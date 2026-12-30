package com.nahfeld.ndef

/** What a record means. [NdefContent.decode] never fails: a record it can't parse becomes [Other]. */
sealed interface NdefContent {
    data object Empty : NdefContent

    data class Uri(val uri: String) : WritableContent {
        override fun toRecord() = UriCodec.encode(uri)
    }

    /** @property language an IANA language tag such as "en" or "de-AT" */
    data class Text(val text: String, val language: String = "en", val utf16: Boolean = false) : WritableContent {
        override fun toRecord() = TextCodec.encode(this)
    }

    data class Wifi(val ssid: String, val security: WifiSecurity, val password: String = "") : WritableContent {
        val validSsid: Boolean get() = ssid.toByteArray().size in 1..32

        /** A passphrase has 8 to 63 characters. 64 hex digits are the key itself. */
        val validPassword: Boolean
            get() = when (security) {
                WifiSecurity.OPEN -> true
                WifiSecurity.OTHER -> false
                else -> password.toByteArray().size in 8..63 || password.matches(Regex("[0-9A-Fa-f]{64}"))
            }

        /** @throws IllegalArgumentException if the SSID or the password is not valid */
        override fun toRecord() = WifiCodec.encode(this)
    }

    data class Contact(
        val name: String,
        val phones: List<String> = emptyList(),
        val emails: List<String> = emptyList(),
        val organization: String = "",
    ) : WritableContent {
        override fun toRecord() = VCardCodec.encode(this)
    }

    /** Android Application Record: opens the app, or its store page if it is missing. */
    data class App(val packageName: String) : WritableContent {
        override fun toRecord() = External(AAR_TYPE, packageName.toByteArray()).toRecord()
    }

    /** [action] is 0 to do the action, 1 to save for later, 2 to edit, or null if the tag does not say. */
    data class SmartPoster(val uri: String, val titles: List<Text>, val action: Int?) : NdefContent

    class Mime(val mimeType: String, val data: ByteArray) : WritableContent {
        // Android only matches intent filters in lower case.
        override fun toRecord() = RawRecord(RawRecord.TNF_MIME, mimeType.trim().lowercase().toByteArray(), data)
    }

    /** @property type a domain and a name, such as "example.com:thing" */
    class External(val type: String, val data: ByteArray) : WritableContent {
        override fun toRecord() = RawRecord(RawRecord.TNF_EXTERNAL, type.trim().lowercase().toByteArray(), data)
    }

    class Other(val record: RawRecord) : NdefContent

    companion object {
        private const val AAR_TYPE = "android.com:pkg"

        fun decode(record: RawRecord): NdefContent = when (record.tnf) {
            RawRecord.TNF_EMPTY -> Empty
            RawRecord.TNF_WELL_KNOWN -> when (record.typeName) {
                "U" -> UriCodec.decode(record.payload)
                "T" -> TextCodec.decode(record.payload)
                "Sp" -> SmartPosterCodec.decode(record.payload)
                else -> null
            }
            RawRecord.TNF_MIME -> when (record.typeName.lowercase()) {
                WifiCodec.MIME_TYPE -> WifiCodec.decode(record.payload)
                in VCardCodec.MIME_TYPES -> VCardCodec.decode(record.payload)
                else -> null
            } ?: Mime(record.typeName, record.payload)
            RawRecord.TNF_ABSOLUTE_URI -> Uri(record.typeName)
            RawRecord.TNF_EXTERNAL ->
                if (record.typeName.equals(AAR_TYPE, ignoreCase = true)) App(record.payload.toString(Charsets.UTF_8))
                else External(record.typeName, record.payload)
            else -> null
        } ?: Other(record)
    }
}

/** Content that the app can write. */
sealed interface WritableContent : NdefContent {
    fun toRecord(): RawRecord
}
