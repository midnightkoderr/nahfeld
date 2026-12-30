package com.nahfeld.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.TagTechnology
import com.nahfeld.ndef.NdefMessageCodec
import java.io.IOException

sealed interface WriteResult {
    data object Success : WriteResult

    /** Nothing was written. */
    data class TooLarge(val size: Int, val capacity: Int) : WriteResult

    data object ReadOnly : WriteResult

    /** The tag can't hold NDEF data or, for [TagWriter.lock], is not formatted yet. */
    data object NotSupported : WriteResult

    /** The tag left the field. It may hold incomplete data, so ask the user to write it again. */
    data object TagLost : WriteResult

    /** The tag refused the command, or holds something else than what was written. */
    data object Failed : WriteResult

    data object WrongPassword : WriteResult

    /** Protecting a protected tag would need the old password. */
    data object AlreadyProtected : WriteResult

    data object NotProtected : WriteResult
}

/** Changes a discovered tag. Blocks on tag I/O, so never call it on the main thread. */
object TagWriter {
    /**
     * Writes an NDEF message and reads it back. A blank tag is formatted first; its capacity is unknown
     * until then, so a message that is too large gives [WriteResult.Failed].
     * @throws IllegalArgumentException if [message] is not an NDEF message
     */
    fun write(tag: Tag, message: ByteArray): WriteResult {
        val parsed = try {
            NdefMessage(message)
        } catch (e: FormatException) {
            throw IllegalArgumentException("Not an NDEF message", e)
        }
        Ndef.get(tag)?.let { return it.write(parsed) }
        val formatable = NdefFormatable.get(tag) ?: return WriteResult.NotSupported
        // Android offers no way to read the message back before the tag is tapped again.
        return formatable.transaction {
            format(parsed)
            WriteResult.Success
        }
    }

    /**
     * Replaces the content with an empty message, or formats a blank tag.
     * Only the start of the memory is overwritten: old data can still show up in a memory dump.
     */
    fun erase(tag: Tag): WriteResult = write(tag, NdefMessageCodec.EMPTY)

    /** Makes the tag read-only. This can't be undone. */
    fun lock(tag: Tag): WriteResult {
        val ndef = Ndef.get(tag) ?: return WriteResult.NotSupported
        return ndef.transaction {
            when {
                !isWritable -> WriteResult.ReadOnly
                !canMakeReadOnly() -> WriteResult.NotSupported
                makeReadOnly() -> WriteResult.Success
                else -> WriteResult.Failed
            }
        }
    }

    /** See [PasswordProtection]. */
    fun protect(tag: Tag, secret: PasswordProtection.Secret): WriteResult =
        type2(tag) { PasswordProtection.protect(it, secret) }

    fun unprotect(tag: Tag, secret: PasswordProtection.Secret): WriteResult =
        type2(tag) { PasswordProtection.remove(it, secret) }

    private fun type2(tag: Tag, block: (Type2Link) -> WriteResult): WriteResult {
        val nfcA = NfcA.get(tag)?.takeIf { it.sak.toInt() == 0 } ?: return WriteResult.NotSupported
        return nfcA.transaction {
            block(
                object : Type2Link {
                    override fun transceive(command: ByteArray): ByteArray = this@transaction.transceive(command)

                    override fun reconnect() {
                        close()
                        connect()
                    }
                },
            )
        }
    }

    private fun Ndef.write(message: NdefMessage): WriteResult = transaction {
        val size = message.byteArrayLength
        when {
            !isWritable -> WriteResult.ReadOnly
            size > maxSize -> WriteResult.TooLarge(size, maxSize)
            else -> {
                writeNdefMessage(message)
                if (ndefMessage == message) WriteResult.Success else WriteResult.Failed
            }
        }
    }

    private fun <T : TagTechnology> T.transaction(block: T.() -> WriteResult): WriteResult = try {
        use {
            it.connect()
            it.block()
        }
    } catch (_: TagLostException) {
        WriteResult.TagLost
    } catch (_: IOException) {
        WriteResult.Failed
    } catch (_: FormatException) {
        WriteResult.Failed
    } catch (_: SecurityException) {
        // Android throws this for a tag that was replaced by a newer one.
        WriteResult.TagLost
    }
}
