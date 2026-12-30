package com.nahfeld.ndef

/** URI records: the first byte stands for a common prefix. */
internal object UriCodec {
    private val PREFIXES = listOf(
        "", "http://www.", "https://www.", "http://", "https://", "tel:", "mailto:",
        "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://", "sftp://", "smb://", "nfs://", "ftp://", "dav://",
        "news:", "telnet://", "imap:", "rtsp://", "urn:", "pop:", "sip:", "sips:", "tftp:", "btspp://", "btl2cap://",
        "btgoep://", "tcpobex://", "irdaobex://", "file://", "urn:epc:id:", "urn:epc:tag:", "urn:epc:pat:",
        "urn:epc:raw:", "urn:epc:", "urn:nfc:",
    )

    fun encode(uri: String): RawRecord {
        val code = PREFIXES.indices.filter { uri.startsWith(PREFIXES[it]) }.maxBy { PREFIXES[it].length }
        return RawRecord.wellKnown("U", byteArrayOf(code.toByte()) + uri.substring(PREFIXES[code].length).toByteArray())
    }

    fun decode(payload: ByteArray): NdefContent.Uri? {
        if (payload.isEmpty()) return null
        // Reserved codes count as "no prefix".
        val prefix = PREFIXES.getOrElse(payload[0].toInt() and 0xFF) { "" }
        return NdefContent.Uri(prefix + String(payload, 1, payload.size - 1, Charsets.UTF_8))
    }
}

/** Text records: a status byte (encoding and language length), the language tag, then the text. */
internal object TextCodec {
    private const val UTF16_FLAG = 0x80
    private const val LANGUAGE_MASK = 0x3F

    fun encode(content: NdefContent.Text): RawRecord {
        val language = content.language.toByteArray(Charsets.US_ASCII)
        require(language.size <= LANGUAGE_MASK) { "Language tag is too long" }
        val status = language.size or if (content.utf16) UTF16_FLAG else 0
        val text = content.text.toByteArray(if (content.utf16) Charsets.UTF_16BE else Charsets.UTF_8)
        return RawRecord.wellKnown("T", byteArrayOf(status.toByte()) + language + text)
    }

    fun decode(payload: ByteArray): NdefContent.Text? {
        if (payload.isEmpty()) return null
        val status = payload[0].toInt()
        val utf16 = status and UTF16_FLAG != 0
        val start = 1 + (status and LANGUAGE_MASK)
        if (start > payload.size) return null
        return NdefContent.Text(
            // UTF_16 follows a byte order mark and is big-endian without one.
            text = String(payload, start, payload.size - start, if (utf16) Charsets.UTF_16 else Charsets.UTF_8),
            language = String(payload, 1, start - 1, Charsets.US_ASCII),
            utf16 = utf16,
        )
    }
}

/** Smart Poster: a nested message with one URI, titles in several languages and an optional action. */
internal object SmartPosterCodec {
    fun decode(payload: ByteArray): NdefContent.SmartPoster? {
        val records = try {
            NdefMessageCodec.decode(payload)
        } catch (_: IllegalArgumentException) {
            return null
        }
        // Not NdefContent.decode: posters nested in posters would recurse without a limit.
        val wellKnown = records.filter { it.tnf == RawRecord.TNF_WELL_KNOWN }
        val uri = wellKnown.firstOrNull { it.typeName == "U" }?.let { UriCodec.decode(it.payload) } ?: return null
        return NdefContent.SmartPoster(
            uri = uri.uri,
            titles = wellKnown.filter { it.typeName == "T" }.mapNotNull { TextCodec.decode(it.payload) },
            action = wellKnown.firstOrNull { it.typeName == "act" }?.payload?.firstOrNull()?.toInt(),
        )
    }
}
