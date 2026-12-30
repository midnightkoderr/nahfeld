package com.nahfeld.vault

import com.nahfeld.automation.Action
import com.nahfeld.automation.ActionCodec
import com.nahfeld.nfc.ChipType
import com.nahfeld.nfc.MemoryDump
import com.nahfeld.nfc.NdefInfo
import com.nahfeld.nfc.ScannedTag
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val image = "0b6f3f0e-9d0c-4c7e-8a55-1d2f3a4b5c6d.webp"

    private val scanned = ScannedTag(
        uid = byteArrayOf(4, 5, 6),
        techs = listOf("NfcV", "Ndef"),
        chip = ChipType.entries.first(),
        atqa = null,
        sak = 0,
        maxTransceiveLength = 253,
        ndef = NdefInfo(byteArrayOf(1, 2), 100, writable = false),
        formatable = false,
        memory = MemoryDump(4, listOf(byteArrayOf(1, 2, 3, 4), null)),
    )

    private val content = BackupContent(
        createdAt = 5,
        tags = listOf(scanned.toEntity("Door \"1\"", "Home", savedAt = 7).copy(id = 3)),
        automations = listOf(
            AutomationEntity(9, "0011223344556677", "Pay", ActionCodec.encode(listOf(Action.ShowImage(image)))),
        ),
        images = mapOf(image to byteArrayOf(9, 8, 7)),
    )

    private fun check(decoded: BackupContent) {
        val tag = decoded.tags.single()
        val expected = content.tags.single()
        assertArrayEquals(expected.ndefMessage, tag.ndefMessage)
        assertEquals(expected.copy(id = 0, ndefMessage = null), tag.copy(ndefMessage = null))
        assertEquals(content.automations.single().copy(id = 0), decoded.automations.single())
        assertArrayEquals(content.images[image], decoded.images[image])
        assertEquals(5, decoded.createdAt)
    }

    @Test
    fun plainRoundTrip() {
        val bytes = BackupCodec.encode(content, null)
        assertTrue(bytes.toString(Charsets.UTF_8).contains("Home"))
        check(BackupCodec.decode(bytes, null))
        // A passphrase that is not needed does no harm.
        check(BackupCodec.decode(bytes, "secret"))
    }

    @Test
    fun encryptedRoundTrip() {
        val bytes = BackupCodec.encode(content, "pässword")
        assertFalse(bytes.toString(Charsets.UTF_8).contains("Home"))
        check(BackupCodec.decode(bytes, "pässword"))
        assertThrows(WrongPassphraseException::class.java) { BackupCodec.decode(bytes, "password") }
        assertThrows(WrongPassphraseException::class.java) { BackupCodec.decode(bytes, null) }
    }

    @Test
    fun badFilesAreRejected() {
        val plain = BackupCodec.encode(content, null).toString(Charsets.UTF_8)
        val bad = listOf(
            "",
            "[]",
            "{}",
            plain.dropLast(20),
            plain.replace("\"version\": 1", "\"version\": 2"),
            plain.replace("\"$image\":", "\"../x\":"),
            plain.replace("0011223344556677", "1"),
        )
        bad.forEach { text ->
            assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(text.toByteArray(), null) }
        }
    }

    @Test
    fun savedTagLooksLikeTheScannedOne() {
        val tag = content.tags.single().toScannedTag()
        assertArrayEquals(scanned.uid, tag.uid)
        assertArrayEquals(scanned.displayUid, tag.displayUid)
        assertEquals(scanned.techs, tag.techs)
        assertEquals(scanned.chip, tag.chip)
        assertEquals(false, tag.writable)
        assertEquals(100, tag.ndef?.maxSize)
        assertEquals(scanned.memory?.encode(), tag.memory?.encode())
        assertNull(tag.atqa)
    }
}
