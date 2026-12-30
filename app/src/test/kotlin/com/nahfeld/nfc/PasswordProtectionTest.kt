package com.nahfeld.nfc

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** An NTAG213 as far as the protection goes. */
private class FakeTag(private val version: String = "0004040201000F03") : Type2Link {
    val memory = Array(45) { ByteArray(4) }.also {
        it[41] = byteArrayOf(4, 0, 0, -1)
        it[42] = byteArrayOf(0x10, 5, 0, 0)
        it[43] = byteArrayOf(-1, -1, -1, -1)
    }
    private var authenticated = false
    private var silent = false

    /** The tag leaves the field instead of taking this many-th write. */
    var lostAtWrite = 0
    private var writes = 0
    private var lost = false

    val auth0: Int get() = memory[41][3].toInt() and 0xFF

    override fun reconnect() {
        if (lost) throw IOException("lost")
        silent = false
        authenticated = false
    }

    override fun transceive(command: ByteArray): ByteArray {
        if (silent || lost) throw IOException("no answer")
        val page = command.getOrElse(1) { 0 }.toInt() and 0xFF
        return when (command[0].toInt() and 0xFF) {
            0x60 -> version.hexToBytes()
            0x30 -> ByteArray(16) { memory[(page + it / 4) % memory.size][it % 4] }
            0x1B -> {
                if (!command.copyOfRange(1, 5).contentEquals(memory[43])) refuse()
                authenticated = true
                memory[44].copyOfRange(0, 2)
            }
            0xA2 -> {
                if (++writes == lostAtWrite) {
                    lost = true
                    throw IOException("lost")
                }
                if (page >= auth0 && !authenticated) refuse()
                memory[page] = command.copyOfRange(2, 6)
                byteArrayOf(0x0A)
            }
            else -> refuse()
        }
    }

    private fun refuse(): Nothing {
        silent = true
        throw IOException("refused")
    }
}

class PasswordProtectionTest {
    private val secret = PasswordProtection.secretOf("secret")
    private val other = PasswordProtection.secretOf("other")

    @Test
    fun protectsWritingAndKeepsTheRestOfTheConfiguration() {
        val tag = FakeTag()
        assertEquals(WriteResult.Success, PasswordProtection.protect(tag, secret))
        assertEquals(2, tag.auth0)
        assertArrayEquals(byteArrayOf(0x10, 5, 0, 0), tag.memory[42])
        assertArrayEquals(secret.password, tag.memory[43])
        assertEquals(WriteResult.AlreadyProtected, PasswordProtection.protect(tag, other))
    }

    @Test
    fun removesOnlyWithThePassword() {
        val tag = FakeTag()
        PasswordProtection.protect(tag, secret)
        tag.reconnect()
        assertEquals(WriteResult.WrongPassword, PasswordProtection.remove(tag, other))
        assertEquals(2, tag.auth0)
        tag.reconnect()
        assertEquals(WriteResult.Success, PasswordProtection.remove(tag, secret))
        assertEquals(0xFF, tag.auth0)
        assertEquals(WriteResult.NotProtected, PasswordProtection.remove(tag, secret))
    }

    @Test
    fun aLostTagIsNeverLeftWithAnUnknownPassword() {
        for (write in 1..4) {
            val tag = FakeTag().apply { lostAtWrite = write }
            assertThrows(IOException::class.java) { PasswordProtection.protect(tag, secret) }
            assertEquals(0xFF, tag.auth0)
        }
    }

    @Test
    fun otherChipsAreLeftAlone() {
        val tag = FakeTag(version = "0004040502011303")
        assertEquals(WriteResult.NotSupported, PasswordProtection.protect(tag, secret))
        assertArrayEquals(byteArrayOf(-1, -1, -1, -1), tag.memory[43])
    }
}
