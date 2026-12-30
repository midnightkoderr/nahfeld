package com.nahfeld.automation

import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.nfc.hexToBytes
import com.nahfeld.nfc.toHex
import java.security.SecureRandom

/**
 * The record on an automation tag: a version byte and the random key of the automation.
 *
 * The actions stay on the phone. A key is random and not a row number, so that tags still work after a
 * restore on another phone, and tags made by others can't start anything.
 */
object AutomationTrigger {
    /** Also in the intent filter of TagActionActivity. */
    const val MIME_TYPE = "application/vnd.fossnfc.action"

    private const val VERSION: Byte = 1
    private const val KEY_SIZE = 8

    fun newKey(): String = ByteArray(KEY_SIZE).also(SecureRandom()::nextBytes).toHex()

    fun isKey(key: String): Boolean = key.matches(Regex("[0-9A-F]{${KEY_SIZE * 2}}"))

    fun content(key: String) = NdefContent.Mime(MIME_TYPE, byteArrayOf(VERSION) + key.hexToBytes())

    /** A whole NDEF message with only the trigger. */
    fun message(key: String): ByteArray = NdefMessageCodec.encode(listOf(content(key).toRecord()))

    /** Null if [payload] is not a trigger that this version knows. */
    fun keyOf(payload: ByteArray): String? =
        if (payload.size == KEY_SIZE + 1 && payload[0] == VERSION) payload.copyOfRange(1, payload.size).toHex()
        else null
}
