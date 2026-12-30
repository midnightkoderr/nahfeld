package com.nahfeld.ndef

/** Writes vCard 3.0. Also reads the same fields from versions 2.1 and 4.0, except quoted-printable text. */
internal object VCardCodec {
    private const val MIME_TYPE = "text/vcard"
    val MIME_TYPES = setOf(MIME_TYPE, "text/x-vcard")

    private val FOLD = Regex("\r?\n[ \t]")

    fun encode(contact: NdefContent.Contact): RawRecord {
        val lines = buildList {
            add("BEGIN:VCARD")
            add("VERSION:3.0")
            // N is required. The parts of the name are unknown, so all of it goes into the given name.
            add("N:;${escape(contact.name)};;;")
            add("FN:${escape(contact.name)}")
            contact.phones.filter { it.isNotBlank() }.forEach { add("TEL:${escape(it)}") }
            contact.emails.filter { it.isNotBlank() }.forEach { add("EMAIL:${escape(it)}") }
            if (contact.organization.isNotBlank()) add("ORG:${escape(contact.organization)}")
            add("END:VCARD")
        }
        val text = lines.joinToString("") { "$it\r\n" }
        return RawRecord(RawRecord.TNF_MIME, MIME_TYPE.toByteArray(), text.toByteArray())
    }

    /** Reads the first card. Returns null if there is none. */
    fun decode(payload: ByteArray): NdefContent.Contact? {
        val lines = payload.toString(Charsets.UTF_8).replace(FOLD, "").lines()
        if (!lines.first().trim().equals("BEGIN:VCARD", ignoreCase = true)) return null
        var formattedName = ""
        var nameParts = emptyList<String>()
        var organization = ""
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        for (line in lines) {
            val colon = valueSeparator(line) ?: continue
            val value = line.substring(colon + 1).trim()
            // Apple puts a group in front, such as "item1.TEL".
            when (line.substring(0, colon).substringBefore(';').substringAfterLast('.').trim().uppercase()) {
                "FN" -> formattedName = unescape(value)
                "N" -> nameParts = components(value)
                "TEL" -> phones += unescape(value).removePrefix("tel:")
                "EMAIL" -> emails += unescape(value)
                "ORG" -> organization = components(value).filter { it.isNotBlank() }.joinToString(", ")
                "END" -> break
            }
        }
        // N is family, given, middle, prefix, suffix.
        val name = formattedName.ifBlank {
            listOf(3, 1, 2, 0, 4).mapNotNull { nameParts.getOrNull(it) }.filter { it.isNotBlank() }.joinToString(" ")
        }
        return NdefContent.Contact(name, phones, emails, organization)
    }

    /** The first colon outside of quotes. */
    private fun valueSeparator(line: String): Int? {
        var quoted = false
        line.forEachIndexed { index, char ->
            if (char == '"') quoted = !quoted
            if (char == ':' && !quoted) return index
        }
        return null
    }

    private fun escape(text: String): String = text
        .replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
        .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n")

    private fun unescape(text: String): String = components(text, separator = null).single()

    /** Splits at each [separator] that has no backslash in front, and resolves escapes. */
    private fun components(text: String, separator: Char? = ';'): List<String> {
        val parts = mutableListOf(StringBuilder())
        var index = 0
        while (index < text.length) {
            val char = text[index++]
            when {
                char == '\\' && index < text.length -> {
                    val escaped = text[index++]
                    parts.last().append(if (escaped == 'n' || escaped == 'N') '\n' else escaped)
                }
                char == separator -> parts += StringBuilder()
                else -> parts.last().append(char)
            }
        }
        return parts.map { it.toString() }
    }
}
