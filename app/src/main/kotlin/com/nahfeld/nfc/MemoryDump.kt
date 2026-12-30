package com.nahfeld.nfc

/** Raw tag memory in pages (4 bytes) or blocks (16 bytes). A null unit could not be read. */
class MemoryDump(val unitSize: Int, val units: List<ByteArray?>) {
    val readableUnits: Int get() = units.count { it != null }

    /** One line per unit: hex digits, or [UNREADABLE]. Used for storage and backups. */
    fun encode(): String = units.joinToString("\n") { it?.toHex() ?: UNREADABLE }

    companion object {
        private const val UNREADABLE = "-"

        /** @throws IllegalArgumentException if [text] is not a dump with this unit size */
        fun decode(unitSize: Int, text: String): MemoryDump = MemoryDump(
            unitSize,
            text.lines().filter { it.isNotEmpty() }.map { line ->
                if (line == UNREADABLE) null
                else line.hexToBytes().also { require(it.size == unitSize) { "Wrong unit size" } }
            },
        )
    }
}
