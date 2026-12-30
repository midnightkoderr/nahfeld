package com.nahfeld.write

import com.nahfeld.nfc.PasswordProtection
import com.nahfeld.nfc.WriteResult

/** What to do with the next tag. */
sealed interface WriteOperation {
    /** [message] is an NDEF message. */
    class Write(val message: ByteArray) : WriteOperation

    data object Erase : WriteOperation

    /** Makes writing need a password. */
    class Protect(val secret: PasswordProtection.Secret) : WriteOperation

    class Unprotect(val secret: PasswordProtection.Secret) : WriteOperation

    /** Irreversible, so never for more than one tag. */
    data object Lock : WriteOperation
}

/**
 * The state of the write sheet.
 *
 * @property id tells a session apart from a later one
 * @property written UIDs of the tags that are done
 * @property duplicate the last tag was one of [written] and was left alone
 */
data class WriteSession(
    val id: Int,
    val operation: WriteOperation,
    val continuous: Boolean = false,
    val written: Set<String> = emptySet(),
    val last: WriteResult? = null,
    val duplicate: Boolean = false,
) {
    val canContinue: Boolean get() = operation != WriteOperation.Lock

    val count: Int get() = written.size

    /** True while the session waits for a tag. */
    val armed: Boolean get() = (continuous && canContinue) || written.isEmpty()

    fun after(uid: String, result: WriteResult) = copy(
        written = if (result == WriteResult.Success) written + uid else written,
        last = result,
        duplicate = false,
    )

    fun afterDuplicate() = copy(duplicate = true)
}
