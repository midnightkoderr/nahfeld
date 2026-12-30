package com.nahfeld.nfc

/** A page or block that two dumps don't agree on. Null means unreadable or past the end. */
class UnitDifference(val index: Int, val before: ByteArray?, val after: ByteArray?)

object DumpTools {
    /** The hex view as a file, with the chip and UID on top. */
    fun text(chip: String, uid: ByteArray, dump: MemoryDump): String =
        (listOf(chip, "UID " + uid.toHex(":"), "") + HexDump.lines(dump)).joinToString("\n", postfix = "\n")

    /** The bytes alone, as other tools read them. Null if a part could not be read. */
    fun binary(dump: MemoryDump): ByteArray? {
        if (dump.units.any { it == null }) return null
        val bytes = ByteArray(dump.units.size * dump.unitSize)
        dump.units.forEachIndexed { index, unit -> unit!!.copyInto(bytes, index * dump.unitSize) }
        return bytes
    }

    /** Units that are unreadable in both dumps don't count. */
    fun differences(before: MemoryDump, after: MemoryDump): List<UnitDifference> =
        (0 until maxOf(before.units.size, after.units.size)).mapNotNull { index ->
            val old = before.units.getOrNull(index)
            val new = after.units.getOrNull(index)
            if (old.contentEquals(new)) null else UnitDifference(index, old, new)
        }
}
