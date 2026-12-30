package com.nahfeld.nfc

import java.math.BigInteger

fun ByteArray.toHex(separator: String = ""): String = joinToString(separator) { "%02X".format(it.toInt() and 0xFF) }

fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "Odd number of hex digits" }
    return ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

/** Unsigned decimal value with the first byte as the most significant one. */
fun ByteArray.toBigEndianDecimal(): String = BigInteger(1, this).toString()

/** Unsigned decimal value with the first byte as the least significant one. */
fun ByteArray.toLittleEndianDecimal(): String = reversedArray().toBigEndianDecimal()
