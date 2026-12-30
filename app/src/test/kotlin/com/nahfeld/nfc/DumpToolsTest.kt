package com.nahfeld.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DumpToolsTest {
    private fun dump(vararg units: String?) = MemoryDump(4, units.map { it?.hexToBytes() })

    @Test
    fun binaryNeedsEveryPage() {
        assertArrayEquals("0102030405060708".hexToBytes(), DumpTools.binary(dump("01020304", "05060708")))
        assertNull(DumpTools.binary(dump("01020304", null)))
    }

    @Test
    fun textStartsWithChipAndUid() {
        val text = DumpTools.text("NTAG213", "04AB".hexToBytes(), dump("41424344"))
        assertTrue(text.startsWith("NTAG213\nUID 04:AB\n\n00 "))
    }

    @Test
    fun differencesIncludeMissingPages() {
        val differences = DumpTools.differences(
            dump("00000000", null, "01010101"),
            dump("00000000", null, "02020202", "03030303"),
        )
        assertEquals(listOf(2, 3), differences.map { it.index })
        assertNull(differences[1].before)
    }
}
