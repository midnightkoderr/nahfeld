package com.nahfeld.ndef

/** One NDEF record as it is stored on a tag. [tnf] is the type name format, one of the constants below. */
class RawRecord(
    val tnf: Int,
    val type: ByteArray = ByteArray(0),
    val payload: ByteArray = ByteArray(0),
    val id: ByteArray = ByteArray(0),
) {
    val typeName: String get() = type.toString(Charsets.UTF_8)

    companion object {
        const val TNF_EMPTY = 0
        const val TNF_WELL_KNOWN = 1
        const val TNF_MIME = 2
        const val TNF_ABSOLUTE_URI = 3
        const val TNF_EXTERNAL = 4
        const val TNF_UNKNOWN = 5
        const val TNF_UNCHANGED = 6

        internal fun wellKnown(type: String, payload: ByteArray) =
            RawRecord(TNF_WELL_KNOWN, type.toByteArray(), payload)
    }
}
