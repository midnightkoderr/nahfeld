package com.nahfeld.nfc

import android.nfc.FormatException
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.nfc.tech.TagTechnology
import java.io.IOException

/** Reads a discovered tag. Blocks on tag I/O, so never call it on the main thread. */
object TagReader {
    private const val READ: Byte = 0x30
    private const val GET_VERSION: Byte = 0x60
    private const val MAX_PAGES = 256
    private val ULTRALIGHT_C_AUTH = byteArrayOf(0x1A, 0x00)
    private val DESFIRE_GET_VERSION = byteArrayOf(0x90.toByte(), 0x60, 0x00, 0x00, 0x00)
    private val DEFAULT_KEYS = listOf("FFFFFFFFFFFF", "A0A1A2A3A4A5", "D3F7D3F7D3F7").map { it.hexToBytes() }

    /** A tag that leaves the field early gives a partial result, never an exception. */
    fun read(tag: Tag): ScannedTag {
        val techs = tag.techList.map { it.substringAfterLast('.') }
        val nfcA = NfcA.get(tag)
        val sak = nfcA?.sak?.toInt()

        var version: ByteArray? = null
        var ultralightC = false
        if (sak == 0) {
            version = NfcA.get(tag).session { transceive(byteArrayOf(GET_VERSION)) }
            // A tag without the command stops answering, so the next probe needs a new connection.
            if (version == null) {
                ultralightC = NfcA.get(tag).session { transceive(ULTRALIGHT_C_AUTH) }
                    ?.firstOrNull() == 0xAF.toByte()
            }
        }
        val desfireVersion =
            if (sak == 0x20) IsoDep.get(tag)?.session { transceive(DESFIRE_GET_VERSION) } else null
        val chip = ChipDetector.detect(techs, sak, version, ultralightC, desfireVersion)

        return ScannedTag(
            uid = tag.id,
            techs = techs,
            chip = chip,
            atqa = nfcA?.atqa,
            sak = sak,
            maxTransceiveLength = maxTransceiveLength(tag),
            ndef = readNdef(tag),
            formatable = "NdefFormatable" in techs,
            memory = when (chip.family) {
                ChipFamily.TYPE2 -> NfcA.get(tag)?.let { readPages(it, chip.pages) }
                ChipFamily.CLASSIC -> MifareClassic.get(tag)?.let { readBlocks(it) }
                else -> null
            },
        )
    }

    private fun maxTransceiveLength(tag: Tag): Int? =
        NfcA.get(tag)?.maxTransceiveLength
            ?: NfcB.get(tag)?.maxTransceiveLength
            ?: NfcF.get(tag)?.maxTransceiveLength
            ?: NfcV.get(tag)?.maxTransceiveLength

    private fun readNdef(tag: Tag): NdefInfo? {
        val ndef = Ndef.get(tag) ?: return null
        // The cached message is the one from discovery, for when the tag is already gone.
        val message = ndef.session { ndefMessage } ?: ndef.cachedNdefMessage
        return NdefInfo(message?.toByteArray(), ndef.maxSize, ndef.isWritable)
    }

    /**
     * READ returns four pages. It fails past the end of memory and on protected pages.
     * With an unknown [pageCount], a chip whose size is not a multiple of four repeats its first pages.
     */
    private fun readPages(nfcA: NfcA, pageCount: Int?): MemoryDump {
        val pages = mutableListOf<ByteArray?>()
        nfcA.session {
            val limit = pageCount ?: MAX_PAGES
            while (pages.size < limit) {
                val answer = transceive(byteArrayOf(READ, pages.size.toByte()))
                if (answer.size < 16) break
                repeat(minOf(4, limit - pages.size)) {
                    val start = it * 4
                    pages += answer.copyOfRange(start, start + 4)
                }
            }
        }
        while (pageCount != null && pages.size < pageCount) pages += null
        return MemoryDump(4, pages)
    }

    private fun readBlocks(classic: MifareClassic): MemoryDump {
        val blocks = MutableList<ByteArray?>(classic.blockCount) { null }
        classic.session {
            for (sector in 0 until sectorCount) {
                if (!unlock(sector)) continue
                val first = sectorToBlock(sector)
                for (block in first until first + getBlockCountInSector(sector)) {
                    blocks[block] = try {
                        readBlock(block)
                    } catch (e: IOException) {
                        if (!isConnected) throw e
                        null
                    }
                }
            }
        }
        return MemoryDump(MifareClassic.BLOCK_SIZE, blocks)
    }

    private fun MifareClassic.unlock(sector: Int): Boolean = DEFAULT_KEYS.any {
        authenticateSectorWithKeyA(sector, it) || authenticateSectorWithKeyB(sector, it)
    }

    /** Connects, runs [block] and closes. Returns null if the tag failed or is gone. */
    private fun <T : TagTechnology, R> T.session(block: T.() -> R): R? = try {
        use {
            it.connect()
            it.block()
        }
    } catch (_: IOException) {
        null
    } catch (_: FormatException) {
        null
    } catch (_: SecurityException) {
        // Android throws this for a tag that was replaced by a newer one.
        null
    }
}
