package com.nahfeld.vault

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nahfeld.nfc.ScannedTag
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
    memory = memory?.encode(),
    memoryUnitSize = memory?.unitSize,
    savedAt = savedAt,
)
