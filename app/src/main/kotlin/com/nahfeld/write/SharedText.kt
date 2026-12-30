package com.nahfeld.write

private val LINK_SCHEMES = listOf("tel:", "mailto:", "geo:", "sms:", "sip:", "urn:")

/** The record for text shared by another app: a link if that is all the text is. Null if it is blank. */
fun draftOfShared(text: String): RecordDraft? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    // "Note:this" has the shape of a link too, so a scheme alone is not enough.
    val link = RecordDraft.Link(trimmed).takeIf {
        it.content != null && ("://" in trimmed || LINK_SCHEMES.any { s -> trimmed.startsWith(s, ignoreCase = true) })
    }
    return link ?: RecordDraft.PlainText(trimmed)
}
