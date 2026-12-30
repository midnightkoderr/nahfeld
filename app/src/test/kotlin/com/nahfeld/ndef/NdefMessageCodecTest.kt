package com.nahfeld.ndef

import com.nahfeld.nfc.hexToBytes
import com.nahfeld.nfc.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NdefMessageCodecTest {
    @Test
    fun erasedTagHoldsOneEmptyRecord() {
        assertEquals("D00000", NdefMessageCodec.EMPTY.toHex())
        assertEquals(NdefContent.Empty, NdefContent.decode(NdefMessageCodec.decode(NdefMessageCodec.EMPTY).single()))
    }

    @Test
    fun encodesSeveralRecords() {
        val message = NdefMessageCodec.encode(
            listOf(NdefContent.Uri("https://a.de").toRecord(), NdefContent.App("a.b").toRecord()),
        )
        assertEquals(
            "91010555" + "04612E6465" + "540F03" + "616E64726F69642E636F6D3A706B67" + "612E62",
            message.toHex(),
        )
        assertEquals(2, NdefMessageCodec.decode(message).size)
    }

    @Test
    fun keepsIdAndLongPayload() {
        val record = RawRecord(RawRecord.TNF_MIME, "a/b".toByteArray(), ByteArray(300) { it.toByte() }, byteArrayOf(7))
        val message = NdefMessageCodec.encode(listOf(record))
        assertEquals("CA030000012C01", message.copyOf(7).toHex())
        val decoded = NdefMessageCodec.decode(message).single()
        assertEquals("a/b", decoded.typeName)
        assertEquals("07", decoded.id.toHex())
        assertEquals(record.payload.toHex(), decoded.payload.toHex())
    }

    @Test
    fun joinsChunks() {
        // "T" record in three chunks: 02 "en" | "Hi" | "!"
        val message = "B1010354" + "02656E" + "360002" + "4869" + "560001" + "21"
        val decoded = NdefMessageCodec.decode(message.hexToBytes()).single()
        assertEquals(NdefContent.Text("Hi!"), NdefContent.decode(decoded))
    }

    @Test
    fun rejectsDamagedMessages() {
        listOf(
            "D1010555", // cut off
            "C101FFFFFFFF55", // negative length
            "91010155" + "00", // no message end
            "F1010155" + "00", // ends inside a chunked record
            "D6000100", // chunk without a start
        ).forEach {
            assertThrows(it, IllegalArgumentException::class.java) { NdefMessageCodec.decode(it.hexToBytes()) }
        }
    }

    @Test
    fun acceptsNoBytes() {
        assertTrue(NdefMessageCodec.decode(ByteArray(0)).isEmpty())
    }
}
