package com.nahfeld.nfc

import org.junit.Assert.assertEquals
import org.junit.Test

class HexDumpTest {
    @Test
    fun showsPagesWithAscii() {
        val dump = MemoryDump(4, listOf(byteArrayOf(0x41, 0x7E, 0x7F, 0xE1.toByte())))
        assertEquals(listOf(HexLine("00", "41 7E 7F E1", "A~..")), HexDump.lines(dump))
    }

    @Test
    fun splitsBlocksIntoTwoLines() {
        val lines = HexDump.lines(MemoryDump(16, List(17) { ByteArray(16) { i -> i.toByte() } }))
        assertEquals(34, lines.size)
        assertEquals("10", lines[32].address)
        assertEquals(HexLine("", "08 09 0A 0B 0C 0D 0E 0F", "........"), lines[33])
    }

    @Test
    fun marksUnreadablePages() {
        assertEquals(listOf(HexLine("00", "?? ?? ?? ??", "")), HexDump.lines(MemoryDump(4, listOf(null))))
    }
}
