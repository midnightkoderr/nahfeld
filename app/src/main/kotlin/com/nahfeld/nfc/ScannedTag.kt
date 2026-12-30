package com.nahfeld.nfc

/** The NDEF state of a tag. [message] holds the raw NDEF message, or null if the tag has none. */
class NdefInfo(val message: ByteArray?, val maxSize: Int, val writable: Boolean)

/** Everything read from one tag. */
class ScannedTag(
    /** The UID as Android reports it. Show it with [displayUid]. */
    val uid: ByteArray,
    val techs: List<String>,
    val chip: ChipType,
    /** As two bytes in transmission order, so type A only. */
    val atqa: ByteArray?,
    val sak: Int?,
    val maxTransceiveLength: Int?,
    val ndef: NdefInfo?,
    /** Blank, but can be formatted as NDEF. */
    val formatable: Boolean,
    val memory: MemoryDump?,
) {
    /** ISO 15693 sends the least significant byte first, but is written the other way round. */
    val displayUid: ByteArray get() = if ("NfcV" in techs) uid.reversedArray() else uid

    /** Null if the tag does not say. */
    val writable: Boolean? get() = ndef?.writable ?: if (formatable) true else null

    val usedBytes: Int get() = ndef?.message?.size ?: 0

    /** A MIFARE Classic tag on a phone whose NFC chip cannot read it. */
    val classicUnsupported: Boolean get() = chip.family == ChipFamily.CLASSIC && "MifareClassic" !in techs
}
