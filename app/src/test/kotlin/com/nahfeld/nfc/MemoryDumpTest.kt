package com.nahfeld.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryDumpTest {
    @Test
    fun keepsUnreadableUnits() {
        val dump = MemoryDump.decode(4, MemoryDump(4, listOf(byteArrayOf(1, 2, 3, 4), null)).encode())
        assertEquals("01020304", dump.units[0]?.toHex())
        assertNull(dump.units[1])
        assertEquals(1, dump.readableUnits)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongUnitSize() {
        MemoryDump.decode(16, "01020304")
    }
}
