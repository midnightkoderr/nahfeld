package com.nahfeld.nfc

import java.io.IOException
import java.security.MessageDigest

/** A connection to a type 2 tag. */
interface Type2Link {
    /** @throws IOException if the tag is gone or refused the command */
    fun transceive(command: ByteArray): ByteArray

    /** A tag that refused a command stops answering until it is connected again. */
    fun reconnect()
}

/**
 * The password protection of NTAG21x and Ultralight EV1 chips. Only writing is protected: any phone can
 * still read the tag. The configuration is never locked, so the protection can always be removed again
 * with the password.
 *
 * The chips compare 4 bytes, sent in the clear. This keeps a tag from being overwritten by accident or
 * by a passer-by, not from someone who listens in.
 */
object PasswordProtection {
    const val MIN_LENGTH = 4

    private const val GET_VERSION: Byte = 0x60
    private const val READ: Byte = 0x30
    private const val WRITE: Byte = 0xA2.toByte()
    private const val PWD_AUTH: Byte = 0x1B
    private const val ACK = 0x0A

    /** The first page that needs the password: the lock bytes and everything after them. */
    private const val FIRST_PROTECTED = 2

    /** An AUTH0 past the end of memory turns the protection off. */
    private const val OFF: Byte = 0xFF.toByte()

    // Bits of the ACCESS byte. The others are about the NFC counter and stay as they are.
    private const val PROT = 0x80
    private const val CFGLCK = 0x40
    private const val AUTHLIM = 0x07

    private val FACTORY_PASSWORD = byteArrayOf(-1, -1, -1, -1)

    private val SUPPORTED = setOf(
        ChipType.NTAG210, ChipType.NTAG212, ChipType.NTAG213, ChipType.NTAG215, ChipType.NTAG216,
        ChipType.ULTRALIGHT_EV1_48, ChipType.ULTRALIGHT_EV1_128,
    )

    /** What the chip stores: PWD (4 bytes) and PACK (2 bytes), derived from the typed password. */
    class Secret(val password: ByteArray, val pack: ByteArray)

    fun secretOf(text: String): Secret {
        val hash = MessageDigest.getInstance("SHA-256").digest("nahfeld-ntag:$text".toByteArray())
        return Secret(hash.copyOfRange(0, 4), hash.copyOfRange(4, 6))
    }

    /** @throws IOException if the tag is lost */
    fun protect(link: Type2Link, secret: Secret): WriteResult {
        // The four configuration pages end the memory: CFG0, CFG1, PWD and PACK.
        val config = configPage(link) ?: return WriteResult.NotSupported
        val pages = link.read(config)
        val cfg0 = pages.copyOfRange(0, 4)
        val cfg1 = pages.copyOfRange(4, 8)
        if (isProtected(cfg0, config)) return WriteResult.AlreadyProtected
        if (cfg1[0].toInt() and CFGLCK != 0) return WriteResult.NotSupported

        link.write(config + 2, secret.password)
        link.write(config + 3, secret.pack + byteArrayOf(0, 0))
        // Nothing is protected yet, so a tag that did not take the password stays usable.
        val pack = link.authenticate(secret.password)
        if (pack == null || !pack.contentEquals(secret.pack)) return WriteResult.Failed

        cfg1[0] = (cfg1[0].toInt() and (PROT or CFGLCK or AUTHLIM).inv()).toByte()
        link.write(config + 1, cfg1)
        cfg0[3] = FIRST_PROTECTED.toByte()
        link.write(config, cfg0)
        return if (link.read(config)[3] == cfg0[3]) WriteResult.Success else WriteResult.Failed
    }

    /** Turns the protection off and puts the factory password back. */
    fun remove(link: Type2Link, secret: Secret): WriteResult {
        val config = configPage(link) ?: return WriteResult.NotSupported
        // Another app may have protected reading too. Then this fails and the password goes first.
        val before = try {
            link.read(config)
        } catch (_: IOException) {
            link.reconnect()
            null
        }
        if (before != null && !isProtected(before, config)) return WriteResult.NotProtected
        if (link.authenticate(secret.password) == null) return WriteResult.WrongPassword

        val pages = link.read(config)
        val cfg0 = pages.copyOfRange(0, 4)
        val cfg1 = pages.copyOfRange(4, 8)
        if (cfg1[0].toInt() and CFGLCK != 0) return WriteResult.NotSupported
        cfg0[3] = OFF
        link.write(config, cfg0)
        cfg1[0] = (cfg1[0].toInt() and (PROT or AUTHLIM).inv()).toByte()
        link.write(config + 1, cfg1)
        link.write(config + 2, FACTORY_PASSWORD)
        link.write(config + 3, ByteArray(4))
        return WriteResult.Success
    }

    private fun isProtected(cfg0: ByteArray, config: Int): Boolean =
        // The memory ends with PACK, three pages after CFG0.
        (cfg0[3].toInt() and 0xFF) < config + 4

    /** The page of CFG0, or null for a chip without this kind of protection. */
    private fun configPage(link: Type2Link): Int? {
        val version = try {
            link.transceive(byteArrayOf(GET_VERSION))
        } catch (_: IOException) {
            // Fails again if the tag is gone, and not just without the command.
            link.reconnect()
            return null
        }
        val chip = ChipDetector.detect(listOf("NfcA"), sak = 0, version = version)
        return chip.pages?.takeIf { chip in SUPPORTED }?.minus(4)
    }

    /** Four pages from [page] on. */
    private fun Type2Link.read(page: Int): ByteArray {
        val answer = transceive(byteArrayOf(READ, page.toByte()))
        if (answer.size < 16) throw IOException("Read refused")
        return answer
    }

    private fun Type2Link.write(page: Int, data: ByteArray) {
        val answer = transceive(byteArrayOf(WRITE, page.toByte()) + data)
        // Some phones return a refusal instead of throwing.
        if (answer.size == 1 && answer[0].toInt() and 0x0F != ACK) throw IOException("Write refused")
    }

    /**
     * @return the PACK of the tag, or null if it refused the password
     * @throws IOException if the tag is gone
     */
    private fun Type2Link.authenticate(password: ByteArray): ByteArray? {
        val answer = try {
            transceive(byteArrayOf(PWD_AUTH) + password)
        } catch (_: IOException) {
            null
        }
        if (answer != null && answer.size == 2) return answer
        // A tag that only refused the password still answers.
        reconnect()
        transceive(byteArrayOf(GET_VERSION))
        return null
    }
}
