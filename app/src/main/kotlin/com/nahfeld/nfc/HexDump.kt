package com.nahfeld.nfc

/** One line of a hex view. [address] is the page or block number, or empty if the line continues a block. */
data class HexLine(val address: String, val hex: String, val ascii: String) {
    override fun toString(): String = "${address.padEnd(3)}  $hex  $ascii"
}

object HexDump {
    /** Short enough to fit a phone in portrait. */
    private const val BYTES_PER_LINE = 8

    fun lines(dump: MemoryDump): List<HexLine> = dump.units.flatMapIndexed { index, unit ->
        (0 until dump.unitSize step BYTES_PER_LINE).map { start ->
            val end = minOf(start + BYTES_PER_LINE, dump.unitSize)
            val address = if (start == 0) "%02X".format(index) else ""
            if (unit == null) {
                HexLine(address, List(end - start) { "??" }.joinToString(" "), "")
            } else {
                val bytes = unit.copyOfRange(start, end)
                HexLine(address, bytes.toHex(" "), bytes.toAscii())
            }
        }
    }

    private fun ByteArray.toAscii(): String =
        String(CharArray(size) { i -> this[i].toInt().toChar().takeIf { it in ' '..'~' } ?: '.' })
}
