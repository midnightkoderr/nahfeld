package com.nahfeld.vault

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nahfeld.nfc.ChipType
import com.nahfeld.nfc.MemoryDump
import com.nahfeld.nfc.NdefInfo
import com.nahfeld.nfc.ScannedTag
import com.nahfeld.nfc.hexToBytes
import com.nahfeld.nfc.toHex

/** A saved tag. */
@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val folder: String,
    /** Display order, hex without separators. */
    val uid: String,
    /** A ChipType name. */
    val chip: String,
    /** Comma separated technology names. */
    val techs: String,
    val atqa: String?,
    val sak: Int?,
    val ndefMessage: ByteArray?,
    val maxNdefSize: Int?,
    /** Null if the tag did not say. */
    val writable: Boolean?,
    /** A MemoryDump in its encoded form, with [memoryUnitSize]. */
    val memory: String?,
    val memoryUnitSize: Int?,
    /** Milliseconds since the epoch. */
    val savedAt: Long,
)

fun ScannedTag.toEntity(nickname: String, folder: String, savedAt: Long) = TagEntity(
    nickname = nickname,
    folder = folder,
    uid = displayUid.toHex(),
    chip = chip.name,
    techs = techs.joinToString(","),
    atqa = atqa?.toHex(),
    sak = sak,
    ndefMessage = ndef?.message,
    maxNdefSize = ndef?.maxSize,
    writable = writable,
    memory = memory?.encode(),
    memoryUnitSize = memory?.unitSize,
    savedAt = savedAt,
)

/** The tag as it was when it was saved, to show it like a scanned one. */
fun TagEntity.toScannedTag(): ScannedTag {
    val techs = techs.split(",").filter { it.isNotEmpty() }
    val displayUid = uid.hexToBytes()
    return ScannedTag(
        uid = if ("NfcV" in techs) displayUid.reversedArray() else displayUid,
        techs = techs,
        chip = ChipType.entries.find { it.name == chip } ?: ChipType.UNKNOWN,
        atqa = atqa?.hexToBytes(),
        sak = sak,
        maxTransceiveLength = null,
        ndef = maxNdefSize?.let { NdefInfo(ndefMessage, it, writable == true) },
        formatable = maxNdefSize == null && writable == true,
        memory = memory?.let { text -> memoryUnitSize?.let { MemoryDump.decode(it, text) } },
    )
}
