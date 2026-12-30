package com.nahfeld.ndef

import com.nahfeld.ndef.RawRecord.Companion.TNF_EMPTY
import com.nahfeld.ndef.RawRecord.Companion.TNF_UNCHANGED
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/** Converts between NDEF records and the bytes of an NDEF message. */
object NdefMessageCodec {
    private const val MESSAGE_BEGIN = 0x80
    private const val MESSAGE_END = 0x40
    private const val CHUNK = 0x20
    private const val SHORT_RECORD = 0x10
    private const val ID_LENGTH = 0x08
    private const val TNF_MASK = 0x07

    /** The message on an erased tag: a single empty record. */
    val EMPTY: ByteArray get() = encode(emptyList())

    /** @throws IllegalArgumentException if a type or ID is longer than 255 bytes */
    fun encode(records: List<RawRecord>): ByteArray {
        val all = records.ifEmpty { listOf(RawRecord(TNF_EMPTY)) }
        val out = ByteArrayOutputStream()
        all.forEachIndexed { index, record ->
            require(record.type.size <= 0xFF && record.id.size <= 0xFF) { "Record type or ID is too long" }
            val short = record.payload.size <= 0xFF
            var header = record.tnf
            if (index == 0) header = header or MESSAGE_BEGIN
            if (index == all.lastIndex) header = header or MESSAGE_END
            if (short) header = header or SHORT_RECORD
            if (record.id.isNotEmpty()) header = header or ID_LENGTH
            out.write(header)
            out.write(record.type.size)
            if (short) out.write(record.payload.size)
            else out.write(ByteBuffer.allocate(4).putInt(record.payload.size).array())
            if (record.id.isNotEmpty()) out.write(record.id.size)
            out.write(record.type)
            out.write(record.id)
            out.write(record.payload)
        }
        return out.toByteArray()
    }

    /**
     * Joins chunked records. Bytes after the end of the message are ignored.
     * @throws IllegalArgumentException if [bytes] is not an NDEF message
     */
    fun decode(bytes: ByteArray): List<RawRecord> {
        val input = ByteBuffer.wrap(bytes)
        val records = mutableListOf<RawRecord>()
        var firstChunk: RawRecord? = null
        val chunks = ByteArrayOutputStream()
        while (input.hasRemaining()) {
            val header = input.unsignedByte()
            val tnf = header and TNF_MASK
            val typeLength = input.unsignedByte()
            val payloadLength =
                if (header and SHORT_RECORD != 0) input.unsignedByte() else ByteBuffer.wrap(input.take(4)).int
            val idLength = if (header and ID_LENGTH != 0) input.unsignedByte() else 0
            val type = input.take(typeLength)
            val id = input.take(idLength)
            val payload = input.take(payloadLength)

            val first = firstChunk
            require((tnf == TNF_UNCHANGED) == (first != null)) { "Broken chunk sequence" }
            val more = header and CHUNK != 0
            when {
                first == null && !more -> records += RawRecord(tnf, type, payload, id)
                first == null -> {
                    firstChunk = RawRecord(tnf, type, id = id)
                    chunks.reset()
                    chunks.write(payload)
                }
                else -> {
                    chunks.write(payload)
                    if (!more) {
                        records += RawRecord(first.tnf, first.type, chunks.toByteArray(), first.id)
                        firstChunk = null
                    }
                }
            }
            if (header and MESSAGE_END != 0) {
                require(firstChunk == null) { "Message ends inside a chunked record" }
                return records
            }
        }
        require(records.isEmpty() && firstChunk == null) { "Message has no end" }
        return records
    }

    private fun ByteBuffer.unsignedByte(): Int = take(1)[0].toInt() and 0xFF

    private fun ByteBuffer.take(count: Int): ByteArray {
        // A length over 2 GiB shows up as a negative number.
        require(count in 0..remaining()) { "Message is cut off" }
        return ByteArray(count).also { get(it) }
    }
}
