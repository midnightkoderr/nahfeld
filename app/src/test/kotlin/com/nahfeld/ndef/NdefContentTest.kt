package com.nahfeld.ndef

import com.nahfeld.nfc.hexToBytes
import com.nahfeld.nfc.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NdefContentTest {
    private fun assertRoundTrip(content: WritableContent) =
        assertEquals(content, NdefContent.decode(content.toRecord()))

    private fun mime(type: String, payload: ByteArray) =
        NdefContent.decode(RawRecord(RawRecord.TNF_MIME, type.toByteArray(), payload))

    private fun vcard(vararg lines: String) = mime("text/x-vcard", lines.joinToString("\r\n").toByteArray())

    @Test
    fun uriUsesTheLongestPrefix() {
        assertEquals("02612E6465", NdefContent.Uri("https://www.a.de").toRecord().payload.toHex())
        assertEquals("05313130", NdefContent.Uri("tel:110").toRecord().payload.toHex())
        listOf("https://a.de/ü", "upi://pay?pa=x@y", "geo:1,2", "mailto:a@b.de", "urn:nfc:x", "")
            .forEach { assertRoundTrip(NdefContent.Uri(it)) }
    }

    @Test
    fun absoluteUriIsAUri() {
        val record = RawRecord(RawRecord.TNF_ABSOLUTE_URI, "https://a.de".toByteArray())
        assertEquals(NdefContent.Uri("https://a.de"), NdefContent.decode(record))
    }

    @Test
    fun textInBothEncodings() {
        assertEquals("02656E4869", NdefContent.Text("Hi").toRecord().payload.toHex())
        assertEquals("82656E00480069", NdefContent.Text("Hi", utf16 = true).toRecord().payload.toHex())
        assertRoundTrip(NdefContent.Text("Grüße 👋", "de-AT"))
        assertRoundTrip(NdefContent.Text("Grüße 👋", "de-AT", utf16 = true))
    }

    @Test
    fun utf16TextMayHaveAByteOrderMark() {
        val record = RawRecord.wellKnown("T", "82656EFFFE48006900".hexToBytes())
        assertEquals(NdefContent.Text("Hi", utf16 = true), NdefContent.decode(record))
    }

    @Test
    fun wifiMatchesTheSpecification() {
        val record = NdefContent.Wifi("Home", WifiSecurity.WPA2, "secret12").toRecord()
        assertEquals("application/vnd.wfa.wsc", record.typeName)
        assertEquals(
            "100E002F" + "1026000101" + "10450004486F6D65" + "100300020020" + "100F00020008" +
                "102700087365637265743132" + "10200006FFFFFFFFFFFF",
            record.payload.toHex(),
        )
    }

    @Test
    fun wifiRoundTrips() {
        assertRoundTrip(NdefContent.Wifi("Café", WifiSecurity.OPEN))
        assertRoundTrip(NdefContent.Wifi("x", WifiSecurity.WPA_WPA2, "a".repeat(63)))
        assertRoundTrip(NdefContent.Wifi("x", WifiSecurity.WPA2, "0f".repeat(32)))
    }

    @Test
    fun openWifiHasNoKey() {
        val record = NdefContent.Wifi("x", WifiSecurity.OPEN, "left over").toRecord()
        assertEquals(NdefContent.Wifi("x", WifiSecurity.OPEN), NdefContent.decode(record))
    }

    @Test
    fun invalidWifiIsNotWritten() {
        listOf(
            NdefContent.Wifi("", WifiSecurity.OPEN),
            NdefContent.Wifi("ü".repeat(17), WifiSecurity.OPEN),
            NdefContent.Wifi("x", WifiSecurity.WPA2, "short"),
            NdefContent.Wifi("x", WifiSecurity.WPA2, "z".repeat(64)),
            NdefContent.Wifi("x", WifiSecurity.OTHER, "whatever1"),
        ).forEach {
            assertFalse(it.toString(), it.validSsid && it.validPassword)
            assertThrows(IllegalArgumentException::class.java) { it.toRecord() }
        }
    }

    @Test
    fun wifiSkipsOtherAttributes() {
        // A version attribute in front, and an enterprise network
        val payload = "104A000110" + "100E000B" + "1045000178" + "100300020010"
        assertEquals(
            NdefContent.Wifi("x", WifiSecurity.OTHER),
            mime(WifiCodec.MIME_TYPE, payload.hexToBytes()),
        )
    }

    @Test
    fun damagedWifiIsShownAsMime() {
        assertTrue(mime(WifiCodec.MIME_TYPE, "100E00FF10".hexToBytes()) is NdefContent.Mime)
    }

    @Test
    fun contactIsVCard3() {
        val contact = NdefContent.Contact("Ada", listOf("+49 1"), listOf("a@b.de"), "Smith, Sons; Co")
        assertEquals(
            "BEGIN:VCARD\r\nVERSION:3.0\r\nN:;Ada;;;\r\nFN:Ada\r\nTEL:+49 1\r\nEMAIL:a@b.de\r\n" +
                "ORG:Smith\\, Sons\\; Co\r\nEND:VCARD\r\n",
            contact.toRecord().payload.toString(Charsets.UTF_8),
        )
        assertRoundTrip(contact)
        assertRoundTrip(NdefContent.Contact("Back\\slash\nnew line"))
    }

    @Test
    fun readsForeignContacts() {
        val expected = NdefContent.Contact("Dr. Ada Lovelace", listOf("+491"), listOf("ada@example.com"), "Org, Unit")
        val card = vcard(
            "BEGIN:VCARD", "VERSION:4.0", "N:Lovelace;Ada;;Dr.;", "item1.TEL;TYPE=\"a:b\";VALUE=uri:tel:+491",
            "email;type=INTERNET:ada@exam", " ple.com", "ORG:Org;Unit", "END:VCARD",
        )
        assertEquals(expected, card)
    }

    @Test
    fun smartPoster() {
        val payload = NdefMessageCodec.encode(
            listOf(
                NdefContent.Text("Title").toRecord(),
                NdefContent.Uri("https://a.de").toRecord(),
                RawRecord.wellKnown("act", byteArrayOf(1)),
            ),
        )
        assertEquals(
            NdefContent.SmartPoster("https://a.de", listOf(NdefContent.Text("Title")), 1),
            NdefContent.decode(RawRecord.wellKnown("Sp", payload)),
        )
    }

    @Test
    fun appAndExternalRecords() {
        assertRoundTrip(NdefContent.App("com.nahfeld"))
        val external = NdefContent.decode(NdefContent.External("Example.com:Thing", byteArrayOf(5)).toRecord())
        assertEquals("example.com:thing", (external as NdefContent.External).type)
        assertEquals("05", external.data.toHex())
    }

    @Test
    fun damagedRecordsAreKept() {
        listOf("U" to "", "T" to "", "T" to "3F65", "Sp" to "D101", "Sp" to "", "x" to "00").forEach { (type, hex) ->
            val content = NdefContent.decode(RawRecord.wellKnown(type, hex.hexToBytes()))
            assertTrue("$type $hex", content is NdefContent.Other)
        }
    }
}
