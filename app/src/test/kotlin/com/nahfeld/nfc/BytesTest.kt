package com.nahfeld.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BytesTest {
    private val uid = byteArrayOf(0x04, 0xA1.toByte(), 0xB2.toByte(), 0xC3.toByte())

    @Test
    fun hex() {
        assertEquals("04:A1:B2:C3", uid.toHex(":"))
        assertArrayEquals(uid, "04A1B2C3".hexToBytes())
    }

    @Test
    fun decimalIsUnsignedInBothOrders() {
        assertEquals("77705923", uid.toBigEndianDecimal())
        assertEquals("3283263748", uid.toLittleEndianDecimal())
    }
}
